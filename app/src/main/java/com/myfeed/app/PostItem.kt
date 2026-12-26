package com.myfeed.app

import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PostItem(post: Post, dayHeading: String?, menuOpen: Boolean, onMore: () -> Unit) {
    val dotsRotation by animateFloatAsState(if (menuOpen) 90f else 0f, label = "dots")
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        if (dayHeading != null) {
            Text(
                dayHeading,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        Timestamp(post.createdAt)
        Spacer(Modifier.height(8.dp))
        Text(post.text, fontSize = 17.sp, lineHeight = 26.sp)
        post.followUps.forEach { followUp ->
            Column(
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .background(FollowUpBubble, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Timestamp(followUp.createdAt)
                Text(followUp.text, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
        IconButton(onClick = onMore, modifier = Modifier.offset(x = (-12).dp)) {
            Icon(AppIcons.More, "Post options", Modifier.rotate(dotsRotation), tint = Muted)
        }
        HorizontalDivider(color = Divider)
    }
}

@Composable
private fun Timestamp(millis: Long) {
    val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_YEAR
    Text(DateUtils.formatDateTime(LocalContext.current, millis, flags), fontSize = 12.sp, color = Muted)
}
