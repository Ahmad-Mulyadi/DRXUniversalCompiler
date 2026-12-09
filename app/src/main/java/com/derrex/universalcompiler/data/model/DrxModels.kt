package com.derrex.universalcompiler.data.model

import java.util.UUID

enum class LanguageProfile(
    val displayName: String,
    val extensions: List<String>,
    val isCompilableSource: Boolean = true,
    val isBinaryArtifact: Boolean = false
) {
    C("C", listOf("c", "h")),
    CPP("C++", listOf("cpp", "cc", "cxx", "hpp", "hxx")),
    PAWN("Pawn", listOf("pwn", "inc", "p", "pawn")),
    JAVA("Java", listOf("java")),
    KOTLIN("Kotlin", listOf("kt", "kts")),
    ARDUINO("Arduino", listOf("ino")),
    HTML("HTML", listOf("html", "htm")),
    CSS("CSS", listOf("css")),
    JAVASCRIPT("JavaScript", listOf("js", "mjs", "jsx")),
    TYPESCRIPT("TypeScript", listOf("ts", "tsx")),
    PYTHON("Python", listOf("py")),
    JSON("JSON", listOf("json")),
    XML("XML", listOf("xml")),
    GRADLE("Gradle", listOf("gradle")),
    SHELL("Shell", listOf("sh")),
    BINARY_LIB("Native Binary / Archive", listOf("so", "a", "o", "amx", "apk", "aab", "aar", "jar"), isCompilableSource = false, isBinaryArtifact = true),
    UNKNOWN("Plain Text", emptyList());

    companion object {
        fun fromFileName(fileName: String): LanguageProfile {
            val lower = fileName.lowercase()
            if (lower.endsWith(".gradle.kts")) return GRADLE
            val ext = lower.substringAfterLast('.', "")
            if (ext.isEmpty()) return UNKNOWN
            return entries.firstOrNull { ext in it.extensions } ?: UNKNOWN
        }
    }
}

enum class ProjectType(
    val displayName: String,
    val folderCategory: String,
    val primaryLanguage: String,
    val defaultOutputFormat: OutputFormat,
    val description: String
) {
    ANDROID_NATIVE_CPP("Android Native C++", "Android", "C++ / JNI", OutputFormat.APK, "Android app with CMake & NDK JNI native bridge"),
    ANDROID_KOTLIN("Android Kotlin", "Android", "Kotlin", OutputFormat.APK, "Jetpack Compose Android application project"),
    ANDROID_JAVA("Android Java", "Android", "Java", OutputFormat.APK, "Classic Android SDK Java project"),
    NATIVE_SO_LIBRARY("Native .so Library", "Native", "C / C++", OutputFormat.SO, "Shared native library built with Clang & NDK"),
    PAWN_SAMP("Pawn SA-MP", "Pawn", "Pawn", OutputFormat.AMX, "SA-MP gamemode & filterscript (.pwn -> .amx)"),
    CLEO_AML_PLUGIN("CLEO / AML Native Plugin", "Native", "C++ / ARM", OutputFormat.SO, "Android Mod Loader / CLEO native .so plugin"),
    ARDUINO_SKETCH("Arduino Sketch", "Arduino", "Arduino C++", OutputFormat.HEX, "Embedded microcontroller sketch (.ino)"),
    WEBSITE_PROJECT("Website Project", "Websites", "HTML/CSS/JS", OutputFormat.ZIP, "Responsive web app with Visual + Code sync"),
    EMPTY("Empty Project", "Projects", "Multi-lang", OutputFormat.ZIP, "Clean workspace with custom structure");
}

enum class OutputFormat(val extension: String, val label: String) {
    APK("apk", "Android APK"),
    AAB("aab", "Android App Bundle"),
    SO("so", "Shared Library (.so)"),
    AMX("amx", "Pawn Bytecode (.amx)"),
    HEX("hex", "Arduino Firmware (.hex)"),
    ZIP("zip", "Archive (.zip)")
}

enum class TargetArchitecture(val abi: String) {
    ARM64_V8A("arm64-v8a"),
    ARMEABI_V7A("armeabi-v7a"),
    X86_64("x86_64"),
    X86("x86"),
    UNIVERSAL("universal")
}

enum class BuildType(val label: String) {
    DEBUG("DEBUG"),
    RELEASE("RELEASE")
}

