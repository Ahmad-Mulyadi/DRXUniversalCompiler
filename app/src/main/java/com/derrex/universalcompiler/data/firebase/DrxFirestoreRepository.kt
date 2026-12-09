package com.derrex.universalcompiler.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.derrex.universalcompiler.R
import com.derrex.universalcompiler.data.model.BuildRecord
import com.derrex.universalcompiler.data.model.BuildStatus
import com.derrex.universalcompiler.data.model.BuildType
import com.derrex.universalcompiler.data.model.DrxProject
import com.derrex.universalcompiler.data.model.DrxThemeMode
import com.derrex.universalcompiler.data.model.OutputFormat
import com.derrex.universalcompiler.data.model.ProjectBuildConfig
import com.derrex.universalcompiler.data.model.ProjectType
import com.derrex.universalcompiler.data.model.TargetArchitecture
import com.derrex.universalcompiler.data.preferences.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.DocumentId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FirestoreProjectDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val type: String = ProjectType.ANDROID_KOTLIN.name,
    val version: String = "1.0.0",
    val versionCode: Int = 1,
    val packageName: String = "com.derrex.app",
    val relativeFolder: String = "",
    val description: String = "",
    val gitBranch: String = "main",
    val compiler: String = "Auto-Detect",
    val architecture: String = TargetArchitecture.ARM64_V8A.name,
    val buildType: String = BuildType.DEBUG.name,
    val outputFormat: String = OutputFormat.APK.name,
    val lastBuildStatus: String = BuildStatus.IDLE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreBuildDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val version: String = "1.0.0",
    val compilerVersion: String = "",
    val architecture: String = "",
    val outputFormat: String = "",
    val outputFileName: String = "",
    val outputPath: String = "",
    val artifactUrl: String = "",
    val status: String = BuildStatus.QUEUED.name,
    val stageNumber: Int = 1,
    val durationMs: Long = 0L,
    val exitCode: Int = -1,
    val missingBinary: String = "",
    val errorSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestorePrefsDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val themeMode: String = DrxThemeMode.DRX_DARK.name,
    val customAccentHex: Long = 0xFF8B5CF6L,
    val backendUrl: String = "",
    val editorFontSizeSp: Int = 13,
    val wordWrap: Boolean = false,
    val showMinimap: Boolean = true,
    val gitAuthorName: String = "DerreX",
    val highThinking: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class DrxFirestoreRepository(context: Context) {

    private val databaseId: String = context.getString(R.string.firestore_database_id)
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required for cloud sync")

    private fun projectsCol(uid: String) = db.collection("users").document(uid).collection("projects")
    private fun buildsCol(uid: String) = db.collection("users").document(uid).collection("builds")
    private fun prefsDoc(uid: String) = db.collection("users").document(uid).collection("preferences").document("settings")

    fun observeProjects(uid: String): Flow<List<FirestoreProjectDoc>> = callbackFlow {
        val path = "users/$uid/projects"
        val registration = projectsCol(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreProjectDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeBuildHistory(uid: String): Flow<List<FirestoreBuildDoc>> = callbackFlow {
        val path = "users/$uid/builds"
        val registration = buildsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(handleFirestoreError(error, OperationType.LIST, path))
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreBuildDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observePreferences(uid: String): Flow<FirestorePrefsDoc?> = callbackFlow {
        val path = "users/$uid/preferences/settings"
        val registration = prefsDoc(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(handleFirestoreError(error, OperationType.GET, path))
                return@addSnapshotListener
            }
            val prefs = snapshot?.toObject(
                FirestorePrefsDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            trySend(prefs)
        }
        awaitClose { registration.remove() }
    }

    suspend fun upsertProject(project: DrxProject): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeId = sanitizeDocId(project.id)
        val path = "users/$uid/projects/$safeId"
        return try {
            val docRef = projectsCol(uid).document(safeId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = mapOf(
                    "name" to project.name.take(120).ifBlank { "DRXProject" },
                    "type" to project.type.name,
                    "version" to project.version.take(32).ifBlank { "1.0.0" },
                    "versionCode" to project.versionCode.coerceIn(1, 1_000_000),
                    "packageName" to project.packageName.take(120).ifBlank { "com.derrex.app" },
                    "relativeFolder" to project.relativeFolder.take(200),
                    "description" to project.description.take(500),
                    "gitBranch" to project.gitBranch.take(64).ifBlank { "main" },
                    "compiler" to project.buildConfig.compiler.take(64).ifBlank { "Auto-Detect" },
                    "architecture" to project.buildConfig.architecture.name,
                    "buildType" to project.buildConfig.buildType.name,
                    "outputFormat" to project.buildConfig.outputFormat.name,
                    "lastBuildStatus" to project.lastBuildStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "name" to project.name.take(120).ifBlank { "DRXProject" },
                    "type" to project.type.name,
                    "version" to project.version.take(32).ifBlank { "1.0.0" },
                    "versionCode" to project.versionCode.coerceIn(1, 1_000_000),
                    "packageName" to project.packageName.take(120).ifBlank { "com.derrex.app" },
                    "relativeFolder" to project.relativeFolder.take(200),
                    "description" to project.description.take(500),
                    "gitBranch" to project.gitBranch.take(64).ifBlank { "main" },
                    "compiler" to project.buildConfig.compiler.take(64).ifBlank { "Auto-Detect" },
                    "architecture" to project.buildConfig.architecture.name,
                    "buildType" to project.buildConfig.buildType.name,
                    "outputFormat" to project.buildConfig.outputFormat.name,
                    "lastBuildStatus" to project.lastBuildStatus.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeId = sanitizeDocId(projectId)
        val path = "users/$uid/projects/$safeId"
        return try {
            projectsCol(uid).document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, path))
        }
    }

    suspend fun upsertBuildRecord(
        record: BuildRecord,
        stageNumber: Int,
        artifactUrl: String = "",
        missingBinary: String = "",
        errorSummary: String = ""
    ): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeBuildId = sanitizeDocId(record.id)
        val safeProjId = sanitizeDocId(record.projectId)
        val path = "users/$uid/builds/$safeBuildId"
        return try {
            val docRef = buildsCol(uid).document(safeBuildId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = mapOf(
                    "status" to record.status.name,
                    "stageNumber" to stageNumber.coerceIn(1, 14),
                    "durationMs" to record.durationMs.coerceAtLeast(0L),
                    "exitCode" to record.exitCode,
                    "outputFileName" to record.outputFileName.take(160),
                    "outputPath" to record.outputPath.take(300),
                    "artifactUrl" to artifactUrl.take(500),
                    "missingBinary" to missingBinary.take(120),
                    "errorSummary" to errorSummary.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "projectId" to safeProjId,
                    "projectName" to record.projectName.take(120).ifBlank { "DRXProject" },
                    "version" to record.version.take(32).ifBlank { "1.0.0" },
                    "compilerVersion" to record.compilerVersion.take(64).ifBlank { "Auto-Detect" },
                    "architecture" to record.architecture.take(32).ifBlank { "arm64-v8a" },
                    "outputFormat" to record.outputFormat.take(16).ifBlank { "apk" },
                    "outputFileName" to record.outputFileName.take(160),
                    "outputPath" to record.outputPath.take(300),
                    "artifactUrl" to artifactUrl.take(500),
                    "status" to record.status.name,
                    "stageNumber" to stageNumber.coerceIn(1, 14),
                    "durationMs" to record.durationMs.coerceAtLeast(0L),
                    "exitCode" to record.exitCode,
                    "missingBinary" to missingBinary.take(120),
                    "errorSummary" to errorSummary.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    suspend fun savePreferences(settings: UserSettings): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/preferences/settings"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "themeMode" to settings.themeMode.name,
                "customAccentHex" to settings.customAccentHex,
                "backendUrl" to settings.backendUrl.take(300),
                "editorFontSizeSp" to settings.editorFontSizeSp.coerceIn(10, 24),
                "wordWrap" to settings.wordWrap,
                "showMinimap" to settings.showMinimap,
                "gitAuthorName" to settings.gitAuthorName.take(80).ifBlank { "DerreX" },
                "highThinking" to settings.highThinkingDefault,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            prefsDoc(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    suspend fun probeHealth(): Result<Long> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/preferences/settings"
        return try {
            val start = System.currentTimeMillis()
            prefsDoc(uid).get().await()
            Result.success(System.currentTimeMillis() - start)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, path))
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return cleaned.take(128).ifBlank { "doc_${System.currentTimeMillis()}" }
    }

    companion object {
        fun toBuildRecord(doc: FirestoreBuildDoc): BuildRecord {
            val status = runCatching { BuildStatus.valueOf(doc.status) }.getOrDefault(BuildStatus.FAILED)
            val dateMs = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            return BuildRecord(
                id = doc.id,
                projectId = doc.projectId,
                projectName = doc.projectName,
                version = doc.version,
                buildDate = dateMs,
                compilerVersion = doc.compilerVersion,
                architecture = doc.architecture,
                outputFormat = doc.outputFormat,
                outputFileName = doc.outputFileName,
                outputPath = doc.outputPath,
                status = status,
                durationMs = doc.durationMs,
                exitCode = doc.exitCode,
                artifactUrl = doc.artifactUrl,
                missingBinary = doc.missingBinary,
                errorSummary = doc.errorSummary
            )
        }

        fun toDrxProjectMeta(doc: FirestoreProjectDoc, buildHistory: List<BuildRecord>): DrxProject {
            val pType = runCatching { ProjectType.valueOf(doc.type) }.getOrDefault(ProjectType.ANDROID_KOTLIN)
            val arch = runCatching { TargetArchitecture.valueOf(doc.architecture) }.getOrDefault(TargetArchitecture.ARM64_V8A)
            val bType = runCatching { BuildType.valueOf(doc.buildType) }.getOrDefault(BuildType.DEBUG)
            val fmt = runCatching { OutputFormat.valueOf(doc.outputFormat) }.getOrDefault(pType.defaultOutputFormat)
            val status = runCatching { BuildStatus.valueOf(doc.lastBuildStatus) }.getOrDefault(BuildStatus.IDLE)
            return DrxProject(
                id = doc.id,
                name = doc.name,
                type = pType,
                version = doc.version,
                versionCode = doc.versionCode,
                packageName = doc.packageName,
                relativeFolder = doc.relativeFolder.ifBlank { "Projects/${pType.folderCategory}/${doc.name}" },
                description = doc.description,
                buildConfig = ProjectBuildConfig(
                    compiler = doc.compiler,
                    architecture = arch,
                    buildType = bType,
                    outputFormat = fmt
                ),
                buildHistory = buildHistory,
                gitBranch = doc.gitBranch,
                lastModified = doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                lastBuildStatus = status
            )
        }
    }
}
