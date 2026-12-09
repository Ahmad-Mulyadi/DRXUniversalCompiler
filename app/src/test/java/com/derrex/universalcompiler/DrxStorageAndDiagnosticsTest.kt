package com.derrex.universalcompiler

import com.derrex.universalcompiler.data.model.BuildType
import com.derrex.universalcompiler.data.model.LanguageProfile
import com.derrex.universalcompiler.data.model.LogSeverity
import com.derrex.universalcompiler.data.model.OutputFormat
import com.derrex.universalcompiler.data.model.ProjectType
import com.derrex.universalcompiler.data.model.TargetArchitecture
import com.derrex.universalcompiler.data.network.BuildBackendClient
import com.derrex.universalcompiler.data.storage.ProjectTemplates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrxStorageAndDiagnosticsTest {

    @Test
    fun `verify language detection and binary library guard`() {
        val analyzer = BuildBackendClient()

        val soLang = LanguageProfile.fromFileName("libdrx.so")
        assertTrue(soLang.isBinaryArtifact)
        assertFalse(soLang.isCompilableSource)
        assertTrue(analyzer.runStaticDiagnostics("libdrx.so", "").any { it.severity == LogSeverity.WARN })

        val aLang = LanguageProfile.fromFileName("libcrypto.a")
        assertTrue(aLang.isBinaryArtifact)
        assertFalse(aLang.isCompilableSource)

        assertEquals(LanguageProfile.PAWN, LanguageProfile.fromFileName("gamemode.pwn"))
        assertEquals(LanguageProfile.PAWN, LanguageProfile.fromFileName("a_samp.inc"))
        assertEquals(LanguageProfile.ARDUINO, LanguageProfile.fromFileName("sketch.ino"))
        assertEquals(LanguageProfile.GRADLE, LanguageProfile.fromFileName("build.gradle.kts"))
        assertEquals(LanguageProfile.CPP, LanguageProfile.fromFileName("native-lib.cpp"))
        assertEquals(LanguageProfile.KOTLIN, LanguageProfile.fromFileName("MainActivity.kt"))
    }

    @Test
    fun `verify static diagnostics detect unclosed braces and invalid json`() {
        val analyzer = BuildBackendClient()
        val cppIssues = analyzer.runStaticDiagnostics("main.cpp", "void test() {\n  int x = 1;\n")
        assertTrue(cppIssues.any { it.severity == LogSeverity.ERROR && it.message.contains("Unclosed") })

        val jsonIssues = analyzer.runStaticDiagnostics("config.json", "{ bad json ")
        assertTrue(jsonIssues.any { it.severity == LogSeverity.ERROR && it.message.contains("Invalid JSON") })
    }

    @Test
    fun `verify project templates generate expected files`() {
        val cppFiles = ProjectTemplates.starterFilesFor(ProjectType.ANDROID_NATIVE_CPP, "DemoCpp", "com.derrex.democpp")
        assertTrue(cppFiles.keys.any { it.endsWith("CMakeLists.txt") })
        assertTrue(cppFiles.keys.any { it.endsWith("native-lib.cpp") })

        val pawnFiles = ProjectTemplates.starterFilesFor(ProjectType.PAWN_SAMP, "SanAndreas", "com.derrex.samp")
        assertTrue(pawnFiles.keys.any { it.endsWith(".pwn") })
        assertTrue(pawnFiles.keys.any { it.endsWith(".inc") })

        val webFiles = ProjectTemplates.starterFilesFor(ProjectType.WEBSITE_PROJECT, "WebApp", "com.derrex.web")
        assertTrue("index.html" in webFiles)
        assertTrue("styles.css" in webFiles)
        assertTrue("app.js" in webFiles)
    }

    @Test
    fun `verify output format and architecture enums`() {
        assertEquals("apk", OutputFormat.APK.extension)
        assertEquals("aab", OutputFormat.AAB.extension)
        assertEquals("so", OutputFormat.SO.extension)
        assertEquals("amx", OutputFormat.AMX.extension)
        assertEquals("arm64-v8a", TargetArchitecture.ARM64_V8A.abi)
        assertEquals("RELEASE", BuildType.RELEASE.label)
    }

    @Test
    fun `verify cloud build 14-state status mapping and flags`() {
        val inProgressNames = listOf(
            "QUEUED", "PREPARING", "DOWNLOADING_SOURCE", "INSTALLING_DEPENDENCIES",
            "CONFIGURING", "COMPILING", "LINKING", "PACKAGING",
            "SIGNING", "VALIDATING", "UPLOADING_ARTIFACTS"
        )
        inProgressNames.forEach { name ->
            val st = com.derrex.universalcompiler.data.model.BuildStatus.fromRemote(name)
            assertEquals(name, st.name)
            assertTrue("$name should be in progress", st.isInProgress)
            assertFalse("$name should not be terminal", st.isTerminal)
        }

        val terminalNames = listOf("SUCCESS", "FAILED", "CANCELLED")
        terminalNames.forEach { name ->
            val st = com.derrex.universalcompiler.data.model.BuildStatus.fromRemote(name)
            assertEquals(name, st.name)
            assertTrue("$name should be terminal", st.isTerminal)
            assertFalse("$name should not be in progress", st.isInProgress)
        }
    }

    @Test
    fun `verify worker kit server exposes all required endpoints`() {
        val serverJs = ProjectTemplates.buildWorkerServerJs
        assertTrue(serverJs.contains("/api/toolchains"))
        assertTrue(serverJs.contains("/api/projects/import"))
        assertTrue(serverJs.contains("/api/build/start"))
        assertTrue(serverJs.contains("/api/build/status/:id"))
        assertTrue(serverJs.contains("/api/build/logs/:id"))
        assertTrue(serverJs.contains("/api/build/download/:id"))
        assertTrue(serverJs.contains("/api/build/cancel"))
        assertTrue(serverJs.contains("/api/build/history"))
    }

    @Test
    fun `verify markdown parser strips raw markers and parses code blocks and inline formatting`() {
        val md = """
            ## Build Error Analysis
            
            Found **exit code 127** while invoking `pawncc` in _Cloud Build_.
            
            - Check `build-worker/Dockerfile`
            - Verify `PATH` includes `/opt/pawn`
            
            1. Rebuild worker image
            2. Redeploy to Cloud Run
            
            ```bash
            gcloud builds submit --tag gcr.io/demo/drx-worker
            ```
        """.trimIndent()

        val blocks = com.derrex.universalcompiler.ui.components.DrxMarkdownParser.parseBlocks(md)
        val heading = blocks.filterIsInstance<com.derrex.universalcompiler.ui.components.MarkdownBlock.Heading>().first()
        assertEquals(2, heading.level)
        assertEquals("Build Error Analysis", heading.text)
        assertFalse(heading.text.contains("##"))

        val bullets = blocks.filterIsInstance<com.derrex.universalcompiler.ui.components.MarkdownBlock.BulletItem>()
        assertEquals(2, bullets.size)

        val ordered = blocks.filterIsInstance<com.derrex.universalcompiler.ui.components.MarkdownBlock.OrderedItem>()
        assertEquals(2, ordered.size)

        val codeBlock = blocks.filterIsInstance<com.derrex.universalcompiler.ui.components.MarkdownBlock.CodeBlock>().first()
        assertEquals("bash", codeBlock.language)
        assertTrue(codeBlock.code.contains("gcloud builds submit"))

        val inline = com.derrex.universalcompiler.ui.components.DrxMarkdownParser.parseInline(
            text = "Use **bold**, *italic*, `cmake`, and keep snake_case_name intact",
            codeColor = androidx.compose.ui.graphics.Color.Cyan,
            codeBackground = androidx.compose.ui.graphics.Color.Black,
            linkColor = androidx.compose.ui.graphics.Color.Magenta
        )
        assertFalse(inline.text.contains("**"))
        assertTrue(inline.text.contains("bold"))
        assertTrue(inline.text.contains("italic"))
        assertTrue(inline.text.contains("snake_case_name"))
    }
}
