package com.derrex.universalcompiler.data.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import android.provider.DocumentsContract
import com.derrex.universalcompiler.data.model.BuildRecord
import com.derrex.universalcompiler.data.model.BuildStatus
import com.derrex.universalcompiler.data.model.BuildType
import com.derrex.universalcompiler.data.model.DrxProject
import com.derrex.universalcompiler.data.model.GitCommitEntry
import com.derrex.universalcompiler.data.model.OutputFormat
import com.derrex.universalcompiler.data.model.ProjectBuildConfig
import com.derrex.universalcompiler.data.model.ProjectFileNode
import com.derrex.universalcompiler.data.model.ProjectType
import com.derrex.universalcompiler.data.model.StorageStats
import com.derrex.universalcompiler.data.model.TargetArchitecture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class DrxStorageManager(private val context: Context) {

    companion object {
        const val ROOT_DIR_NAME = "DRXUniversal"
        private const val PROJECT_JSON = "project.json"

        val REQUIRED_TREE = listOf(
            "Projects/Android",
            "Projects/Native",
            "Projects/Pawn",
            "Projects/Arduino",
            "Projects/Websites",
            "Builds/APK",
            "Builds/AAB",
            "Builds/SO",
            "Builds/AMX",
            "Builds/Archives",
            "Sources/C",
            "Sources/CPP",
            "Sources/Java",
            "Sources/Kotlin",
            "Sources/Pawn",
            "Sources/Arduino",
            "Sources/Web",
            "Libraries/Native",
            "Libraries/Arduino",
            "Libraries/Pawn",
            "Libraries/Android",
            "Toolchains/Clang",
            "Toolchains/AndroidNDK",
            "Toolchains/AndroidSDK",
            "Toolchains/JDK",
            "Toolchains/PawnCompiler",
            "Toolchains/Arduino",
            "Assets/Icons",
            "Assets/Images",
            "Assets/Fonts",
            "Assets/WebsiteAssets",
            "Templates",
            "Backups",
            "Logs/BuildLogs",
            "Logs/SystemLogs",
            "Logs/CompilerLogs",
            "Logs/ErrorLogs",
            "Cache",
            "Exports",
            "Config/AppConfig",
            "Config/CompilerConfig",
            "Config/ThemeConfig",
            "Config/UserPreferences"
        )
    }

    val appRootDir: File
        get() {
            val base = context.getExternalFilesDir(null) ?: context.filesDir
            return File(base, ROOT_DIR_NAME)
        }

    suspend fun ensureInitialized(safTreeUri: Uri? = null): Boolean = withContext(Dispatchers.IO) {
        val root = appRootDir
        if (!root.exists()) root.mkdirs()
        REQUIRED_TREE.forEach { sub ->
            val dir = File(root, sub)
            if (!dir.exists()) dir.mkdirs()
        }
        if (safTreeUri != null) {
            ensureSafDirectoryTree(safTreeUri)
        }
        verifyFolderStructure()
    }

    fun verifyFolderStructure(): Boolean {
        val root = appRootDir
        return root.exists() && REQUIRED_TREE.all { File(root, it).exists() }
    }

    fun takePersistableSafPermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(uri, flags)
    }

    private fun ensureSafDirectoryTree(treeUri: Uri) {
        runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val drxDocUri = findOrCreateSafDir(treeUri, rootDocUri, ROOT_DIR_NAME) ?: return
            REQUIRED_TREE.forEach { relPath ->
                var current = drxDocUri
                for (segment in relPath.split('/')) {
                    current = findOrCreateSafDir(treeUri, current, segment) ?: break
                }
            }
        }
    }

    private fun findOrCreateSafDir(treeUri: Uri, parentDocUri: Uri, name: String): Uri? {
        val parentDocId = DocumentsContract.getDocumentId(parentDocUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0)
                val displayName = cursor.getString(1)
                val mime = cursor.getString(2)
                if (displayName == name && mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return DocumentsContract.createDocument(
            context.contentResolver,
            parentDocUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            name
        )
    }

    suspend fun seedStarterProjectsIfEmpty(): List<DrxProject> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val existing = loadAllProjects()
        if (existing.isNotEmpty()) return@withContext existing

        val starters = listOf(
            Triple("DRXNativeCore", ProjectType.NATIVE_SO_LIBRARY, "com.derrex.nativecore"),
            Triple("SanAndreasGM", ProjectType.PAWN_SAMP, "com.derrex.samp"),
            Triple("NeonPulseApp", ProjectType.ANDROID_KOTLIN, "com.derrex.neonpulse"),
            Triple("ServoTelemetry", ProjectType.ARDUINO_SKETCH, "com.derrex.servo"),
            Triple("DRXPortfolio", ProjectType.WEBSITE_PROJECT, "com.derrex.web")
        )
        starters.map { (name, type, pkg) ->
            createProject(name, type, pkg, "Starter $type workspace", seedTemplate = true)
        }
    }

    suspend fun createProject(
        name: String,
        type: ProjectType,
        packageName: String = "com.derrex.${name.lowercase().replace(Regex("[^a-z0-9]"), "")}",
        description: String = "",
        seedTemplate: Boolean = true
    ): DrxProject = withContext(Dispatchers.IO) {
        ensureInitialized()
        val sanitized = sanitizeFolderName(name)
        val categoryDir = if (type == ProjectType.EMPTY) "Projects" else "Projects/${type.folderCategory}"
        var folderName = sanitized
        var suffix = 2
        while (File(appRootDir, "$categoryDir/$folderName").exists()) {
            folderName = "${sanitized}_$suffix"
            suffix++
        }
        val relFolder = "$categoryDir/$folderName"
        val projectDir = File(appRootDir, relFolder)
        projectDir.mkdirs()

        val project = DrxProject(
            name = name.trim(),
            type = type,
            packageName = packageName,
            relativeFolder = relFolder,
            description = description.ifBlank { type.description },
            buildConfig = ProjectBuildConfig(
                outputFormat = type.defaultOutputFormat,
                sampPreset = type == ProjectType.PAWN_SAMP
            ),
            gitCommits = listOf(
                GitCommitEntry(
                    hash = shortSha("${name}_${System.currentTimeMillis()}"),
                    message = "Initial project scaffold",
                    author = "DerreX",
                    timestamp = System.currentTimeMillis(),
                    changedFilesCount = if (seedTemplate) 1 else 0
                )
            )
        )
        saveProjectMetadata(project)

        if (seedTemplate) {
            val files = ProjectTemplates.starterFilesFor(type, name.trim(), packageName)
            files.forEach { (relPath, content) ->
                writeProjectFile(project, relPath, content)
            }
        }
        project
    }

    suspend fun loadAllProjects(): List<DrxProject> = withContext(Dispatchers.IO) {
        val projectsRoot = File(appRootDir, "Projects")
        if (!projectsRoot.exists()) return@withContext emptyList()
        val results = mutableListOf<DrxProject>()
        projectsRoot.walkTopDown()
            .filter { it.isFile && it.name == PROJECT_JSON }
            .forEach { file ->
                parseProjectJson(file)?.let { results.add(it) }
            }
        results.sortedByDescending { it.lastModified }
    }

    suspend fun saveProjectMetadata(project: DrxProject) = withContext(Dispatchers.IO) {
        val dir = File(appRootDir, project.relativeFolder)
        if (!dir.exists()) dir.mkdirs()
        val json = serializeProjectJson(project)
        writeFileAtomically(File(dir, PROJECT_JSON), json.toString(2).toByteArray(Charsets.UTF_8))
    }

    suspend fun listProjectFiles(project: DrxProject): List<ProjectFileNode> = withContext(Dispatchers.IO) {
        val dir = File(appRootDir, project.relativeFolder)
        if (!dir.exists()) return@withContext emptyList()
        dir.walkTopDown()
            .filter { it != dir && it.name != PROJECT_JSON }
            .map { f ->
                val rel = f.relativeTo(dir).path.replace('\\', '/')
                ProjectFileNode(
                    relativePath = rel,
                    name = f.name,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isFile) f.length() else 0L,
                    lastModified = f.lastModified()
                )
            }
            .sortedWith(compareBy<ProjectFileNode> { !it.isDirectory }.thenBy { it.relativePath })
            .toList()
    }

    suspend fun readProjectFile(project: DrxProject, relativePath: String): String = withContext(Dispatchers.IO) {
        val target = resolveSafeProjectPath(project, relativePath) ?: return@withContext ""
        if (target.exists() && target.isFile) target.readText(Charsets.UTF_8) else ""
    }

    suspend fun writeProjectFile(project: DrxProject, relativePath: String, content: String): Boolean =
        withContext(Dispatchers.IO) {
            val target = resolveSafeProjectPath(project, relativePath) ?: return@withContext false
            target.parentFile?.mkdirs()
            writeFileAtomically(target, content.toByteArray(Charsets.UTF_8))
            true
        }

    suspend fun deleteProjectFile(project: DrxProject, relativePath: String): Boolean =
        withContext(Dispatchers.IO) {
            val target = resolveSafeProjectPath(project, relativePath) ?: return@withContext false
            if (target.exists()) target.deleteRecursively() else false
        }

    suspend fun renameProject(project: DrxProject, newName: String): DrxProject = withContext(Dispatchers.IO) {
        val updated = project.copy(name = newName.trim(), lastModified = System.currentTimeMillis())
        saveProjectMetadata(updated)
        updated
    }

    suspend fun duplicateProject(project: DrxProject): DrxProject = withContext(Dispatchers.IO) {
        val copyName = "${project.name}_Copy"
        val duplicated = createProject(
            name = copyName,
            type = project.type,
            packageName = project.packageName,
            description = project.description,
            seedTemplate = false
        )
        val srcDir = File(appRootDir, project.relativeFolder)
        val dstDir = File(appRootDir, duplicated.relativeFolder)
        srcDir.walkTopDown().filter { it.isFile && it.name != PROJECT_JSON }.forEach { srcFile ->
            val rel = srcFile.relativeTo(srcDir).path
            val dstFile = File(dstDir, rel)
            dstFile.parentFile?.mkdirs()
            srcFile.copyTo(dstFile, overwrite = true)
        }
        duplicated
    }

    suspend fun deleteProject(project: DrxProject): Boolean = withContext(Dispatchers.IO) {
        val dir = File(appRootDir, project.relativeFolder)
        if (dir.exists()) dir.deleteRecursively() else false
    }

    suspend fun importZipIntoNewProject(zipUri: Uri, projectName: String, type: ProjectType): DrxProject? =
        withContext(Dispatchers.IO) {
            val project = createProject(name = projectName, type = type, seedTemplate = false)
            val destDir = File(appRootDir, project.relativeFolder)
            val destCanonical = destDir.canonicalPath
            var importedCount = 0

            context.contentResolver.openInputStream(zipUri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val outFile = File(destDir, entry.name)
                        // Strict Zip-Slip Path Traversal protection
                        if (!outFile.canonicalPath.startsWith(destCanonical + File.separator)) {
                            throw SecurityException("Blocked path traversal entry: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                zis.copyTo(fos)
                            }
                            importedCount++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
            if (importedCount == 0) {
                deleteProject(project)
                return@withContext null
            }
            val updated = project.copy(lastModified = System.currentTimeMillis())
            saveProjectMetadata(updated)
            updated
        }

    suspend fun importSingleFileToProject(project: DrxProject, sourceUri: Uri, fileName: String): Boolean =
        withContext(Dispatchers.IO) {
            val safeName = sanitizeFolderName(fileName, keepDots = true)
            val target = resolveSafeProjectPath(project, safeName) ?: return@withContext false
            target.parentFile?.mkdirs()
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                val bytes = input.readBytes()
                writeFileAtomically(target, bytes)
                true
            } ?: false
        }

    suspend fun exportProjectZipToUri(project: DrxProject, targetUri: Uri): Boolean = withContext(Dispatchers.IO) {
        val srcDir = File(appRootDir, project.relativeFolder)
        if (!srcDir.exists()) return@withContext false
        context.contentResolver.openOutputStream(targetUri)?.use { os ->
            ZipOutputStream(os).use { zos ->
                zipDirectory(srcDir, srcDir, zos)
            }
            true
        } ?: false
    }

    suspend fun exportProjectToExportsDir(project: DrxProject): File = withContext(Dispatchers.IO) {
        val exportsDir = File(appRootDir, "Exports")
        exportsDir.mkdirs()
        val zipFile = nonOverwritingFile(exportsDir, "DRX_${sanitizeFolderName(project.name)}_${project.version}.zip")
        val srcDir = File(appRootDir, project.relativeFolder)
        FileOutputStream(zipFile).use { fos ->
            ZipOutputStream(fos).use { zos ->
                zipDirectory(srcDir, srcDir, zos)
            }
        }
        zipFile
    }

    suspend fun exportBuildWorkerKit(): File = withContext(Dispatchers.IO) {
        val exportsDir = File(appRootDir, "Exports")
        exportsDir.mkdirs()
        val outFile = File(exportsDir, "drx-build-worker-kit.zip")
        FileOutputStream(outFile).use { fos ->
            ZipOutputStream(fos).use { zos ->
                val entries = mapOf(
                    "server.js" to ProjectTemplates.buildWorkerServerJs,
                    "Dockerfile" to ProjectTemplates.buildWorkerDockerfile,
                    "package.json" to ProjectTemplates.buildWorkerPackageJson,
                    "README.md" to "# DRX Build Worker\n\nRun with Docker:\n`docker build -t drx-worker . && docker run -p 3080:3080 drx-worker`\n"
                )
                entries.forEach { (name, content) ->
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
        }
        outFile
    }

    suspend fun zipProjectToBytes(project: DrxProject): ByteArray = withContext(Dispatchers.IO) {
        val srcDir = File(appRootDir, project.relativeFolder)
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zipDirectory(srcDir, srcDir, zos)
        }
        baos.toByteArray()
    }

    fun formatBuildOutputName(
        projectName: String,
        version: String,
        buildType: BuildType,
        architecture: TargetArchitecture,
        format: OutputFormat
    ): String {
        val cleanName = sanitizeFolderName(projectName)
        return when (format) {
            OutputFormat.APK, OutputFormat.AAB ->
                "DRX_${cleanName}_${version}_${buildType.label}.${format.extension}"
            OutputFormat.SO ->
                "DRX_${cleanName}_${version}_${architecture.abi.uppercase()}.so"
            OutputFormat.AMX ->
                "DRX_${cleanName}_${version}.amx"
            OutputFormat.HEX ->
                "DRX_${cleanName}_${version}_${buildType.label}.hex"
            OutputFormat.ZIP ->
                "DRX_${cleanName}_${version}_${buildType.label}_${architecture.abi}.zip"
        }
    }

    suspend fun saveBuildArtifact(
        project: DrxProject,
        format: OutputFormat,
        buildType: BuildType,
        architecture: TargetArchitecture,
        bytes: ByteArray
    ): File = withContext(Dispatchers.IO) {
        val subFolder = when (format) {
            OutputFormat.APK -> "Builds/APK"
            OutputFormat.AAB -> "Builds/AAB"
            OutputFormat.SO -> "Builds/SO"
            OutputFormat.AMX -> "Builds/AMX"
            OutputFormat.HEX, OutputFormat.ZIP -> "Builds/Archives"
        }
        val targetDir = File(appRootDir, subFolder).apply { mkdirs() }
        val fileName = formatBuildOutputName(project.name, project.version, buildType, architecture, format)
        val targetFile = nonOverwritingFile(targetDir, fileName)
        writeFileAtomically(targetFile, bytes)
        targetFile
    }

    suspend fun writeLogFile(subFolder: String, prefix: String, content: String): File = withContext(Dispatchers.IO) {
        val dir = File(appRootDir, "Logs/$subFolder").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "${prefix}_$stamp.log")
        writeFileAtomically(file, content.toByteArray(Charsets.UTF_8))
        file
    }

    suspend fun createBackup(): File = withContext(Dispatchers.IO) {
        val backupsDir = File(appRootDir, "Backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = nonOverwritingFile(backupsDir, "DRX_Backup_$stamp.zip")
        val projectsDir = File(appRootDir, "Projects")
        val manifestJson = JSONObject()
        val filesJson = JSONArray()

        FileOutputStream(outFile).use { fos ->
            ZipOutputStream(fos).use { zos ->
                if (projectsDir.exists()) {
                    projectsDir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = "Projects/" + f.relativeTo(projectsDir).path.replace('\\', '/')
                        val bytes = f.readBytes()
                        zos.putNextEntry(ZipEntry(rel))
                        zos.write(bytes)
                        zos.closeEntry()

                        filesJson.put(JSONObject().apply {
                            put("path", rel)
                            put("sha256", sha256Hex(bytes))
                        })
                    }
                }
                manifestJson.put("version", "2.0.0")
                manifestJson.put("createdAt", System.currentTimeMillis())
                manifestJson.put("files", filesJson)
                zos.putNextEntry(ZipEntry("backup_manifest.json"))
                zos.write(manifestJson.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        outFile
    }

    suspend fun restoreBackup(backupFile: File): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!backupFile.exists()) return@withContext false to "Backup file not found."
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(FileInputStream(backupFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val manifestBytes = entries["backup_manifest.json"]
            ?: return@withContext false to "Invalid backup: missing integrity manifest."
        val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
        val filesArr = manifest.getJSONArray("files")
        for (i in 0 until filesArr.length()) {
            val item = filesArr.getJSONObject(i)
            val path = item.getString("path")
            val expectedHash = item.getString("sha256")
            val data = entries[path] ?: return@withContext false to "Corrupt backup: missing $path"
            if (sha256Hex(data) != expectedHash) {
                return@withContext false to "Checksum mismatch for $path"
            }
        }
        val canonicalRoot = appRootDir.canonicalPath
        for (i in 0 until filesArr.length()) {
            val path = filesArr.getJSONObject(i).getString("path")
            val out = File(appRootDir, path)
            if (!out.canonicalPath.startsWith(canonicalRoot + File.separator)) {
                return@withContext false to "Unsafe backup path: $path"
            }
            out.parentFile?.mkdirs()
            writeFileAtomically(out, entries[path]!!)
        }
        true to "Restored ${filesArr.length()} verified files from ${backupFile.name}."
    }

    suspend fun listBackups(): List<File> = withContext(Dispatchers.IO) {
        val dir = File(appRootDir, "Backups")
        if (!dir.exists()) emptyList()
        else dir.listFiles()?.filter { it.isFile && it.extension == "zip" }?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    suspend fun listBuildArtifacts(): List<File> = withContext(Dispatchers.IO) {
        val dir = File(appRootDir, "Builds")
        if (!dir.exists()) emptyList()
        else dir.walkTopDown().filter { it.isFile }.sortedByDescending { it.lastModified() }.toList()
    }

    suspend fun clearCacheOnly(): Long = withContext(Dispatchers.IO) {
        val cacheDir = File(appRootDir, "Cache")
        val cleared = dirSize(cacheDir)
        if (cacheDir.exists()) {
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        }
        cleared
    }

    suspend fun computeStorageStats(safUriString: String?): StorageStats = withContext(Dispatchers.IO) {
        ensureInitialized()
        val root = appRootDir
        val available = runCatching {
            val stat = StatFs(root.absolutePath)
            stat.availableBlocksLong * stat.blockSizeLong
        }.getOrDefault(0L)

        StorageStats(
            locationLabel = if (safUriString != null) "SAF Linked + ${root.absolutePath}" else root.absolutePath,
            isSafActive = safUriString != null,
            safUriString = safUriString,
            totalUsedBytes = dirSize(root),
            projectsBytes = dirSize(File(root, "Projects")),
            buildsBytes = dirSize(File(root, "Builds")),
            librariesBytes = dirSize(File(root, "Libraries")),
            cacheBytes = dirSize(File(root, "Cache")),
            logsBytes = dirSize(File(root, "Logs")),
            backupsBytes = dirSize(File(root, "Backups")),
            availableSpaceBytes = available,
            folderStructureVerified = verifyFolderStructure()
        )
    }

    private fun resolveSafeProjectPath(project: DrxProject, relativePath: String): File? {
        val projectDir = File(appRootDir, project.relativeFolder)
        val cleanRel = relativePath.trimStart('/')
        val candidate = File(projectDir, cleanRel)
        val projCanonical = projectDir.canonicalPath
        val candCanonical = candidate.canonicalPath
        return if (candCanonical == projCanonical || candCanonical.startsWith(projCanonical + File.separator)) {
            candidate
        } else null
    }

    private fun writeFileAtomically(target: File, data: ByteArray) {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, ".${target.name}.tmp")
        FileOutputStream(temp).use { it.write(data) }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    private fun nonOverwritingFile(dir: File, desiredName: String): File {
        var candidate = File(dir, desiredName)
        if (!candidate.exists()) return candidate
        val base = desiredName.substringBeforeLast('.')
        val ext = desiredName.substringAfterLast('.', "")
        var idx = 2
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx"
            candidate = File(dir, nextName)
            idx++
        }
        return candidate
    }

    private fun zipDirectory(root: File, current: File, zos: ZipOutputStream) {
        current.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                zipDirectory(root, file, zos)
            } else {
                val rel = file.relativeTo(root).path.replace('\\', '/')
                zos.putNextEntry(ZipEntry(rel))
                FileInputStream(file).use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun sanitizeFolderName(raw: String, keepDots: Boolean = false): String {
        val pattern = if (keepDots) Regex("[^A-Za-z0-9._-]") else Regex("[^A-Za-z0-9_-]")
        return raw.trim().replace(pattern, "_").ifBlank { "DRXProject" }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun shortSha(seed: String): String = sha256Hex(seed.toByteArray()).take(7)

    private fun serializeProjectJson(p: DrxProject): JSONObject {
        val obj = JSONObject()
        obj.put("id", p.id)
        obj.put("name", p.name)
        obj.put("type", p.type.name)
        obj.put("version", p.version)
        obj.put("versionCode", p.versionCode)
        obj.put("packageName", p.packageName)
        obj.put("relativeFolder", p.relativeFolder)
        obj.put("description", p.description)
        obj.put("gitBranch", p.gitBranch)
        obj.put("lastModified", p.lastModified)
        obj.put("lastBuildStatus", p.lastBuildStatus.name)
        obj.put("dependencies", JSONArray(p.dependencies))
        obj.put("buildConfig", JSONObject().apply {
            put("compiler", p.buildConfig.compiler)
            put("architecture", p.buildConfig.architecture.name)
            put("buildType", p.buildConfig.buildType.name)
            put("outputFormat", p.buildConfig.outputFormat.name)
            put("minSdk", p.buildConfig.minSdk)
            put("targetSdk", p.buildConfig.targetSdk)
            put("ndkVersion", p.buildConfig.ndkVersion)
            put("cppStandard", p.buildConfig.cppStandard)
            put("optimizationLevel", p.buildConfig.optimizationLevel)
            put("linkerOptions", p.buildConfig.linkerOptions)
            put("includeDirs", JSONArray(p.buildConfig.includeDirs))
            put("sampPreset", p.buildConfig.sampPreset)
            put("signed", p.buildConfig.signed)
            put("keystoreAlias", p.buildConfig.keystoreAlias)
        })
        val histArr = JSONArray()
        p.buildHistory.forEach { b ->
            histArr.put(JSONObject().apply {
                put("id", b.id)
                put("projectId", b.projectId)
                put("projectName", b.projectName)
                put("version", b.version)
                put("buildDate", b.buildDate)
                put("compilerVersion", b.compilerVersion)
                put("architecture", b.architecture)
                put("outputFormat", b.outputFormat)
                put("outputFileName", b.outputFileName)
                put("outputPath", b.outputPath)
                put("status", b.status.name)
                put("durationMs", b.durationMs)
                put("exitCode", b.exitCode)
            })
        }
        obj.put("buildHistory", histArr)
        val commitsArr = JSONArray()
        p.gitCommits.forEach { c ->
            commitsArr.put(JSONObject().apply {
                put("hash", c.hash)
                put("message", c.message)
                put("author", c.author)
                put("timestamp", c.timestamp)
                put("changedFilesCount", c.changedFilesCount)
            })
        }
        obj.put("gitCommits", commitsArr)
        return obj
    }

    private fun parseProjectJson(file: File): DrxProject? = runCatching {
        val obj = JSONObject(file.readText(Charsets.UTF_8))
        val type = runCatching { ProjectType.valueOf(obj.getString("type")) }.getOrDefault(ProjectType.EMPTY)
        val cfgObj = obj.optJSONObject("buildConfig")
        val cfg = if (cfgObj != null) {
            val incArr = cfgObj.optJSONArray("includeDirs")
            val incList = if (incArr != null) (0 until incArr.length()).map { incArr.getString(it) } else emptyList()
            ProjectBuildConfig(
                compiler = cfgObj.optString("compiler", "Auto-Detect"),
                architecture = runCatching { TargetArchitecture.valueOf(cfgObj.optString("architecture")) }.getOrDefault(TargetArchitecture.ARM64_V8A),
                buildType = runCatching { BuildType.valueOf(cfgObj.optString("buildType")) }.getOrDefault(BuildType.DEBUG),
                outputFormat = runCatching { OutputFormat.valueOf(cfgObj.optString("outputFormat")) }.getOrDefault(type.defaultOutputFormat),
                minSdk = cfgObj.optInt("minSdk", 24),
                targetSdk = cfgObj.optInt("targetSdk", 36),
                ndkVersion = cfgObj.optString("ndkVersion", "27.1.12297006"),
                cppStandard = cfgObj.optString("cppStandard", "c++20"),
                optimizationLevel = cfgObj.optString("optimizationLevel", "-O2"),
                linkerOptions = cfgObj.optString("linkerOptions", "-llog -landroid"),
                includeDirs = incList,
                sampPreset = cfgObj.optBoolean("sampPreset", false),
                signed = cfgObj.optBoolean("signed", false),
                keystoreAlias = cfgObj.optString("keystoreAlias", "")
            )
        } else ProjectBuildConfig(outputFormat = type.defaultOutputFormat)

        val depsArr = obj.optJSONArray("dependencies")
        val deps = if (depsArr != null) (0 until depsArr.length()).map { depsArr.getString(it) } else emptyList()

        val histArr = obj.optJSONArray("buildHistory")
        val history = mutableListOf<BuildRecord>()
        if (histArr != null) {
            for (i in 0 until histArr.length()) {
                val b = histArr.getJSONObject(i)
                history.add(
                    BuildRecord(
                        id = b.optString("id"),
                        projectId = b.optString("projectId"),
                        projectName = b.optString("projectName"),
                        version = b.optString("version"),
                        buildDate = b.optLong("buildDate"),
                        compilerVersion = b.optString("compilerVersion"),
                        architecture = b.optString("architecture"),
                        outputFormat = b.optString("outputFormat"),
                        outputFileName = b.optString("outputFileName"),
                        outputPath = b.optString("outputPath"),
                        status = runCatching { BuildStatus.valueOf(b.optString("status")) }.getOrDefault(BuildStatus.FAILED),
                        durationMs = b.optLong("durationMs"),
                        exitCode = b.optInt("exitCode", -1)
                    )
                )
            }
        }

        val commitsArr = obj.optJSONArray("gitCommits")
        val commits = mutableListOf<GitCommitEntry>()
        if (commitsArr != null) {
            for (i in 0 until commitsArr.length()) {
                val c = commitsArr.getJSONObject(i)
                commits.add(
                    GitCommitEntry(
                        hash = c.optString("hash"),
                        message = c.optString("message"),
                        author = c.optString("author", "DerreX"),
                        timestamp = c.optLong("timestamp"),
                        changedFilesCount = c.optInt("changedFilesCount", 0)
                    )
                )
            }
        }

        DrxProject(
            id = obj.getString("id"),
            name = obj.getString("name"),
            type = type,
            version = obj.optString("version", "1.0.0"),
            versionCode = obj.optInt("versionCode", 1),
            packageName = obj.optString("packageName", "com.derrex.app"),
            relativeFolder = obj.getString("relativeFolder"),
            description = obj.optString("description", ""),
            dependencies = deps,
            buildConfig = cfg,
            buildHistory = history,
            gitBranch = obj.optString("gitBranch", "main"),
            gitCommits = commits,
            lastModified = obj.optLong("lastModified", System.currentTimeMillis()),
            lastBuildStatus = runCatching { BuildStatus.valueOf(obj.optString("lastBuildStatus")) }.getOrDefault(BuildStatus.IDLE)
        )
    }.getOrNull()
}
