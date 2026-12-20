package com.takeyourbrain.app.ui.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.takeyourbrain.app.domain.Tree

/**
 * Дерево, которое растёт по дням: [stage] 0 — семечко в земле, 1..6 — подрастает, 7 — выросло.
 * Нарисовано линией, как иконки макета; крона залита [leafColor]. Смена стадии — плавно, с пружинкой.
 */
@Composable
fun GrowingTree(
    stage: Int,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    leafColor: Color = MaterialTheme.colorScheme.primaryContainer,
) {
    val grow by animateFloatAsState(
        targetValue = stage.coerceIn(0, Tree.GROW_DAYS) / Tree.GROW_DAYS.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "tree"
    )
    Canvas(modifier) { drawTree(grow, color, leafColor) }
}

/** [grow] 0..1 — сколько выросло дерево. Все размеры — доли стороны холста. */
private fun DrawScope.drawTree(grow: Float, color: Color, leafColor: Color) {
    val side = size.minDimension
    val left = (size.width - side) / 2
    val top = (size.height - side) / 2
    fun p(x: Float, y: Float) = Offset(left + x * side, top + y * side)
    val line = side / 24f * 1.6f

    // Земля
    val groundY = 0.9f
    drawLine(color, p(0.22f, groundY), p(0.78f, groundY), strokeWidth = line, cap = StrokeCap.Round)

    if (grow <= 0.02f) {
        // Семечко: половинка овала над землёй
        val seed = Size(0.14f * side, 0.1f * side)
        drawOval(leafColor, topLeft = p(0.43f, groundY - 0.08f), size = seed)
        drawOval(color, topLeft = p(0.43f, groundY - 0.08f), size = seed, style = Stroke(line))
        return
    }

    // Ствол растёт вверх, крона — вокруг его верхушки
    val crownY = groundY - (0.1f + 0.48f * grow)
    val radius = 0.07f + 0.19f * grow
    val bumps = listOf(
        Triple(-0.55f, 0.15f, 0.65f),
        Triple(0.55f, 0.15f, 0.65f),
        Triple(0f, -0.35f, 0.75f),
        Triple(0f, 0.2f, 0.6f),
    )
    drawLine(color, p(0.5f, groundY), p(0.5f, crownY + radius * 0.6f), strokeWidth = line, cap = StrokeCap.Round)
    // Сначала толстые контуры всех кругов, потом заливка поверх — остаётся только внешний контур облака
    for ((dx, dy, r) in bumps) {
        drawCircle(color, radius = (r * radius) * side + line, center = p(0.5f + dx * radius, crownY + dy * radius))
    }
    for ((dx, dy, r) in bumps) {
        drawCircle(leafColor, radius = (r * radius) * side, center = p(0.5f + dx * radius, crownY + dy * radius))
    }
    // Ствол и веточки внутри кроны (как в иконке ic_tree)
    val trunkTop = crownY - radius * 0.2f
    drawLine(color, p(0.5f, crownY + radius * 1.1f), p(0.5f, trunkTop), strokeWidth = line, cap = StrokeCap.Round)
    if (grow > 0.4f) {
        val twig = radius * 0.45f
        drawLine(color, p(0.5f, crownY + radius * 0.6f), p(0.5f - twig, crownY + radius * 0.6f - twig),
            strokeWidth = line, cap = StrokeCap.Round)
        drawLine(color, p(0.5f, crownY + radius * 0.3f), p(0.5f + twig, crownY + radius * 0.3f - twig),
            strokeWidth = line, cap = StrokeCap.Round)
    }
}