enum class BuildStatus(val label: String, val isTerminal: Boolean = false, val isInProgress: Boolean = false) {
    IDLE("IDLE", isTerminal = true),
    QUEUED("QUEUED", isInProgress = true),
    PREPARING("PREPARING", isInProgress = true),
    DOWNLOADING_SOURCE("DOWNLOADING SOURCE", isInProgress = true),
    INSTALLING_DEPENDENCIES("INSTALLING DEPS", isInProgress = true),
    CONFIGURING("CONFIGURING", isInProgress = true),
    COMPILING("COMPILING", isInProgress = true),
    LINKING("LINKING", isInProgress = true),
    PACKAGING("PACKAGING", isInProgress = true),
    SIGNING("SIGNING", isInProgress = true),
    VALIDATING("VALIDATING", isInProgress = true),
    UPLOADING_ARTIFACTS("UPLOADING ARTIFACTS", isInProgress = true),
    RUNNING("RUNNING", isInProgress = true),
    SUCCESS("SUCCESS", isTerminal = true),
    FAILED("FAILED", isTerminal = true),
    CANCELLED("CANCELLED", isTerminal = true),
    BACKEND_REQUIRED("BACKEND REQUIRED", isTerminal = true);

    companion object {
        fun fromRemote(raw: String): BuildStatus =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: RUNNING
    }
}

data class ServiceHealthItem(
    val id: String,
    val title: String,
    val category: String,
    val ok: Boolean,
    val statusLabel: String,
    val latencyMs: Long = 0L,
    val details: String = "",
    val version: String = ""
)

data class BackendDiagnosticsReport(
    val checkedAtMs: Long = 0L,
    val backendApi: ServiceHealthItem = ServiceHealthItem("backend_api", "Cloud Run Backend API", "Core API", false, "NOT TESTED", details = "Configure Cloud Run URL and tap Run Diagnostics."),
    val cloudBuild: ServiceHealthItem = ServiceHealthItem("cloud_build", "Google Cloud Build", "Build Runner", false, "NOT TESTED"),
    val cloudStorage: ServiceHealthItem = ServiceHealthItem("cloud_storage", "Google Cloud Storage", "Artifact Bucket", false, "NOT TESTED"),
    val firestore: ServiceHealthItem = ServiceHealthItem("firestore", "Firebase Firestore", "Cloud Sync DB", false, "NOT TESTED"),
    val toolchains: List<ServiceHealthItem> = emptyList()
)

data class ProjectBuildConfig(
    val compiler: String = "Auto-Detect",
    val architecture: TargetArchitecture = TargetArchitecture.ARM64_V8A,
    val buildType: BuildType = BuildType.DEBUG,
    val outputFormat: OutputFormat = OutputFormat.APK,
    val minSdk: Int = 24,
    val targetSdk: Int = 36,
    val ndkVersion: String = "27.1.12297006",
    val cppStandard: String = "c++20",
    val optimizationLevel: String = "-O2",
    val linkerOptions: String = "-llog -landroid",
    val includeDirs: List<String> = listOf("include", "src/main/cpp"),
    val sampPreset: Boolean = false,
    val signed: Boolean = false,
    val keystoreAlias: String = ""
)

data class BuildRecord(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val projectName: String,
    val version: String,
    val buildDate: Long,
    val compilerVersion: String,
    val architecture: String,
    val outputFormat: String,
    val outputFileName: String,
    val outputPath: String,
    val status: BuildStatus,
    val durationMs: Long,
    val exitCode: Int,
    val artifactUrl: String = "",
    val missingBinary: String = "",
    val errorSummary: String = ""
)

data class GitCommitEntry(
    val hash: String,
    val message: String,
    val author: String,
    val timestamp: Long,
    val changedFilesCount: Int
)

data class DrxProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: ProjectType,
    val version: String = "1.0.0",
    val versionCode: Int = 1,
    val packageName: String = "com.derrex.app",
    val relativeFolder: String,
    val description: String = "",
    val dependencies: List<String> = emptyList(),
    val buildConfig: ProjectBuildConfig = ProjectBuildConfig(outputFormat = type.defaultOutputFormat),
    val buildHistory: List<BuildRecord> = emptyList(),
    val gitBranch: String = "main",
    val gitCommits: List<GitCommitEntry> = emptyList(),
    val lastModified: Long = System.currentTimeMillis(),
    val lastBuildStatus: BuildStatus = BuildStatus.IDLE
)

data class ProjectFileNode(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val language: LanguageProfile = LanguageProfile.fromFileName(name),
    val lastModified: Long = 0L
)

