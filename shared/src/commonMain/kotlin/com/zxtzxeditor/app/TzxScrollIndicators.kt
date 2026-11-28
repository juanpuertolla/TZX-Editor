package com.zxtzxeditor.app

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.max

/** Indicador de desplazamiento multiplataforma. No intercepta clics ni gestos. */
fun Modifier.tzxScrollIndicator(state: ScrollState): Modifier = drawWithContent {
    drawContent()
    val viewport = size.height
    if (viewport <= 0f || state.maxValue <= 0) return@drawWithContent
    val total = viewport + state.maxValue
    val thumbHeight = max(28.dp.toPx(), viewport * viewport / total).coerceAtMost(viewport)
    val travel = viewport - thumbHeight
    val top = travel * state.value.toFloat() / state.maxValue.toFloat()
    drawTzxThumb(top, thumbHeight)
}

/** Indicador aproximado para LazyColumn, incluso con miles de bloques. */
fun Modifier.tzxLazyScrollIndicator(state: LazyListState): Modifier = drawWithContent {
    drawContent()
    val info = state.layoutInfo
    val totalItems = info.totalItemsCount
    val visible = info.visibleItemsInfo
    val viewport = size.height
    if (viewport <= 0f || totalItems == 0 || visible.isEmpty()) return@drawWithContent

    val averageHeight = visible.map { it.size.toFloat() }.average().toFloat()
    if (averageHeight <= 0f) return@drawWithContent
    val estimatedTotal = totalItems * averageHeight
    if (estimatedTotal <= viewport) return@drawWithContent

    val thumbHeight = max(28.dp.toPx(), viewport * viewport / estimatedTotal).coerceAtMost(viewport)
    val travel = viewport - thumbHeight
    val estimatedOffset = state.firstVisibleItemIndex * averageHeight + state.firstVisibleItemScrollOffset
    val fraction = (estimatedOffset / (estimatedTotal - viewport)).coerceIn(0f, 1f)
    drawTzxThumb(travel * fraction, thumbHeight)
}

private fun DrawScope.drawTzxThumb(top: Float, thumbHeight: Float) {
    val barWidth = 5.dp.toPx()
    val rightMargin = 3.dp.toPx()
    val x = size.width - barWidth - rightMargin
    if (x < 0f) return
    drawRoundRect(
        color = Color.Gray.copy(alpha = 0.78f),
        topLeft = Offset(x, top),
        size = Size(barWidth, thumbHeight),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
    )
}
