package com.feedlauncher.app.ui.screens

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun PlatformVerticalScrollbar(state: LazyListState, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurface
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(state),
        modifier = modifier,
        style = LocalScrollbarStyle.current.copy(
            minimalHeight = 40.dp,
            thickness = 10.dp,
            shape = RoundedCornerShape(5.dp),
            hoverDurationMillis = 400,
            unhoverColor = color.copy(alpha = 0.35f),
            hoverColor = color.copy(alpha = 0.7f)
        )
    )
}
