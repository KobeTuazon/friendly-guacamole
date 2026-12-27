package com.mint.ide.lang

class MintError(val line: Int, message: String) : Exception(message)

enum class Kind { NUMBER, TEXT, NAME, KEYWORD, SYMBOL, NEWLINE, END }

data class Token(val kind: Kind, val text: String, val line: Int)

val KEYWORDS = setOf(
    "fn", "var", "if", "else", "while", "for", "in", "return",
    "break", "continue", "true", "false", "and", "or", "not",
)

private val SYMBOLS = listOf(
    "==", "!=", "<=", ">=", "+=", "-=",
    "+", "-", "*", "/", "%", "=", "<", ">", "(", ")", "{", "}", "[", "]", ",",
)

fun tokenize(source: String): List<Token> {
    val tokens = mutableListOf<Token>()
    var i = 0
    var line = 1
    // New lines do not end a statement inside ( ) or [ ].
    var depth = 0
    while (i < source.length) {
        val c = source[i]
        when {
            c == '\n' -> {
                if (depth == 0) tokens += Token(Kind.NEWLINE, "\n", line)
                line++
                i++
            }
            c.isWhitespace() -> i++
            source.startsWith("//", i) -> while (i < source.length && source[i] != '\n') i++
            c.isDigit() -> {
                val start = i
                while (i < source.length && source[i].isDigit()) i++
                if (i + 1 < source.length && source[i] == '.' && source[i + 1].isDigit()) {
                    i++
                    while (i < source.length && source[i].isDigit()) i++
                }
                tokens += Token(Kind.NUMBER, source.substring(start, i), line)
            }
            c.isLetter() || c == '_' -> {
                val start = i
                while (i < source.length && (source[i].isLetterOrDigit() || source[i] == '_')) i++
                val word = source.substring(start, i)
                tokens += Token(if (word in KEYWORDS) Kind.KEYWORD else Kind.NAME, word, line)
            }
            c == '"' -> {
                // The raw text keeps {..} and escapes; the parser reads them.
                val start = ++i
                while (i < source.length && source[i] != '"' && source[i] != '\n') {
                    if (source[i] == '\\') i++
                    i++
                }
                if (i >= source.length || source[i] != '"') throw MintError(line, "This text is missing its closing \"")
                tokens += Token(Kind.TEXT, source.substring(start, i), line)
                i++
            }
            else -> {
                val symbol = SYMBOLS.firstOrNull { source.startsWith(it, i) }
                    ?: throw MintError(line, "I don't understand the character '$c'")
                if (symbol == "(" || symbol == "[") depth++
                if ((symbol == ")" || symbol == "]") && depth > 0) depth--
                tokens += Token(Kind.SYMBOL, symbol, line)
                i += symbol.length
            }
        }
    }
    tokens += Token(Kind.NEWLINE, "\n", line)
    tokens += Token(Kind.END, "", line)
    return tokens
}
