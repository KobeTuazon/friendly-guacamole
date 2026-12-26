package com.myfeed.app

import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Mode { Edit, FollowUp }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedApp(viewModel: FeedViewModel) {
    var history by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    var tagsOpen by rememberSaveable { mutableStateOf(false) }

    // A post being edited or followed up has its own text, so the draft survives.
    var targetId by rememberSaveable { mutableStateOf<String?>(null) }
    var mode by rememberSaveable { mutableStateOf(Mode.Edit) }
    var targetText by rememberSaveable { mutableStateOf("") }
    var menuId by rememberSaveable { mutableStateOf<String?>(null) }

    var listVisible by remember { mutableStateOf(true) }
    var spin by remember { mutableFloatStateOf(0f) }
    val spinAngle by animateFloatAsState(spin, tween(700), label = "spin")
    val listAlpha by animateFloatAsState(if (listVisible) 1f else 0f, tween(220), label = "list")
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    /** Fades the list out, applies the change while hidden, then fades back in. */
    fun swapContent(change: () -> Unit) {
        if (!listVisible) return
        listVisible = false
        scope.launch {
            delay(230)
            change()
            listState.scrollToItem(0)
            listVisible = true
        }
    }

    fun closeSearch() {
        searching = false
        query = ""
        selectedTag = null
    }

    BackHandler(enabled = searching || history) {
        if (searching) closeSearch() else swapContent { history = false }
    }

    LaunchedEffect(viewModel.removed) {
        if (viewModel.removed != null) {
            delay(5000)
            viewModel.forgetRemoved()
        }
    }

    val allTags = viewModel.posts.flatMap { it.tags }.distinct().sorted()
    val base = if (history) viewModel.posts else viewModel.feed
    val visible = if (searching) {
        base.filter { it.matches(query) && (selectedTag == null || selectedTag in it.tags) }
    } else {
        base
    }
    val target = viewModel.posts.find { it.id == targetId }

    var barHeight by remember { mutableIntStateOf(0) }
    val barPadding = with(LocalDensity.current) { barHeight.toDp() }
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().height(80.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (history) "History" else "My Feed",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
            if (!history) {
                FilledTonalIconButton(
                    onClick = {
                        if (listVisible) {
                            spin += 360f
                            swapContent { viewModel.shuffle() }
                        }
                    },
                    modifier = Modifier.size(48.dp),
                ) { Icon(AppIcons.Refresh, "Refresh feed", Modifier.rotate(spinAngle)) }
            }
            // Rightmost, so it stays put when Refresh is hidden.
            FilledTonalIconButton(
                onClick = { swapContent { history = !history } },
                modifier = Modifier.size(48.dp),
            ) { SwapIcon(history, AppIcons.History, AppIcons.Home, if (history) "Back to feed" else "History") }
        }

        Surface(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = Sheet,
        ) {
            Box {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        alpha = listAlpha
                        translationY = (1f - listAlpha) * 24f
                    },
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = barPadding),
                ) {
                    if (visible.isEmpty()) {
                        item {
                            Text(
                                if (viewModel.posts.isEmpty()) "Nothing here yet." else "Nothing found.",
                                color = Muted,
                                modifier = Modifier.padding(top = 80.dp),
                            )
                        }
                    }
                    itemsIndexed(visible, key = { _, post -> post.id }) { index, post ->
                        val day = if (history) dayLabel(context, post.createdAt) else null
                        val previousDay = if (history) visible.getOrNull(index - 1)?.let { dayLabel(context, it.createdAt) } else null
                        PostItem(post, day.takeIf { it != previousDay }, menuId == post.id) { menuId = post.id }
                    }
                }

                Column(Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeight = it.height }) {
                    if (viewModel.removed != null) {
                        Surface(shape = CircleShape, color = Color(0xFF35353A), modifier = Modifier.padding(horizontal = 16.dp)) {
                            Row(Modifier.fillMaxWidth().padding(start = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Post deleted", modifier = Modifier.weight(1f))
                                TextButton(onClick = viewModel::undoDelete) { Text("Undo") }
                            }
                        }
                    }
                    BottomBar(
                        searching = searching,
                        text = when {
                            searching -> query
                            target != null -> targetText
                            else -> draft
                        },
                        onTextChange = {
                            when {
                                searching -> query = it
                                target != null -> targetText = it
                                else -> draft = it
                            }
                        },
                        onToggleSearch = {
                            if (searching) closeSearch() else {
                                searching = true
                                tagsOpen = false
                            }
                        },
                        onSend = {
                            when {
                                target == null -> {
                                    viewModel.add(draft)
                                    draft = ""
                                    scope.launch { listState.scrollToItem(0) }
                                }
                                mode == Mode.Edit -> viewModel.edit(target.id, targetText)
                                else -> viewModel.addFollowUp(target.id, targetText)
                            }
                            targetId = null
                            tagsOpen = false
                        },
                        tags = allTags,
                        selectedTag = selectedTag,
                        onTagClick = { tag ->
                            when {
                                searching -> selectedTag = tag.takeIf { it != selectedTag }
                                target != null -> targetText = "$targetText $tag".trim()
                                else -> draft = "$draft $tag".trim()
                            }
                            if (!searching) tagsOpen = false
                        },
                        tagsOpen = tagsOpen,
                        onToggleTags = { tagsOpen = !tagsOpen },
                        modeLabel = when {
                            searching || target == null -> null
                            mode == Mode.Edit -> "Editing post"
                            else -> "Adding a follow-up"
                        },
                        onCancelMode = { targetId = null },
                        modifier = Modifier
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Sheet)))
                            .padding(top = 24.dp)
                            .navigationBarsPadding(),
                    )
                }
            }
        }
    }

    val menuPost = viewModel.posts.find { it.id == menuId }
    if (menuPost != null) {
        fun startMode(newMode: Mode) {
            closeSearch()
            mode = newMode
            targetId = menuPost.id
            targetText = if (newMode == Mode.Edit) menuPost.text else ""
            menuId = null
        }
        ModalBottomSheet(onDismissRequest = { menuId = null }) {
            MenuRow("Follow up") { startMode(Mode.FollowUp) }
            MenuRow("Edit") { startMode(Mode.Edit) }
            MenuRow("Delete", Danger) {
                viewModel.delete(menuPost.id)
                menuId = null
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MenuRow(label: String, color: Color = Color.Unspecified, onClick: () -> Unit) {
    Text(
        label,
        color = color,
        fontSize = 17.sp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
    )
}

private fun dayLabel(context: Context, millis: Long): String = when {
    DateUtils.isToday(millis) -> "Today"
    DateUtils.isToday(millis + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
    else -> DateUtils.formatDateTime(context, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR)
}
