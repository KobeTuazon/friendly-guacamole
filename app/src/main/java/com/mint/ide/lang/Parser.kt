package com.mint.ide.lang

private val PRECEDENCE = listOf(
    setOf("or"),
    setOf("and"),
    setOf("==", "!="),
    setOf("<", ">", "<=", ">="),
    setOf("+", "-"),
    setOf("*", "/", "%"),
)

class Parser(private val tokens: List<Token>) {
    private var position = 0
    private val peek get() = tokens[position]

    fun program(): List<Stmt> {
        val statements = mutableListOf<Stmt>()
        skipLines()
        while (peek.kind != Kind.END) {
            statements += statement()
            endStatement()
        }
        return statements
    }

    private fun advance() = tokens[position++]

    private fun at(text: String) =
        (peek.kind == Kind.SYMBOL || peek.kind == Kind.KEYWORD) && peek.text == text

    private fun match(text: String) = at(text).also { if (it) position++ }

    private fun expect(text: String) {
        if (!match(text)) fail("I expected '$text' here")
    }

    private fun name(): String {
        if (peek.kind != Kind.NAME) fail("I expected a name here")
        return advance().text
    }

    private fun fail(message: String): Nothing = throw MintError(peek.line, message)

    private fun skipLines() {
        while (peek.kind == Kind.NEWLINE) position++
    }

    private fun endStatement() {
        if (peek.kind != Kind.NEWLINE && peek.kind != Kind.END && !at("}")) {
            fail("Put this on a new line")
        }
        skipLines()
    }

    private fun block(): List<Stmt> {
        expect("{")
        skipLines()
        val statements = mutableListOf<Stmt>()
        while (!at("}")) {
            if (peek.kind == Kind.END) fail("A '}' is missing")
            statements += statement()
            endStatement()
        }
        expect("}")
        return statements
    }

    private fun statement(): Stmt {
        val line = peek.line
        return when {
            match("var") -> {
                val name = name()
                expect("=")
                Declare(line, name, expression())
            }
            match("fn") -> {
                val name = name()
                expect("(")
                val params = commaList(")") { name() }
                Function(line, name, params, block())
            }
            match("if") -> ifStatement(line)
            match("while") -> While(line, expression(), block())
            match("for") -> {
                val name = name()
                expect("in")
                For(line, name, expression(), block())
            }
            match("return") -> {
                val empty = peek.kind == Kind.NEWLINE || at("}")
                Return(line, if (empty) null else expression())
            }
            match("break") -> Break(line)
            match("continue") -> Continue(line)
            peek.kind == Kind.NAME && tokens[position + 1].text in setOf("=", "+=", "-=") -> {
                val name = name()
                Assign(line, name, advance().text, expression())
            }
            else -> Evaluate(line, expression())
        }
    }

    private fun ifStatement(line: Int): Stmt {
        val condition = expression()
        val then = block()
        // "else" may sit on the same line as "}" or on the next one.
        val beforeElse = position
        skipLines()
        if (!match("else")) {
            position = beforeElse
            return If(line, condition, then, emptyList())
        }
        val elseLine = peek.line
        val otherwise = if (match("if")) listOf(ifStatement(elseLine)) else block()
        return If(line, condition, then, otherwise)
    }

    private fun <T> commaList(close: String, item: () -> T): List<T> {
        val items = mutableListOf<T>()
        while (!match(close)) {
            items += item()
            if (!at(close)) expect(",")
        }
        return items
    }

    fun expression(level: Int = 0): Expr {
        if (level == PRECEDENCE.size) return unary()
        var left = expression(level + 1)
        while ((peek.kind == Kind.SYMBOL || peek.kind == Kind.KEYWORD) && peek.text in PRECEDENCE[level]) {
            val op = advance()
            left = Binary(op.line, op.text, left, expression(level + 1))
        }
        return left
    }

    private fun unary(): Expr {
        val line = peek.line
        if (match("-")) return Unary(line, "-", unary())
        if (match("not")) return Unary(line, "not", unary())
        var value = primary()
        while (match("[")) {
            value = Index(line, value, expression())
            expect("]")
        }
        return value
    }

    private fun primary(): Expr {
        val token = peek
        val line = token.line
        return when {
            token.kind == Kind.NUMBER -> Literal(line, advance().text.toDouble())
            token.kind == Kind.TEXT -> template(advance())
            token.kind == Kind.NAME -> {
                advance()
                if (match("(")) Call(line, token.text, commaList(")") { expression() })
                else Variable(line, token.text)
            }
            match("true") -> Literal(line, true)
            match("false") -> Literal(line, false)
            match("[") -> ListExpr(line, commaList("]") { expression() })
            match("(") -> expression().also { expect(")") }
            else -> fail(if (token.kind == Kind.NEWLINE) "This line is not finished" else "I didn't expect '${token.text}'")
        }
    }

    /** Splits "Hi {name}" into plain text and expressions. */
    private fun template(token: Token): Expr {
        val raw = token.text
        val parts = mutableListOf<Expr>()
        val plain = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                plain.append(if (raw[i + 1] == 'n') '\n' else raw[i + 1])
                i += 2
            } else if (c == '{') {
                val end = raw.indexOf('}', i)
                if (end < 0) throw MintError(token.line, "A '}' is missing inside this text")
                if (plain.isNotEmpty()) parts += Literal(token.line, plain.toString())
                plain.clear()
                val inner = tokenize(raw.substring(i + 1, end)).map { it.copy(line = token.line) }
                val parser = Parser(inner)
                parts += parser.expression()
                parser.endStatement()
                if (parser.peek.kind != Kind.END) throw MintError(token.line, "Only one value fits inside { }")
                i = end + 1
            } else {
                plain.append(c)
                i++
            }
        }
        if (parts.isEmpty()) return Literal(token.line, plain.toString())
        if (plain.isNotEmpty()) parts += Literal(token.line, plain.toString())
        return Template(token.line, parts)
    }
}
