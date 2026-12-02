package ke.carhire.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import ke.carhire.domain.model.FinancialMonth
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun FinancialLineChart(
    months: List<FinancialMonth>,
    selectedSeries: Set<FinancialChartSeries>,
    onSelectedSeriesChange: (Set<FinancialChartSeries>) -> Unit,
) {
    if (months.isEmpty()) return
    var selectedMonth by remember(months) { mutableStateOf<Int?>(null) }
    fun selectMonth(index: Int) {
        selectedMonth = index.coerceIn(months.indices)
    }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val colors =
        if (dark) listOf(Color(0xFF60A5FA), Color(0xFFFB923C), Color(0xFF4ADE80))
        else listOf(Color(0xFF2563EB), Color(0xFFC2410C), Color(0xFF15803D))
    val textColor = MaterialTheme.colorScheme.onSurface
    val grid = MaterialTheme.colorScheme.outlineVariant
    val series = FinancialChartSeries.entries.filter { it in selectedSeries }
    Column {
        FinancialChartLegend(selectedSeries, onSelectedSeriesChange, colors)
        if (series.isEmpty()) {
            Text("Select at least one line to display the chart.")
            return@Column
        }
        val values = series.associateWith { key -> months.map(key::amount) }
        val amounts = values.values.flatten()
        val low = minOf(0L, amounts.min()).toDouble()
        val high = maxOf(0L, amounts.max()).toDouble().let { if (it == low) it + 100 else it }
        Text("Amount (KES)", style = MaterialTheme.typography.labelSmall)
        Text(
            "Tap a point or month to see exact figures.",
            style = MaterialTheme.typography.bodySmall,
        )
        Canvas(
            Modifier.fillMaxWidth()
                .height(260.dp)
                .testTag("financial-line-chart")
                .pointerInput(months, series) {
                    detectTapGestures { point ->
                        val left = 56.dp.toPx()
                        val right = size.width - 12.dp.toPx()
                        if (point.x >= left - 24.dp.toPx() && point.x <= right + 12.dp.toPx()) {
                            selectMonth(
                                if (months.size == 1) 0
                                else
                                    ((point.x - left) / (right - left) * (months.size - 1))
                                        .roundToInt()
                            )
                        }
                    }
                }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) false
                    else
                        when (event.key) {
                            Key.DirectionLeft -> {
                                selectMonth((selectedMonth ?: 1) - 1)
                                true
                            }
                            Key.DirectionRight -> {
                                selectMonth((selectedMonth ?: -1) + 1)
                                true
                            }
                            Key.Enter,
                            Key.Spacebar -> {
                                selectMonth(selectedMonth ?: 0)
                                true
                            }
                            else -> false
                        }
                }
                .focusable()
                .semantics {
                    contentDescription =
                        "Monthly line graph for ${months.first().month} to ${months.last().month}. Visible lines: ${series.joinToString("; ") { it.label }}. Select a month to show exact figures."
                    role = Role.Button
                    onClick(label = "Show monthly figures") {
                        selectMonth(selectedMonth ?: 0)
                        true
                    }
                    customActions =
                        listOf(
                            CustomAccessibilityAction("Previous month") {
                                selectMonth((selectedMonth ?: 1) - 1)
                                true
                            },
                            CustomAccessibilityAction("Next month") {
                                selectMonth((selectedMonth ?: -1) + 1)
                                true
                            },
                        )
                }
        ) {
            val left = 56.dp.toPx()
            val right = size.width - 12.dp.toPx()
            val top = 14.dp.toPx()
            val bottom = size.height - 32.dp.toPx()
            fun x(index: Int) =
                if (months.size == 1) (left + right) / 2
                else left + (right - left) * index / (months.size - 1)
            fun y(value: Double) =
                bottom - ((value - low) / (high - low) * (bottom - top)).toFloat()
            val paint =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor.toArgb()
                    textSize = 10.sp.toPx()
                }
            for (tick in 0..4) {
                val amount = low + (high - low) * tick / 4
                val position = y(amount)
                drawLine(grid, Offset(left, position), Offset(right, position))
                paint.textAlign = Paint.Align.RIGHT
                val label =
                    when {
                        abs(amount) >= 100000000 ->
                            String.format(Locale.ROOT, "%.1fm", amount / 100000000)
                        abs(amount) >= 100000 ->
                            String.format(Locale.ROOT, "%.1fk", amount / 100000)
                        else -> String.format(Locale.ROOT, "%.0f", amount / 100)
                    }
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    left - 6.dp.toPx(),
                    position + 3.dp.toPx(),
                    paint,
                )
            }
            drawLine(textColor.copy(alpha = 0.5f), Offset(left, y(0.0)), Offset(right, y(0.0)))
            selectedMonth?.let { index ->
                drawLine(
                    textColor.copy(alpha = 0.65f),
                    Offset(x(index), top),
                    Offset(x(index), bottom),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                )
            }
            values.forEach { (key, amounts) ->
                val index = key.ordinal
                val path = Path()
                amounts.forEachIndexed { point, amount ->
                    val position = Offset(x(point), y(amount.toDouble()))
                    if (point == 0) path.moveTo(position.x, position.y)
                    else path.lineTo(position.x, position.y)
                    drawCircle(
                        colors[index],
                        if (point == selectedMonth) 5.dp.toPx() else 2.5.dp.toPx(),
                        position,
                    )
                }
                val effect =
                    when (index) {
                        1 -> PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 4.dp.toPx()))
                        2 -> PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
                        else -> null
                    }
                drawPath(
                    path,
                    colors[index],
                    style = Stroke(width = 2.dp.toPx(), pathEffect = effect),
                )
            }
            val interval = ceil(months.size / 3.0).toInt().coerceAtLeast(1)
            months.forEachIndexed { index, month ->
                if (index % interval == 0 || index == months.lastIndex) {
                    paint.textAlign =
                        when (index) {
                            0 -> Paint.Align.LEFT
                            months.lastIndex -> Paint.Align.RIGHT
                            else -> Paint.Align.CENTER
                        }
                    drawContext.canvas.nativeCanvas.drawText(
                        month.month.toString(),
                        x(index),
                        size.height - 6.dp.toPx(),
                        paint,
                    )
                }
            }
        }
        selectedMonth?.let { index ->
            val month = months[index]
            Card(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("chart-point-details")) {
                Column(Modifier.padding(12.dp)) {
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(
                            "${month.month} | Monthly totals (KES)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        series.forEach { key -> Text("${key.label}: ${money(key.amount(month))}") }
                    }
                    Row {
                        TextButton(onClick = { selectMonth(index - 1) }, enabled = index > 0) {
                            Text("Previous month")
                        }
                        TextButton(
                            onClick = { selectMonth(index + 1) },
                            enabled = index < months.lastIndex,
                        ) {
                            Text("Next month")
                        }
                    }
                    TextButton(onClick = { selectedMonth = null }) { Text("Close point details") }
                }
            }
        }
    }
}
