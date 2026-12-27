package com.mint.ide

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

val Mint = Color(0xFF9FE3C4)
val Ink = Color(0xFF0D2A1F)
val Muted = Color(0xFF9B9EA6)
val Panel = Color(0xFF1D1E22)

private val colors = darkColorScheme(
    primary = Mint,
    onPrimary = Ink,
    background = Color(0xFF141518),
    onBackground = Color(0xFFEDEEF0),
    surface = Color(0xFF141518),
    onSurface = Color(0xFFEDEEF0),
    onSurfaceVariant = Muted,
    secondaryContainer = Color(0xFF1F3B31),
    onSecondaryContainer = Mint,
)

@Composable
fun MintApp(viewModel: IdeViewModel) = MaterialTheme(colorScheme = colors) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            val session = viewModel.session
            val file = viewModel.openFile
            when {
                session != null -> ConsoleScreen(session, viewModel::closeConsole)
                file != null -> key(file) { EditorScreen(file, viewModel) }
                else -> FilesScreen(viewModel)
            }
        }
    }
}

@Composable
fun TopBar(title: String, back: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (back != null) TextButton(onClick = back) { Text("‹", fontSize = 28.sp) }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
        actions()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilesScreen(viewModel: IdeViewModel) {
    var creatingFolder by remember { mutableStateOf<Boolean?>(null) }
    var deleting by remember { mutableStateOf<File?>(null) }

    BackHandler(enabled = !viewModel.atRoot, onBack = viewModel::up)

    Column {
        TopBar(if (viewModel.atRoot) "Mint" else viewModel.path, viewModel::up.takeUnless { viewModel.atRoot })
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (viewModel.entries.isEmpty()) item { Text("Empty. Make a file below.", color = Muted) }
            items(viewModel.entries, key = { it.path }) { file ->
                Surface(color = Panel, shape = RoundedCornerShape(20.dp)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .combinedClickable(onClick = { viewModel.open(file) }, onLongClick = { deleting = file })
                            .padding(18.dp),
                    ) {
                        Text(if (file.isDirectory) "▸  " else "   ", color = Mint)
                        Text(file.name)
                    }
                }
            }
            item { Text("Hold an item to delete it.", color = Muted, fontSize = 12.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { creatingFolder = false }, Modifier.weight(1f).height(52.dp)) { Text("New file") }
            FilledTonalButton(onClick = { creatingFolder = true }, Modifier.weight(1f).height(52.dp)) { Text("New folder") }
        }
    }

    creatingFolder?.let { isFolder ->
        var name by remember { mutableStateOf("") }
        var problem by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { creatingFolder = null },
            title = { Text(if (isFolder) "New folder" else "New file") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, singleLine = true, placeholder = { Text("Name") })
                    problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    problem = viewModel.create(name, isFolder)
                    if (problem == null) creatingFolder = null
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { creatingFolder = null }) { Text("Cancel") } },
        )
    }

    deleting?.let { file ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${file.name}?") },
            text = { Text(if (file.isDirectory) "Everything inside it is deleted too." else "This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(file)
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ConsoleScreen(session: Session, close: () -> Unit) {
    var input by remember(session) { mutableStateOf("") }
    val listState = rememberLazyListState()

    BackHandler(onBack = close)
    LaunchedEffect(session.output) {
        if (session.output.isNotEmpty()) listState.scrollToItem(session.output.lastIndex)
    }

    fun submit() {
        session.answer(input)
        input = ""
    }

    Column {
        TopBar("Output", close) {
            if (session.running) TextButton(onClick = session::stop) { Text("Stop") }
        }
        SelectionContainer(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).background(Panel, RoundedCornerShape(20.dp))) {
            LazyColumn(state = listState, contentPadding = PaddingValues(16.dp)) {
                items(session.output) { Text(it, fontFamily = FontFamily.Monospace) }
            }
        }
        if (session.waiting) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    placeholder = { Text("Your answer") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = ::submit) { Text("Send") }
            }
        }
    }
}
