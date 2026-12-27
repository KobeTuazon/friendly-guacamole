package com.mint.ide.lang

import kotlin.random.Random

/** How a program talks to the outside world. */
interface Console {
    fun print(text: String)
    fun ask(prompt: String): String
    fun stopped(): Boolean = false
}

class Stopped : Exception()

private class ReturnSignal(val value: Any) : RuntimeException(null, null, false, false)
private class BreakSignal(val line: Int) : RuntimeException(null, null, false, false)
private class ContinueSignal(val line: Int) : RuntimeException(null, null, false, false)

private object Nothing_

private class Slot(var value: Any, val changeable: Boolean)

private class Scope(val parent: Scope?) {
    private val slots = HashMap<String, Slot>()
    fun find(name: String): Slot? = slots[name] ?: parent?.find(name)
    fun declare(name: String, value: Any, changeable: Boolean) {
        slots[name] = Slot(value, changeable)
    }
    fun hasHere(name: String) = name in slots
}

private const val MAX_DEPTH = 500
private const val MAX_ITEMS = 100_000
private const val MAX_TEXT = 100_000

class Interpreter(private val console: Console) {
    private val functions = HashMap<String, Function>()
    private val globals = Scope(null)
    private var depth = 0

    fun run(source: String) {
        try {
            val program = Parser(tokenize(source)).program()
            program.filterIsInstance<Function>().forEach {
                if (functions.put(it.name, it) != null) throw MintError(it.line, "There are two functions named ${it.name}")
            }
            program.forEach { execute(it, globals) }
        } catch (signal: ReturnSignal) {
            // "return" at the top level just ends the program.
        } catch (signal: BreakSignal) {
            throw MintError(signal.line, "'break' only works inside a loop")
        } catch (signal: ContinueSignal) {
            throw MintError(signal.line, "'continue' only works inside a loop")
        } catch (error: StackOverflowError) {
            throw MintError(0, "This went too deep. Check for a function that never stops calling itself")
        }
    }

    private fun checkStop() {
        if (console.stopped()) throw Stopped()
    }

    private fun block(statements: List<Stmt>, parent: Scope) {
        val scope = Scope(parent)
        statements.forEach { execute(it, scope) }
    }

    /** Runs one pass of a loop. Returns false on "break". */
    private fun pass(body: List<Stmt>, scope: Scope): Boolean {
        checkStop()
        try {
            block(body, scope)
        } catch (signal: BreakSignal) {
            return false
        } catch (signal: ContinueSignal) {
            // Move on to the next pass.
        }
        return true
    }

    private fun execute(statement: Stmt, scope: Scope) {
        checkStop()
        when (statement) {
            is Function -> if (functions[statement.name] !== statement) {
                throw MintError(statement.line, "Functions must be outside other blocks")
            }
            is Declare -> {
                if (scope.hasHere(statement.name)) throw MintError(statement.line, "${statement.name} already exists")
                scope.declare(statement.name, value(statement.value, scope), true)
            }
            is Assign -> assign(statement, scope)
            is Evaluate -> evaluate(statement.value, scope)
            is If -> block(if (condition(statement.condition, scope)) statement.then else statement.otherwise, scope)
            is While -> while (condition(statement.condition, scope)) {
                if (!pass(statement.body, scope)) break
            }
            is For -> {
                val list = value(statement.list, scope) as? List<*>
                    ?: throw MintError(statement.line, "'for' needs a list")
                for (item in list.toList()) {
                    val inner = Scope(scope)
                    inner.declare(statement.name, item!!, false)
                    if (!pass(statement.body, inner)) break
                }
            }
            is Return -> throw ReturnSignal(statement.value?.let { value(it, scope) } ?: Nothing_)
            is Break -> throw BreakSignal(statement.line)
            is Continue -> throw ContinueSignal(statement.line)
        }
    }

    private fun assign(statement: Assign, scope: Scope) {
        val slot = scope.find(statement.name)
        var new = value(statement.value, scope)
        if (slot == null) {
            if (statement.op != "=") throw MintError(statement.line, "${statement.name} doesn't exist yet")
            scope.declare(statement.name, new, false)
            return
        }
        if (!slot.changeable) {
            throw MintError(statement.line, "${statement.name} is fixed. Write 'var ${statement.name}' the first time to change it later")
        }
        if (statement.op != "=") new = arithmetic(statement.op.take(1), slot.value, new, statement.line)
        if (kind(new) != kind(slot.value)) {
            throw MintError(statement.line, "${statement.name} holds ${kind(slot.value)}, so it can't take ${kind(new)}")
        }
        slot.value = new
    }

    private fun condition(expr: Expr, scope: Scope) =
        value(expr, scope) as? Boolean ?: throw MintError(expr.line, "This needs to be true or false")

    /** Like evaluate, but the result must be something. */
    private fun value(expr: Expr, scope: Scope): Any {
        val result = evaluate(expr, scope)
        if (result === Nothing_) throw MintError(expr.line, "This function gives nothing back")
        return result
    }

