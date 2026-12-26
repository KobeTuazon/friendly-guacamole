package com.myfeed.app

import android.text.format.DateUtils
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

private enum class Tab(val label: String, val symbol: String) {
    Feed("Feed", "☰"),
    Random("Random", "🎲"),
}

@Composable
fun FeedApp(viewModel: FeedViewModel = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(Tab.Feed) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = {
                            tab = item
                            if (item == Tab.Random) viewModel.shuffle()
                        },
                        icon = { Text(item.symbol) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .imePadding()
        when (tab) {
            Tab.Feed -> Feed(viewModel, modifier)
            Tab.Random -> RandomScreen(viewModel, modifier)
        }
    }
}

@Composable
private fun Feed(viewModel: FeedViewModel, modifier: Modifier) {
    var draft by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }

    val allTags = viewModel.posts.flatMap { it.tags }.distinct().sorted()
    val activeTag = selectedTag?.takeIf { it in allTags }
    val visiblePosts = viewModel.posts.filter { post ->
        post.matches(query) && (activeTag == null || activeTag in post.tags)
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("What's on your mind? Use #tags") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    viewModel.add(draft)
                    draft = ""
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("Post") }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                allTags.forEach { tag ->
                    FilterChip(
                        selected = tag == activeTag,
                        onClick = { selectedTag = if (tag == activeTag) null else tag },
                        label = { Text(tag) },
                    )
                }
            }
        }
        if (visiblePosts.isEmpty()) {
            item { Text(if (viewModel.posts.isEmpty()) "No posts yet." else "Nothing found.") }
        }
        items(visiblePosts, key = { it.id }) { post -> PostCard(post, viewModel) }
    }
}

@Composable
private fun RandomScreen(viewModel: FeedViewModel, modifier: Modifier) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val post = viewModel.randomPost ?: viewModel.posts.firstOrNull()
        if (post == null) {
            item { Text("Post something first.") }
        } else {
            item(key = post.id) { PostCard(post, viewModel) }
            item { Button(onClick = viewModel::shuffle) { Text("Another one") } }
        }
    }
}

private enum class PostAction { Edit, FollowUp, Delete }

@Composable
private fun PostCard(post: Post, viewModel: FeedViewModel) {
    var action by rememberSaveable(post.id) { mutableStateOf<PostAction?>(null) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Timestamp(post.createdAt)
            Text(post.text, style = MaterialTheme.typography.bodyLarge)
            post.followUps.forEach { followUp ->
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Timestamp(followUp.createdAt)
                Text(followUp.text)
            }
            Row {
                TextButton(onClick = { action = PostAction.FollowUp }) { Text("Follow up") }
                TextButton(onClick = { action = PostAction.Edit }) { Text("Edit") }
                TextButton(onClick = { action = PostAction.Delete }) { Text("Delete") }
            }
        }
    }

    val close = { action = null }
    when (action) {
        PostAction.Edit -> TextDialog("Edit post", post.text, close) { viewModel.edit(post.id, it) }
        PostAction.FollowUp -> TextDialog("Follow up", "", close) { viewModel.addFollowUp(post.id, it) }
        PostAction.Delete -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Delete this post?") },
            confirmButton = {
                TextButton(onClick = {
                    close()
                    viewModel.delete(post.id)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = close) { Text("Cancel") } },
        )
        null -> Unit
    }
}

@Composable
private fun TextDialog(
    title: String,
    initialText: String,
    onClose: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, minLines = 3) },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(text)
                    onClose()
                },
                enabled = text.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

@Composable
private fun Timestamp(millis: Long) {
    val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR
    Text(
        DateUtils.formatDateTime(LocalContext.current, millis, flags),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
