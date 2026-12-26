package com.myfeed.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier

private fun strokeIcon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()

object AppIcons {
    val Refresh = strokeIcon("refresh", "M20 11a8 8 0 0 0-15-3M4 13a8 8 0 0 0 15 3M5 3v5h5M19 21v-5h-5")
    val History = strokeIcon("history", "M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5M12 7v5l3 2")
    val Home = strokeIcon("home", "M3 11l9-8 9 8M5 10v10h14V10")
    val Search = strokeIcon("search", "M11 4a7 7 0 1 0 0 14a7 7 0 0 0 0-14M20 20l-4-4")
    val Close = strokeIcon("close", "M6 6l12 12M18 6L6 18")
    val Plus = strokeIcon("plus", "M12 5v14M5 12h14")
    val Send = strokeIcon("send", "M12 19V5M5 12l7-7 7 7")
    val More = strokeIcon("more", "M5 12h.01M12 12h.01M19 12h.01")
}

/** Rotates and fades from one icon to the other. */
@Composable
fun SwapIcon(showSecond: Boolean, first: ImageVector, second: ImageVector, description: String) {
    val progress by animateFloatAsState(if (showSecond) 1f else 0f, tween(300), label = "swap")
    Box(contentAlignment = Alignment.Center) {
        Icon(first, description.takeIf { !showSecond }, Modifier.graphicsLayer {
            alpha = 1f - progress
            rotationZ = -90f * progress
        })
        Icon(second, description.takeIf { showSecond }, Modifier.graphicsLayer {
            alpha = progress
            rotationZ = 90f * (1f - progress)
        })
    }
}