    private fun evaluate(expr: Expr, scope: Scope): Any = when (expr) {
        is Literal -> expr.value
        is Variable -> scope.find(expr.name)?.value
            ?: throw MintError(expr.line, "I don't know what '${expr.name}' is")
        is Template -> limit(expr.parts.joinToString("") { show(value(it, scope)) }, expr.line)
        is ListExpr -> expr.items.map { value(it, scope) }.toMutableList()
        is Unary -> if (expr.op == "not") !condition(expr.value, scope)
            else -number(value(expr.value, scope), expr.line)
        is Binary -> binary(expr, scope)
        is Call -> call(expr, scope)
        is Index -> {
            val target = value(expr.list, scope) as? List<*>
                ?: throw MintError(expr.line, "Only lists can use [ ]")
            val index = number(value(expr.index, scope), expr.line)
            if (index % 1 != 0.0 || index < 0 || index >= target.size) {
                throw MintError(expr.line, "There is no item ${show(index)}. The list has ${target.size}, counting from 0")
            }
            target[index.toInt()]!!
        }
    }

    private fun binary(expr: Binary, scope: Scope): Any {
        if (expr.op == "and") return condition(expr.left, scope) && condition(expr.right, scope)
        if (expr.op == "or") return condition(expr.left, scope) || condition(expr.right, scope)
        val left = value(expr.left, scope)
        val right = value(expr.right, scope)
        return when (expr.op) {
            "==" -> left == right
            "!=" -> left != right
            "<" -> number(left, expr.line) < number(right, expr.line)
            ">" -> number(left, expr.line) > number(right, expr.line)
            "<=" -> number(left, expr.line) <= number(right, expr.line)
            ">=" -> number(left, expr.line) >= number(right, expr.line)
            else -> arithmetic(expr.op, left, right, expr.line)
        }
    }

    private fun arithmetic(op: String, left: Any, right: Any, line: Int): Any {
        if (op == "+" && left is String && right is String) return limit(left + right, line)
        val a = number(left, line)
        val b = number(right, line)
        if ((op == "/" || op == "%") && b == 0.0) throw MintError(line, "You can't divide by zero")
        return when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> a / b
            else -> a % b
        }
    }

    private fun call(expr: Call, scope: Scope): Any {
        checkStop()
        val args = expr.args.map { value(it, scope) }
        val function = functions[expr.name] ?: return builtIn(expr.name, args, expr.line)
        if (args.size != function.params.size) {
            throw MintError(expr.line, "${expr.name} needs ${function.params.size} inputs, not ${args.size}")
        }
        if (depth >= MAX_DEPTH) throw MintError(expr.line, "${expr.name} keeps calling itself and never stops")
        val inner = Scope(globals)
        function.params.zip(args).forEach { (name, value) -> inner.declare(name, value, true) }
        depth++
        try {
            function.body.forEach { execute(it, inner) }
        } catch (signal: ReturnSignal) {
            return signal.value
        } catch (signal: BreakSignal) {
            throw MintError(signal.line, "'break' only works inside a loop")
        } catch (signal: ContinueSignal) {
            throw MintError(signal.line, "'continue' only works inside a loop")
        } finally {
            depth--
        }
        return Nothing_
    }

    private fun builtIn(name: String, args: List<Any>, line: Int): Any {
        fun need(count: Int) {
            if (args.size != count) throw MintError(line, "$name needs $count inputs, not ${args.size}")
        }
        fun list(): MutableList<Any> {
            @Suppress("UNCHECKED_CAST")
            return args[0] as? MutableList<Any> ?: throw MintError(line, "$name needs a list first")
        }
        return when (name) {
            "print" -> {
                console.print(args.joinToString(" ") { show(it) })
                Nothing_
            }
            "ask" -> { need(1); console.ask(show(args[0])) }
            "text" -> { need(1); show(args[0]) }
            "number" -> {
                need(1)
                show(args[0]).trim().toDoubleOrNull() ?: throw MintError(line, "\"${show(args[0])}\" is not a number")
            }
            "len" -> {
                need(1)
                when (val item = args[0]) {
                    is String -> item.length.toDouble()
                    is List<*> -> item.size.toDouble()
                    else -> throw MintError(line, "len needs text or a list")
                }
            }
            "add" -> {
                need(2)
                val items = list()
                if (items.size >= MAX_ITEMS) throw MintError(line, "This list got too big")
                if (args[1] === items) throw MintError(line, "A list can't hold itself")
                items.add(args[1])
                Nothing_
            }
            "random" -> {
                need(2)
                val low = number(args[0], line).toLong()
                val high = number(args[1], line).toLong()
                if (low > high) throw MintError(line, "random needs the smaller number first")
                Random.nextLong(low, high + 1).toDouble()
            }
            else -> throw MintError(line, "There is no function named '$name'")
        }
    }

    private fun limit(text: String, line: Int): String {
        if (text.length > MAX_TEXT) throw MintError(line, "This text got too long")
        return text
    }

    private fun number(value: Any, line: Int) =
        value as? Double ?: throw MintError(line, "I need a number here, but got ${kind(value)}")

    private fun kind(value: Any) = when (value) {
        is Double -> "a number"
        is String -> "text"
        is Boolean -> "true/false"
        else -> "a list"
    }

    private fun show(value: Any): String = when (value) {
        is Double -> if (value % 1 == 0.0 && kotlin.math.abs(value) < 1e15) value.toLong().toString() else value.toString()
        is List<*> -> value.joinToString(", ", "[", "]") { show(it!!) }
        else -> value.toString()
    }
}