enum class BuildPipelineStage(val stepNumber: Int, val title: String) {
    CHECKING_PROJECT(1, "Checking project"),
    DETECTING_SOURCES(2, "Detecting source files"),
    CHECKING_DEPENDENCIES(3, "Checking dependencies"),
    CHECKING_COMPILER(4, "Checking compiler"),
    CONFIGURING_ENV(5, "Configuring build environment"),
    COMPILING(6, "Compiling source code"),
    LINKING(7, "Linking libraries"),
    PACKAGING(8, "Packaging application"),
    SIGNING(9, "Signing output"),
    VALIDATING(10, "Validating output"),
    COMPLETED(11, "Build completed")
}

enum class ToolchainStatus(val label: String) {
    INSTALLED("INSTALLED (REMOTE WORKER)"),
    NOT_INSTALLED("NOT INSTALLED"),
    BACKEND_OFFLINE("BACKEND DISCONNECTED"),
    CHECKING("CHECKING...")
}

data class ToolchainInfo(
    val id: String,
    val name: String,
    val category: String,
    val version: String,
    val status: ToolchainStatus,
    val binaryName: String,
    val installHint: String
)

enum class LogSeverity {
    INFO, WARN, ERROR, SUCCESS, COMMAND
}

data class ConsoleLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: String,
    val tag: String,
    val severity: LogSeverity,
    val message: String,
    val fileRef: String? = null,
    val lineNumber: Int? = null
)

data class DiagnosticIssue(
    val filePath: String,
    val line: Int,
    val severity: LogSeverity,
    val message: String,
    val source: String = "Local Analyzer"
)

enum class DrxThemeMode(val label: String, val isLight: Boolean = false) {
    DRX_DARK("DRX Dark"),
    DRX_MIDNIGHT_PURPLE("DRX Midnight Purple"),
    DRX_GRAPHITE("DRX Graphite"),
    DRX_LIGHT("DRX Light", isLight = true),
    CUSTOM("Custom Theme")
}

data class ExtensionPlugin(
    val id: String,
    val name: String,
    val author: String,
    val version: String,
    val category: String,
    val description: String,
    val installed: Boolean,
    val enabled: Boolean
)

enum class ArduinoBoardProfile(
    val id: String,
    val displayName: String,
    val fqbn: String,
    val mcu: String,
    val flashKb: Int,
    val sramKb: Int,
    val digitalPins: Int,
    val analogPins: Int
) {
    UNO("uno", "Arduino Uno", "arduino:avr:uno", "ATmega328P", 32, 2, 14, 6),
    MEGA("mega", "Arduino Mega 2560", "arduino:avr:mega", "ATmega2560", 256, 8, 54, 16),
    NANO("nano", "Arduino Nano", "arduino:avr:nano", "ATmega328P", 32, 2, 14, 8),
    LEONARDO("leonardo", "Arduino Leonardo", "arduino:avr:leonardo", "ATmega32U4", 32, 2, 20, 12),
    ESP32("esp32", "ESP32 DevKit V1", "esp32:esp32:esp32", "Xtensa LX6", 4096, 520, 34, 18),
    ESP8266("esp8266", "ESP8266 NodeMCU", "esp8266:esp8266:nodemcuv2", "Tensilica L106", 4096, 80, 17, 1),
    RP2040("rp2040", "Raspberry Pi Pico", "rp2040:rp2040:rpipico", "ARM Cortex-M0+", 2048, 264, 26, 3)
}

enum class WebBlockType(val label: String) {
    NAVBAR("Navbar"),
    HEADING("Heading"),
    PARAGRAPH("Paragraph"),
    BUTTON("Button"),
    CARD("Card"),
    SECTION("Section"),
    CONTAINER("Container"),
    GRID("Grid"),
    FLEXBOX("Flexbox"),
    IMAGE("Image"),
    VIDEO("Video"),
    FORM("Form"),
    INPUT("Input"),
    DIVIDER("Divider"),
    ICON("Icon"),
    FOOTER("Footer")
}

data class WebBlockElement(
    val id: String = UUID.randomUUID().toString(),
    val type: WebBlockType,
    val text: String,
    val subText: String = "",
    val textColorHex: String = "#F4F4F8",
    val backgroundColorHex: String = "#171526",
    val paddingPx: Int = 16,
    val borderRadiusPx: Int = 12,
    val fontSizePx: Int = 16,
    val alignment: String = "left"
)

data class StorageStats(
    val locationLabel: String,
    val isSafActive: Boolean,
    val safUriString: String?,
    val totalUsedBytes: Long,
    val projectsBytes: Long,
    val buildsBytes: Long,
    val librariesBytes: Long,
    val cacheBytes: Long,
    val logsBytes: Long,
    val backupsBytes: Long,
    val availableSpaceBytes: Long,
    val folderStructureVerified: Boolean
)

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val modelUsed: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isError: Boolean = false
)
