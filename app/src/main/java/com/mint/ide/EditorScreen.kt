package com.mint.ide

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mint.ide.lang.KEYWORDS
import java.io.File

private val SYMBOL_KEYS = listOf("⇥", "{", "}", "(", ")", "\"", "=", "[", "]", "+", "-", "*", "/", "<", ">")
private val PAIRS = mapOf('{' to "}", '(' to ")", '[' to "]")

private val PATTERN = Regex("""(//[^\n]*)|("(?:\\.|[^"\\\n])*"?)|\b(\d+(?:\.\d+)?)\b|\b([A-Za-z_]\w*)(\s*\()?""")

private val highlight = VisualTransformation { text ->
    val styled = AnnotatedString.Builder(text.text)
    PATTERN.findAll(text.text).forEach { match ->
        val (comment, string, number, word, paren) = match.destructured
        val color = when {
            comment.isNotEmpty() -> Muted
            string.isNotEmpty() -> Color(0xFFF2C58C)
            number.isNotEmpty() -> Color(0xFFC3B1FF)
            word in KEYWORDS -> Color(0xFF8CC8FF)
            paren.isNotEmpty() -> Mint
            else -> return@forEach
        }
        val end = if (word.isNotEmpty()) match.range.first + word.length else match.range.last + 1
        styled.addStyle(SpanStyle(color = color), match.range.first, end)
    }
    TransformedText(styled.toAnnotatedString(), OffsetMapping.Identity)
}

/** Closes brackets and keeps the indentation when a single character is typed. */
private fun assist(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    val cursor = new.selection.start
    val typedOne = old.selection.collapsed && new.selection.collapsed &&
        new.text.length == old.text.length + 1 && cursor > 0 && cursor == old.selection.start + 1
    if (!typedOne) return new
    val typed = new.text[cursor - 1]
    val before = new.text.substring(0, cursor)
    val after = new.text.substring(cursor)

    PAIRS[typed]?.let { closer ->
        val roomForCloser = after.isEmpty() || after[0].isWhitespace() || after[0] in ")]}"
        return if (roomForCloser) new.copy(text = before + closer + after) else new
    }
    if (typed != '\n') return new

    val previous = before.dropLast(1).substringAfterLast('\n')
    val indent = previous.takeWhile { it == ' ' }
    val opens = previous.trimEnd().endsWith("{")
    val inner = if (opens) "$indent    " else indent
    val closing = if (opens && after.startsWith("}")) "\n$indent" else ""
    return TextFieldValue(before + inner + closing + after, TextRange(cursor + inner.length))
}

@Composable
fun EditorScreen(file: File, viewModel: IdeViewModel) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(file.readText()))
    }

    fun change(new: TextFieldValue) {
        val textChanged = new.text != value.text
        value = new
        if (textChanged) viewModel.save(new.text)
    }

    fun insert(key: String) {
        val text = if (key == "⇥") "    " else key
        val start = value.selection.min
        val updated = value.text.replaceRange(start, value.selection.max, text)
        val typed = TextFieldValue(updated, TextRange(start + text.length))
        change(if (text.length == 1) assist(value, typed) else typed)
    }

    BackHandler(onBack = viewModel::closeFile)

    Column {
        TopBar(file.name, viewModel::closeFile) {
            Button(onClick = { viewModel.run(value.text) }) { Text("▶  Run") }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                .background(Panel, RoundedCornerShape(20.dp)).padding(16.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = { change(assist(value, it)) },
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                ),
                cursorBrush = SolidColor(Mint),
                visualTransformation = highlight,
                // Stops the keyboard from capitalising or "correcting" code.
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                ),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SYMBOL_KEYS.forEach { key ->
                FilledTonalButton(
                    onClick = { insert(key) },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(48.dp),
                ) { Text(key, fontFamily = FontFamily.Monospace, fontSize = 17.sp) }
            }
        }
    }
}
