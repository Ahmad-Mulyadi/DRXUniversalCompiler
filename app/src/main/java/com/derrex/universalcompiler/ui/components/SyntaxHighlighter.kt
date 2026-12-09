package com.derrex.universalcompiler.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.derrex.universalcompiler.data.model.LanguageProfile
import com.derrex.universalcompiler.ui.theme.DrxSemanticColors

object SyntaxHighlighter {

    private val cppKeywords = setOf(
        "include", "define", "ifdef", "ifndef", "endif", "pragma", "if", "else", "for", "while",
        "switch", "case", "break", "continue", "return", "void", "int", "float", "double", "char",
        "bool", "true", "false", "const", "static", "extern", "struct", "class", "public", "private",
        "namespace", "using", "auto", "nullptr", "sizeof", "typedef", "uint8_t", "uint32_t", "int32_t"
    )

    private val pawnKeywords = setOf(
        "public", "stock", "forward", "native", "new", "const", "static", "enum", "if", "else",
        "for", "while", "switch", "case", "return", "sizeof", "true", "false", "hook", "ALS"
    )

    private val ktJavaKeywords = setOf(
        "package", "import", "class", "interface", "object", "data", "sealed", "enum", "fun", "val",
        "var", "override", "private", "public", "protected", "internal", "companion", "init", "return",
        "if", "else", "when", "for", "while", "try", "catch", "null", "true", "false", "void", "static", "final", "extends", "implements"
    )

    private val jsPyKeywords = setOf(
        "const", "let", "var", "function", "return", "if", "else", "for", "while", "import", "export",
        "from", "async", "await", "class", "def", "self", "None", "True", "False", "try", "except",
        "document", "window", "console", "true", "false", "null", "undefined"
    )

    private val arduinoKeywords = cppKeywords + setOf(
        "setup", "loop", "pinMode", "digitalWrite", "digitalRead", "analogRead", "analogWrite",
        "Serial", "HIGH", "LOW", "INPUT", "OUTPUT", "INPUT_PULLUP", "delay", "millis", "map", "Servo"
    )

    fun highlight(code: String, profile: LanguageProfile, colors: DrxSemanticColors): AnnotatedString {
        if (code.length > 35_000) {
            return AnnotatedString(code)
        }
        val keywords = when (profile) {
            LanguageProfile.C, LanguageProfile.CPP -> cppKeywords
            LanguageProfile.PAWN -> pawnKeywords
            LanguageProfile.KOTLIN, LanguageProfile.JAVA, LanguageProfile.GRADLE -> ktJavaKeywords
            LanguageProfile.ARDUINO -> arduinoKeywords
            LanguageProfile.JAVASCRIPT, LanguageProfile.TYPESCRIPT, LanguageProfile.PYTHON -> jsPyKeywords
            else -> emptySet()
        }

        return buildAnnotatedString {
            append(code)
            val lines = code.lines()
            var offset = 0
            for (line in lines) {
                val trimmed = line.trimStart()
                if (trimmed.startsWith("//") || trimmed.startsWith("# ") && profile == LanguageProfile.PYTHON) {
                    addStyle(SpanStyle(color = colors.syntaxComment), offset, offset + line.length)
                } else if (trimmed.startsWith("#") && profile in setOf(LanguageProfile.C, LanguageProfile.CPP, LanguageProfile.PAWN, LanguageProfile.ARDUINO)) {
                    addStyle(SpanStyle(color = colors.syntaxPreproc, fontWeight = FontWeight.Medium), offset, offset + line.length)
                } else {
                    // Highlight strings
                    val strRegex = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'")
                    strRegex.findAll(line).forEach { m ->
                        addStyle(SpanStyle(color = colors.syntaxString), offset + m.range.first, offset + m.range.last + 1)
                    }

                    // Highlight HTML/XML tags
                    if (profile == LanguageProfile.HTML || profile == LanguageProfile.XML) {
                        val tagRegex = Regex("</?[A-Za-z0-9:_-]+|/?>")
                        tagRegex.findAll(line).forEach { m ->
                            addStyle(SpanStyle(color = colors.syntaxKeyword, fontWeight = FontWeight.SemiBold), offset + m.range.first, offset + m.range.last + 1)
                        }
                    }

                    // Highlight CSS selectors/properties
                    if (profile == LanguageProfile.CSS) {
                        val propRegex = Regex("[a-z-]+(?=\\s*:)")
                        propRegex.findAll(line).forEach { m ->
                            addStyle(SpanStyle(color = colors.syntaxType), offset + m.range.first, offset + m.range.last + 1)
                        }
                    }

                    // Highlight JSON keys
                    if (profile == LanguageProfile.JSON) {
                        val keyRegex = Regex("\"[^\"]+\"(?=\\s*:)")
                        keyRegex.findAll(line).forEach { m ->
                            addStyle(SpanStyle(color = colors.syntaxType, fontWeight = FontWeight.Medium), offset + m.range.first, offset + m.range.last + 1)
                        }
                    }

                    // Highlight numbers
                    val numRegex = Regex("\\b(0x[0-9A-Fa-f]+|\\d+(\\.\\d+)?)\\b")
                    numRegex.findAll(line).forEach { m ->
                        addStyle(SpanStyle(color = colors.syntaxNumber), offset + m.range.first, offset + m.range.last + 1)
                    }

                    // Highlight keywords
                    if (keywords.isNotEmpty()) {
                        val wordRegex = Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b")
                        wordRegex.findAll(line).forEach { m ->
                            if (m.value in keywords) {
                                addStyle(SpanStyle(color = colors.syntaxKeyword, fontWeight = FontWeight.SemiBold), offset + m.range.first, offset + m.range.last + 1)
                            } else if (m.value.firstOrNull()?.isUpperCase() == true && m.value.length > 1) {
                                addStyle(SpanStyle(color = colors.syntaxType), offset + m.range.first, offset + m.range.last + 1)
                            }
                        }
                    }
                }
                offset += line.length + 1
            }
        }
    }

    fun extractSymbols(code: String, profile: LanguageProfile): List<Pair<String, Int>> {
        val out = mutableListOf<Pair<String, Int>>()
        val regex = when (profile) {
            LanguageProfile.KOTLIN, LanguageProfile.JAVA -> Regex("(class|interface|object|fun|void|public|private)\\s+([A-Za-z_][A-Za-z0-9_]*)")
            LanguageProfile.PAWN -> Regex("(public|stock|forward|native)\\s+([A-Za-z_][A-Za-z0-9_]*)")
            LanguageProfile.C, LanguageProfile.CPP, LanguageProfile.ARDUINO -> Regex("(void|int|bool|const\\s+char\\*|int32_t|class|struct)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*[\\({]")
            LanguageProfile.JAVASCRIPT, LanguageProfile.TYPESCRIPT, LanguageProfile.PYTHON -> Regex("(function|def|class|const)\\s+([A-Za-z_][A-Za-z0-9_]*)")
            else -> null
        } ?: return out

        code.lines().forEachIndexed { idx, line ->
            regex.find(line)?.let { m ->
                out.add(m.groupValues.last() to (idx + 1))
            }
        }
        return out
    }
}
