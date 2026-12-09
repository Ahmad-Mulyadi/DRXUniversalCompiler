package com.derrex.universalcompiler.data.network

import com.derrex.universalcompiler.data.model.BackendDiagnosticsReport
import com.derrex.universalcompiler.data.model.BuildStatus
import com.derrex.universalcompiler.data.model.DiagnosticIssue
import com.derrex.universalcompiler.data.model.LanguageProfile
import com.derrex.universalcompiler.data.model.LogSeverity
import com.derrex.universalcompiler.data.model.ProjectType
import com.derrex.universalcompiler.data.model.ServiceHealthItem
import com.derrex.universalcompiler.data.model.ToolchainInfo
import com.derrex.universalcompiler.data.model.ToolchainStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class BackendJobStatus(
    val jobId: String,
    val status: BuildStatus,
    val stage: Int,
    val exitCode: Int?,
    val cloudBuildId: String = "",
    val outputFileName: String = "",
    val artifactUrl: String = "",
    val missingBinary: String = "",
    val errorSummary: String = "",
    val durationMs: Long = 0L
)

data class BackendBuildStartResult(
    val jobId: String,
    val cloudBuildId: String,
    val status: BuildStatus,
    val endpointUsed: String
)

class BuildBackendClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun Request.Builder.withAuth(idToken: String?): Request.Builder {
        if (!idToken.isNullOrBlank()) {
            header("Authorization", "Bearer $idToken")
        }
        return this
    }

    fun defaultOfflineToolchains(): List<ToolchainInfo> = listOf(
        ToolchainInfo("clang", "Clang / LLVM", "Native C/C++", "Not probed (Backend offline)", ToolchainStatus.BACKEND_OFFLINE, "clang", "Installed inside DRX Build Worker Docker container"),
        ToolchainInfo("ndk", "Android NDK", "Android Native (.so)", "Not probed (Backend offline)", ToolchainStatus.BACKEND_OFFLINE, "ndk-build", "Installed inside DRX Build Worker (NDK r27)"),
        ToolchainInfo("cmake", "CMake + Ninja", "Native Build System", "Not probed (Backend offline)", ToolchainStatus.BACKEND_OFFLINE, "cmake", "Installed inside DRX Build Worker"),
        ToolchainInfo("jdk", "OpenJDK 17+", "Java / Kotlin", "Not probed (Backend offline)", ToolchainStatus.BACKEND_OFFLINE, "java", "Installed inside DRX Build Worker"),
        ToolchainInfo("gradle", "Gradle + Android SDK", "APK / AAB Builder", "Not probed (Backend offline)", ToolchainStatus.BACKEND_OFFLINE, "gradle", "Installed inside DRX Build Worker"),
        ToolchainInfo("pawncc", "Pawn Compiler (pawncc)", "SA-MP Scripting", "Not probed (Backend offline)", ToolchainStatus.BACKEND_OFFLINE, "pawncc", "Installed inside DRX Build Worker"),
        ToolchainInfo("arduino", "Arduino CLI", "Embedded (.ino)", "Not probed (Backend offline)", ToolchainStatus.BACKEND_OFFLINE, "arduino-cli", "Installed inside DRX Build Worker")
    )

    suspend fun fetchHealth(baseUrl: String): Result<ServiceHealthItem> = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Cloud Run Backend URL is not configured."))
        }
        runCatching {
            val start = System.currentTimeMillis()
            val req = Request.Builder().url("$cleanUrl/api/health").get().build()
            client.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val json = JSONObject(body.ifBlank { "{}" })
                ServiceHealthItem(
                    id = "backend_api",
                    title = "Cloud Run Backend API",
                    category = "Core API",
                    ok = json.optBoolean("ok", true),
                    statusLabel = json.optString("status", "ONLINE"),
                    latencyMs = latency,
                    details = "Region: ${json.optString("region", "cloud-run")} • Mode: ${json.optString("mode", "cloudbuild")}",
                    version = json.optString("version", "3.0.0")
                )
            }
        }
    }

    suspend fun fetchBackendStatus(baseUrl: String, idToken: String?): Result<BackendDiagnosticsReport> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            if (cleanUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Cloud Run Backend URL is not configured."))
            }
            runCatching {
                val start = System.currentTimeMillis()
                val req = Request.Builder()
                    .url("$cleanUrl/api/backend/status")
                    .withAuth(idToken)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val latency = System.currentTimeMillis() - start
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                    parseBackendStatusJson(body, latency)
                }
            }
        }

    suspend fun postCompilerDiagnostics(
        baseUrl: String,
        idToken: String?,
        target: String
    ): Result<BackendDiagnosticsReport> = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Cloud Run Backend URL is not configured."))
        }
        runCatching {
            val start = System.currentTimeMillis()
            val payload = JSONObject().put("target", target).toString()
            val req = Request.Builder()
                .url("$cleanUrl/api/compiler/diagnostics")
                .withAuth(idToken)
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                parseBackendStatusJson(body, latency)
            }
        }
    }

    fun parseBackendStatusJson(body: String, latencyMs: Long): BackendDiagnosticsReport {
        val json = JSONObject(body.ifBlank { "{}" })
        val services = json.optJSONObject("services") ?: JSONObject()

        fun parseSvc(key: String, title: String, category: String): ServiceHealthItem {
            val obj = services.optJSONObject(key) ?: JSONObject()
            val ok = obj.optBoolean("ok", false)
            return ServiceHealthItem(
                id = key,
                title = title,
                category = category,
                ok = ok,
                statusLabel = obj.optString("status", if (ok) "READY" else "ERROR"),
                latencyMs = obj.optLong("latencyMs", latencyMs),
                details = obj.optString("message", obj.optString("details", "")),
                version = obj.optString("version", "")
            )
        }

        val toolchainsObj = json.optJSONObject("toolchains") ?: JSONObject()
        val tcItems = listOf(
            "clang" to "Clang / LLVM",
            "cmake" to "CMake + Ninja",
            "ndk" to "Android NDK",
            "java" to "OpenJDK 17+",
            "gradle" to "Gradle + Android SDK",
            "pawncc" to "PawnCC",
            "arduino" to "Arduino CLI"
        ).map { (key, title) ->
            val t = toolchainsObj.optJSONObject(key) ?: JSONObject()
            val installed = t.optBoolean("installed", false)
            ServiceHealthItem(
                id = key,
                title = title,
                category = "Build Worker",
                ok = installed,
                statusLabel = if (installed) "INSTALLED" else "MISSING (EXIT 127)",
                version = t.optString("version", "unknown"),
                details = t.optString("path", "")
            )
        }

        return BackendDiagnosticsReport(
            checkedAtMs = System.currentTimeMillis(),
            backendApi = ServiceHealthItem(
                id = "backend_api",
                title = "Cloud Run Backend API",
                category = "Core API",
                ok = json.optBoolean("ok", true),
                statusLabel = "ONLINE",
                latencyMs = latencyMs,
                details = "Project: ${json.optString("gcpProjectId", "configured")} • Worker: ${json.optString("workerImage", "drx-build-worker")}",
                version = json.optString("version", "3.0.0")
            ),
            cloudBuild = parseSvc("cloudBuild", "Google Cloud Build", "Build Runner"),
            cloudStorage = parseSvc("cloudStorage", "Google Cloud Storage", "Artifact Bucket"),
            firestore = parseSvc("firestore", "Backend Firestore Sync", "Database"),
            toolchains = tcItems
        )
    }

    suspend fun fetchToolchains(baseUrl: String, idToken: String? = null): Result<List<ToolchainInfo>> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            if (cleanUrl.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Backend build server URL is not configured."))
            }
            runCatching {
                val request = Request.Builder()
                    .url("$cleanUrl/api/toolchains")
                    .withAuth(idToken)
                    .get()
                    .build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                    val body = resp.body?.string() ?: "{}"
                    val json = JSONObject(body)
                    val root = json.optJSONObject("toolchains") ?: json
                    fun parseEntry(key: String, name: String, cat: String, bin: String, hint: String): ToolchainInfo {
                        val obj = root.optJSONObject(key)
                        val installed = obj?.optBoolean("installed", false) ?: false
                        val ver = obj?.optString("version", "unknown") ?: "not detected"
                        return ToolchainInfo(
                            id = key,
                            name = name,
                            category = cat,
                            version = if (installed) ver else "Not installed on worker",
                            status = if (installed) ToolchainStatus.INSTALLED else ToolchainStatus.NOT_INSTALLED,
                            binaryName = bin,
                            installHint = hint
                        )
                    }
                    listOf(
                        parseEntry("clang", "Clang / LLVM", "Native C/C++", "clang", "Provided in build-worker/Dockerfile"),
                        parseEntry("cmake", "CMake + Ninja", "Native Build System", "cmake", "Provided in build-worker/Dockerfile"),
                        parseEntry("ndk", "Android NDK", "Android Native (.so)", "ndk-build", "Provided in build-worker/Dockerfile"),
                        parseEntry("java", "OpenJDK 17+", "Java / Kotlin", "java", "Provided in build-worker/Dockerfile"),
                        parseEntry("gradle", "Gradle + Android SDK", "APK / AAB Builder", "gradle", "Provided in build-worker/Dockerfile"),
                        parseEntry("pawncc", "Pawn Compiler (pawncc)", "SA-MP Scripting", "pawncc", "Provided in build-worker/Dockerfile"),
                        parseEntry("arduino", "Arduino CLI", "Embedded (.ino)", "arduino-cli", "Provided in build-worker/Dockerfile")
                    )
                }
            }
        }

    suspend fun uploadProjectArchive(
        baseUrl: String,
        idToken: String?,
        projectId: String,
        projectName: String,
        projectType: ProjectType,
        zipBytes: ByteArray
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        runCatching {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("projectId", projectId)
                .addFormDataPart("projectName", projectName)
                .addFormDataPart("projectType", projectType.name)
                .addFormDataPart(
                    "archive",
                    "$projectId.zip",
                    zipBytes.toRequestBody("application/zip".toMediaType())
                )
                .build()
            val req = Request.Builder()
                .url("$cleanUrl/api/projects/import")
                .withAuth(idToken)
                .post(multipart)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Upload failed HTTP ${resp.code}: $body")
                val json = JSONObject(body.ifBlank { "{}" })
                json.optString("sourceGcsUri", json.optString("projectId", projectId))
            }
        }
    }

    suspend fun startBuild(
        baseUrl: String,
        idToken: String?,
        projectId: String,
        projectName: String,
        projectType: ProjectType,
        compiler: String,
        architecture: String,
        buildType: String,
        outputFormat: String,
        cppStandard: String,
        optimizationLevel: String,
        sampPreset: Boolean,
        fqbn: String? = null
    ): Result<BackendBuildStartResult> = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        runCatching {
            val route = when {
                compiler.equals("arduino-cli", true) || projectType == ProjectType.ARDUINO_SKETCH -> "/api/arduino/compile"
                compiler.equals("pawncc", true) || projectType == ProjectType.PAWN_SAMP -> "/api/pawn/compile"
                compiler.equals("clang", true) || projectType == ProjectType.NATIVE_SO_LIBRARY || projectType == ProjectType.CLEO_AML_PLUGIN -> "/api/native/compile"
                projectType == ProjectType.WEBSITE_PROJECT || outputFormat.equals("zip", true) -> "/api/website/build"
                else -> "/api/android/build"
            }

            val payload = JSONObject().apply {
                put("projectId", projectId)
                put("projectName", projectName)
                put("projectType", projectType.name)
                put("compiler", compiler)
                put("architecture", architecture)
                put("buildType", buildType)
                put("outputFormat", outputFormat)
                put("cppStandard", cppStandard)
                put("optimizationLevel", optimizationLevel)
                put("sampPreset", sampPreset)
                if (fqbn != null) put("fqbn", fqbn)
            }.toString()

            val req = Request.Builder()
                .url("$cleanUrl$route")
                .withAuth(idToken)
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(body).optString("error", body) }.getOrDefault(body)
                    error("Build start failed HTTP ${resp.code}: $msg")
                }
                val json = JSONObject(body.ifBlank { "{}" })
                BackendBuildStartResult(
                    jobId = json.getString("jobId"),
                    cloudBuildId = json.optString("cloudBuildId", ""),
                    status = BuildStatus.fromRemote(json.optString("status", "QUEUED")),
                    endpointUsed = route
                )
            }
        }
    }

    suspend fun getBuildStatus(baseUrl: String, idToken: String?, jobId: String): Result<BackendJobStatus> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            runCatching {
                val req = Request.Builder()
                    .url("$cleanUrl/api/build/status/$jobId")
                    .withAuth(idToken)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Status failed HTTP ${resp.code}: $body")
                    val json = JSONObject(body.ifBlank { "{}" })
                    BackendJobStatus(
                        jobId = jobId,
                        status = BuildStatus.fromRemote(json.optString("status", "RUNNING")),
                        stage = json.optInt("stage", 6),
                        exitCode = if (json.isNull("exitCode")) null else json.optInt("exitCode"),
                        cloudBuildId = json.optString("cloudBuildId", ""),
                        outputFileName = json.optString("outputFileName", ""),
                        artifactUrl = json.optString("artifactUrl", ""),
                        missingBinary = json.optString("missingBinary", ""),
                        errorSummary = json.optString("errorSummary", ""),
                        durationMs = json.optLong("durationMs", 0L)
                    )
                }
            }
        }

    suspend fun getBuildLogs(baseUrl: String, idToken: String?, jobId: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            runCatching {
                val req = Request.Builder()
                    .url("$cleanUrl/api/build/logs/$jobId")
                    .withAuth(idToken)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Logs failed HTTP ${resp.code}")
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    val arr = json.optJSONArray("logs") ?: return@use emptyList()
                    (0 until arr.length()).map { arr.getString(it) }
                }
            }
        }

    suspend fun streamBuildLogsSse(
        baseUrl: String,
        idToken: String?,
        jobId: String,
        onEvent: (status: BuildStatus, stage: Int, lines: List<String>) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        runCatching {
            val sseClient = client.newBuilder()
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build()
            val req = Request.Builder()
                .url("$cleanUrl/api/build/logs/$jobId/stream")
                .header("Accept", "text/event-stream")
                .withAuth(idToken)
                .get()
                .build()
            sseClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("SSE stream failed HTTP ${resp.code}")
                val source = resp.body?.source() ?: error("Empty SSE stream")
                while (!source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    if (line.startsWith("data:")) {
                        val payload = line.removePrefix("data:").trim()
                        if (payload.isNotBlank()) {
                            val json = JSONObject(payload)
                            val st = BuildStatus.fromRemote(json.optString("status", "RUNNING"))
                            val stage = json.optInt("stage", 6)
                            val arr = json.optJSONArray("lines")
                            val lines = if (arr != null) (0 until arr.length()).map { arr.getString(it) } else emptyList()
                            onEvent(st, stage, lines)
                            if (st.isTerminal) break
                        }
                    }
                }
            }
        }
    }

    suspend fun fetchRemoteProjects(baseUrl: String, idToken: String?): Result<List<String>> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            runCatching {
                val req = Request.Builder()
                    .url("$cleanUrl/api/projects")
                    .withAuth(idToken)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Projects fetch failed HTTP ${resp.code}")
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    val arr = json.optJSONArray("projects") ?: return@use emptyList()
                    (0 until arr.length()).map { arr.getJSONObject(it).optString("id") }
                }
            }
        }

    suspend fun deleteRemoteProject(baseUrl: String, idToken: String?, projectId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            runCatching {
                val req = Request.Builder()
                    .url("$cleanUrl/api/projects/$projectId")
                    .withAuth(idToken)
                    .delete()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Delete remote project failed HTTP ${resp.code}")
                }
            }
        }

    suspend fun downloadArtifact(baseUrl: String, idToken: String?, jobId: String): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            runCatching {
                val req = Request.Builder()
                    .url("$cleanUrl/api/build/download/$jobId")
                    .withAuth(idToken)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Artifact download failed HTTP ${resp.code}")
                    resp.body?.bytes() ?: error("Empty artifact payload")
                }
            }
        }

    suspend fun cancelBuild(baseUrl: String, idToken: String?, jobId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            runCatching {
                val payload = JSONObject().put("jobId", jobId).toString()
                val req = Request.Builder()
                    .url("$cleanUrl/api/build/cancel")
                    .withAuth(idToken)
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().close()
            }
        }

    suspend fun fetchBuildHistory(baseUrl: String, idToken: String?): Result<List<BackendJobStatus>> =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            runCatching {
                val req = Request.Builder()
                    .url("$cleanUrl/api/build/history")
                    .withAuth(idToken)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("History failed HTTP ${resp.code}")
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    val arr = json.optJSONArray("history") ?: return@use emptyList()
                    (0 until arr.length()).map { idx ->
                        val item = arr.getJSONObject(idx)
                        BackendJobStatus(
                            jobId = item.optString("id"),
                            status = BuildStatus.fromRemote(item.optString("status", "IDLE")),
                            stage = item.optInt("stage", 1),
                            exitCode = if (item.isNull("exitCode")) null else item.optInt("exitCode"),
                            outputFileName = item.optString("outputFileName", ""),
                            artifactUrl = item.optString("artifactUrl", ""),
                            missingBinary = item.optString("missingBinary", ""),
                            errorSummary = item.optString("errorSummary", ""),
                            durationMs = item.optLong("durationMs", 0L)
                        )
                    }
                }
            }
        }

    fun connectWebSocketLogs(
        baseUrl: String,
        idToken: String?,
        onLine: (String) -> Unit,
        onClosed: (String) -> Unit
    ): okhttp3.WebSocket? {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank()) return null
        val wsUrl = cleanUrl
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") + "/ws/logs"
        val reqBuilder = Request.Builder().url(wsUrl)
        if (!idToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $idToken")
        }
        return client.newWebSocket(reqBuilder.build(), object : okhttp3.WebSocketListener() {
            override fun onMessage(webSocket: okhttp3.WebSocket, text: String) {
                onLine(text)
            }

            override fun onFailure(webSocket: okhttp3.WebSocket, t: Throwable, response: okhttp3.Response?) {
                onClosed(t.message ?: "WebSocket disconnected")
            }
        })
    }

    suspend fun deployWebsiteBundle(
        deployEndpointUrl: String,
        idToken: String?,
        projectName: String,
        zipBytes: ByteArray
    ): Result<String> = withContext(Dispatchers.IO) {
        if (deployEndpointUrl.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Deployment endpoint URL is not configured."))
        }
        runCatching {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("projectName", projectName)
                .addFormDataPart("bundle", "$projectName.zip", zipBytes.toRequestBody("application/zip".toMediaType()))
                .build()
            val req = Request.Builder()
                .url(deployEndpointUrl)
                .withAuth(idToken)
                .post(multipart)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Deploy failed HTTP ${resp.code}: ${resp.message}")
                val body = resp.body?.string().orEmpty()
                runCatching { JSONObject(body).optString("url", "Deployed (HTTP ${resp.code})") }
                    .getOrDefault("Deployed (HTTP ${resp.code})")
            }
        }
    }

    /**
     * Real on-device static code diagnostics (brace balancing, JSON syntax validation,
     * binary file compile guard, Pawn/C++/Arduino common syntax checks).
     */
    fun runStaticDiagnostics(filePath: String, content: String): List<DiagnosticIssue> {
        val profile = LanguageProfile.fromFileName(filePath)
        val issues = mutableListOf<DiagnosticIssue>()
        if (profile.isBinaryArtifact) {
            issues.add(
                DiagnosticIssue(
                    filePath = filePath,
                    line = 1,
                    severity = LogSeverity.WARN,
                    message = "Binary library/artifact (${profile.displayName}) cannot be recompiled directly without source & build config."
                )
            )
            return issues
        }
        if (profile == LanguageProfile.JSON && content.isNotBlank()) {
            try {
                val reader = com.squareup.moshi.JsonReader.of(okio.Buffer().writeUtf8(content))
                reader.readJsonValue()
                if (reader.peek() != com.squareup.moshi.JsonReader.Token.END_DOCUMENT) {
                    error("Unexpected trailing JSON tokens")
                }
            } catch (e: Exception) {
                issues.add(
                    DiagnosticIssue(
                        filePath = filePath,
                        line = 1,
                        severity = LogSeverity.ERROR,
                        message = "Invalid JSON: ${e.message ?: "Syntax error"}"
                    )
                )
            }
        }

        if (profile in setOf(
                LanguageProfile.C, LanguageProfile.CPP, LanguageProfile.PAWN,
                LanguageProfile.JAVA, LanguageProfile.KOTLIN, LanguageProfile.ARDUINO,
                LanguageProfile.JAVASCRIPT, LanguageProfile.TYPESCRIPT, LanguageProfile.CSS
            )
        ) {
            var depth = 0
            var firstUnclosedLine = 1
            val lines = content.lines()
            lines.forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("//")) {
                    for (ch in line) {
                        if (ch == '{') {
                            if (depth == 0) firstUnclosedLine = idx + 1
                            depth++
                        } else if (ch == '}') {
                            depth--
                            if (depth < 0) {
                                issues.add(
                                    DiagnosticIssue(
                                        filePath, idx + 1, LogSeverity.ERROR,
                                        "Unexpected closing brace '}'"
                                    )
                                )
                                depth = 0
                            }
                        }
                    }
                }
                if (profile == LanguageProfile.ARDUINO && trimmed.contains("Serial.print") && !content.contains("Serial.begin")) {
                    issues.add(
                        DiagnosticIssue(
                            filePath, idx + 1, LogSeverity.WARN,
                            "Serial output used without Serial.begin(...) initialization."
                        )
                    )
                }
                if (profile == LanguageProfile.PAWN && trimmed.startsWith("public ") && !trimmed.contains("(")) {
                    issues.add(
                        DiagnosticIssue(
                            filePath, idx + 1, LogSeverity.ERROR,
                            "Malformed Pawn public function declaration."
                        )
                    )
                }
            }
            if (depth > 0) {
                issues.add(
                    DiagnosticIssue(
                        filePath, firstUnclosedLine, LogSeverity.ERROR,
                        "Unclosed block '{' ($depth brace(s) unclosed)."
                    )
                )
            }
        }
        return issues
    }
}
