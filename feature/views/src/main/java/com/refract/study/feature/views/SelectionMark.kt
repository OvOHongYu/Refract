package com.refract.study.feature.views

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refract.study.designsystem.theme.Refract

/** Shared square selection checkbox indicator for note rows in Library views. */
@Composable
fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    val c = Refract.colors
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier
            .size(19.dp)
            .clip(shape)
            .background(if (selected) c.acid else c.glassFillStrong)
            .border(1.5.dp, if (selected) c.inkPrimary else c.inkSecondary, shape)
            .semantics { contentDescription = if (selected) "已选中" else "未选中" },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.inkPrimary)
        }
    }
}
