package com.myfeed.app

import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun BottomBar(
    searching: Boolean,
    text: String,
    onTextChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSend: () -> Unit,
    tags: List<String>,
    selectedTag: String?,
    onTagClick: (String) -> Unit,
    tagsOpen: Boolean,
    onToggleTags: () -> Unit,
    modeLabel: String?,
    onCancelMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 12.dp).padding(bottom = 16.dp)) {
        AnimatedVisibility(
            visible = tags.isNotEmpty() && (searching || tagsOpen),
            enter = fadeIn() + slideInVertically { it / 4 },
            exit = fadeOut() + slideOutVertically { it / 4 },
        ) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tags.forEach { tag ->
                    FilterChip(
                        selected = searching && tag == selectedTag,
                        onClick = { onTagClick(tag) },
                        label = { Text(tag) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Glass,
                            selectedContainerColor = Accent,
                            selectedLabelColor = OnAccent,
                        ),
                    )
                }
            }
        }
        if (modeLabel != null) {
            Surface(shape = CircleShape, color = Glass, modifier = Modifier.padding(bottom = 8.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(modeLabel, color = Accent, modifier = Modifier.weight(1f))
                    TextButton(onClick = onCancelMode) { Text("Cancel") }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = onToggleSearch,
                shape = CircleShape,
                color = Glass,
                border = BorderStroke(1.dp, GlassEdge),
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    SwapIcon(searching, AppIcons.Search, AppIcons.Close, if (searching) "Close search" else "Search")
                }
            }
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                color = Glass,
                border = BorderStroke(1.dp, GlassEdge),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextField(
                        value = text,
                        onValueChange = onTextChange,
                        placeholder = { Text(if (searching) "Search your posts" else "What's on your mind?") },
                        singleLine = searching,
                        maxLines = 5,
                        modifier = Modifier.weight(1f),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                    if (!searching) {
                        val plusRotation by animateFloatAsState(if (tagsOpen) 45f else 0f, label = "plus")
                        IconButton(onClick = onToggleTags, enabled = tags.isNotEmpty()) {
                            Icon(AppIcons.Plus, "Add a tag", Modifier.rotate(plusRotation))
                        }
                        SendButton(enabled = text.isNotBlank(), onSend = onSend)
                    }
                }
            }
        }
    }
}

/** The arrow leaves through the top and comes back in from the bottom. */
@Composable
private fun SendButton(enabled: Boolean, onSend: () -> Unit) {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val distance = with(LocalDensity.current) { 32.dp.toPx() }

    Surface(
        onClick = {
            onSend()
            scope.launch {
                offset.animateTo(-distance, tween(200))
                offset.snapTo(distance)
                offset.animateTo(0f, tween(250))
            }
        },
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) Accent else Color(0xFF3A3A40),
        contentColor = if (enabled) OnAccent else Muted,
        modifier = Modifier.padding(end = 6.dp).size(44.dp),
    ) {
        Box(Modifier.clip(CircleShape), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Send, "Post", Modifier.graphicsLayer { translationY = offset.value })
        }
    }
}
