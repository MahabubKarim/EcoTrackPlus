package com.mmk.ecotrackplus.design.component

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmk.ecotrackplus.design.theme.*
import com.mmk.ecotrackplus.domain.model.DailyTotal
import com.mmk.ecotrackplus.domain.model.EmissionCategory
import kotlinx.datetime.DayOfWeek
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * A standardized card component with consistent corner rounding and padding.
 * Uses [MaterialTheme.colorScheme.surface] for background.
 */
@Composable
fun EcoCard(
    modifier: Modifier = Modifier,
    elevation: Dp = 2.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier  = modifier,
        shape     = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        colors    = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        content   = { Column(modifier = Modifier.padding(16.dp), content = content) },
    )
}

/**
 * A card component with a linear gradient background.
 * Ideal for highlight sections or dashboard summary cards.
 */
@Composable
fun EcoGradientCard(
    modifier: Modifier = Modifier,
    gradientColors: List<Color> = listOf(EcoGreen600, EcoGreen900),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape    = RoundedCornerShape(20.dp),
    ) {
        Box(
            modifier = Modifier
                .background(brush = Brush.linearGradientBrush(gradientColors))
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), content = content)
        }
    }
}

/**
 * Custom modifier extension to apply a brush background using [drawBehind].
 */
@Composable
private fun Modifier.background(brush: Brush) = this.then(
    Modifier.drawBehind { drawRect(brush = brush) }
)

/**
 * Helper to create a linear gradient brush from top-left to bottom-right.
 */
private fun Brush.Companion.linearGradientBrush(colors: List<Color>) =
    linearGradient(colors = colors, start = Offset.Zero, end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY))

/**
 * Primary action button with a fixed height and custom corner radius.
 */
@Composable
fun EcoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    Button(
        onClick  = onClick,
        modifier = modifier.height(52.dp),
        enabled  = enabled,
        shape    = RoundedCornerShape(14.dp),
        colors   = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
    ) {
        leadingIcon?.invoke()
        if (leadingIcon != null) Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Outlined version of the Eco button, used for secondary or neutral actions.
 */
@Composable
fun EcoOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick  = onClick,
        modifier = modifier.height(52.dp),
        shape    = RoundedCornerShape(14.dp),
        border   = ButtonDefaults.outlinedButtonBorder,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Customized [OutlinedTextField] with a standard corner radius and branding colors.
 */
@Composable
fun EcoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value         = value,
        onValueChange = onValueChange,
        label         = { Text(label) },
        modifier      = modifier.fillMaxWidth(),
        shape         = RoundedCornerShape(12.dp),
        singleLine    = true,
        trailingIcon  = trailingIcon,
        colors        = OutlinedTextFieldDefaults.colors(
            focusedBorderColor   = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
    )
}

/**
 * Reusable selection chip for filtering or category selection.
 */
@Composable
fun EcoChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick  = onClick,
        label    = { Text(label, style = MaterialTheme.typography.labelMedium) },
        modifier = modifier,
        colors   = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor     = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

/**
 * A custom-drawn animated donut chart using [Canvas] to visualize CO2 impact.
 * The chart color changes dynamically based on the [co2Kg] value.
 */
@Composable
fun CO2DonutChart(
    co2Kg: Double,
    maxKg: Double = 20.0,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
) {
    // Animate the arc sweep to provide a smooth visual transition.
    val sweep by animateFloatAsState(
        targetValue    = ((co2Kg / maxKg).coerceIn(0.0, 1.0) * 360f).toFloat(),
        animationSpec  = tween(1_000, easing = FastOutSlowInEasing),
        label          = "donut_sweep",
    )
    val color = footprintColor(co2Kg)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 24f, cap = StrokeCap.Round)
            val inset  = 12f
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            // Background track drawing
            drawArc(color = Color.LightGray.copy(alpha = 0.3f), startAngle = -90f,
                sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            // Foreground progress arc drawing
            drawArc(color = color, startAngle = -90f, sweepAngle = sweep,
                useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        }
        // Central text displaying the numeric value.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text  = "${(co2Kg * 10).roundToInt() / 10.0}",
                style = MaterialTheme.typography.headlineMedium,
                color = color, fontWeight = FontWeight.Bold,
            )
            Text("kg CO₂", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f))
        }
    }
}

/**
 * An animated weekly bar chart using [Canvas] to visualize daily emissions.
 * Shows the past 7 days with animated bars and day labels.
 *
 * @param dailyTotals List of [DailyTotal] for the past 7 days.
 * @param modifier Modifier for layout customization.
 * @param barColor Primary color for the bars.
 * @param height Height of the chart.
 */
@Composable
fun WeeklyBarChart(
    dailyTotals: List<DailyTotal>,
    modifier: Modifier = Modifier,
    barColor: Color = EcoGreen500,
    budgetLineKg: Double = 11.0,
    height: Dp = 180.dp,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val budgetColor = EcoWarning

    // Find max value for scaling (minimum 1.0 to avoid division by zero)
    val maxValue = (dailyTotals.maxOfOrNull { it.co2Kg } ?: 1.0).coerceAtLeast(budgetLineKg)

    // Animate each bar's height
    val animatedValues = dailyTotals.map { daily ->
        animateFloatAsState(
            targetValue = (daily.co2Kg / maxValue).toFloat().coerceIn(0f, 1f),
            animationSpec = tween(800, easing = FastOutSlowInEasing),
            label = "bar_${daily.date}"
        )
    }

    // Day labels (Mon, Tue, etc.)
    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val barCount = dailyTotals.size.coerceIn(1, 7)
        val chartHeight = size.height - 40f  // Leave space for labels
        val chartTop = 20f
        val barWidth = (size.width - 60f) / barCount - 8f
        val barSpacing = 8f
        val startX = 30f

        // Draw budget line
        val budgetY = chartTop + chartHeight * (1 - (budgetLineKg / maxValue).toFloat())
        drawLine(
            color = budgetColor,
            start = Offset(startX, budgetY),
            end = Offset(size.width - 20f, budgetY),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        )

        // Draw bars
        animatedValues.forEachIndexed { index, animatedValue ->
            val barHeight = chartHeight * animatedValue.value
            val x = startX + index * (barWidth + barSpacing)
            val y = chartTop + chartHeight - barHeight

            // Bar background
            drawRoundRect(
                color = barColor.copy(alpha = 0.2f),
                topLeft = Offset(x, chartTop),
                size = Size(barWidth, chartHeight),
                cornerRadius = CornerRadius(8f, 8f)
            )

            // Actual bar
            val daily = dailyTotals.getOrNull(index)
            val thisBarColor = if (daily != null && daily.co2Kg > budgetLineKg) {
                EcoDanger
            } else {
                barColor
            }

            drawRoundRect(
                color = thisBarColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(8f, 8f)
            )

            // Day label
            val dayIndex = dailyTotals.getOrNull(index)?.date?.dayOfWeek?.ordinal ?: index
            val label = dayLabels.getOrElse(dayIndex) { "?" }
            val textLayoutResult = textMeasurer.measure(
                text = label,
                style = TextStyle(fontSize = 12.sp, color = labelColor)
            )

            drawText(
                textLayoutResult = textLayoutResult,
                topLeft = Offset(
                    x + barWidth / 2 - textLayoutResult.size.width / 2,
                    size.height - 20f
                )
            )
        }

        // Y-axis label for budget
        val budgetLabel = textMeasurer.measure(
            text = "${budgetLineKg.toInt()}",
            style = TextStyle(fontSize = 10.sp, color = budgetColor)
        )
        drawText(
            textLayoutResult = budgetLabel,
            topLeft = Offset(5f, budgetY - budgetLabel.size.height / 2)
        )
    }
}

/**
 * Impact dashboard showing environmental equivalents.
 * Displays trees needed, kWh equivalent, and comparison metrics.
 */
@Composable
fun ImpactDashboard(
    totalCO2Kg: Double,
    treesNeeded: Double,
    kWhEquivalent: Double,
    percentOfBudget: Double,
    modifier: Modifier = Modifier,
) {
    EcoCard(modifier = modifier.fillMaxWidth()) {
        Text(
            "Your Impact",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ImpactMetric(
                value = "${treesNeeded.format(1)}",
                label = "Trees to offset",
                emoji = "🌳"
            )
            ImpactMetric(
                value = "${kWhEquivalent.format(0)}",
                label = "kWh equivalent",
                emoji = "⚡"
            )
            ImpactMetric(
                value = "${percentOfBudget.format(0)}%",
                label = "of daily budget",
                emoji = if (percentOfBudget <= 100) "✅" else "⚠️"
            )
        }

        Spacer(Modifier.height(16.dp))

        // Progress toward daily budget
        val progress = (percentOfBudget / 100).coerceIn(0.0, 1.5).toFloat()
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Daily Budget (11 kg CO₂)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${totalCO2Kg.format(1)} kg",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (percentOfBudget <= 100) EcoGreen500 else EcoDanger
                )
            }
            Spacer(Modifier.height(4.dp))
            EcoProgressBar(
                progress = progress,
                color = if (percentOfBudget <= 100) EcoGreen500 else EcoDanger
            )
        }
    }
}

/**
 * Individual impact metric display.
 */
@Composable
private fun ImpactMetric(
    value: String,
    label: String,
    emoji: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 28.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Category breakdown pie chart or horizontal bars.
 */
@Composable
fun CategoryBreakdown(
    breakdown: Map<EmissionCategory, Double>,
    modifier: Modifier = Modifier,
) {
    val total = breakdown.values.sum().coerceAtLeast(0.01)
    val sortedCategories = breakdown.entries.sortedByDescending { it.value }

    EcoCard(modifier = modifier.fillMaxWidth()) {
        Text(
            "By Category",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))

        sortedCategories.forEach { (category, value) ->
            val percentage = ((value / total) * 100).coerceIn(0.0, 100.0)
            val animatedProgress by animateFloatAsState(
                targetValue = (percentage / 100).toFloat(),
                animationSpec = tween(600),
                label = "category_${category.name}"
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(category.emoji, fontSize = 20.sp)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            category.label,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "${value.format(1)} kg (${percentage.format(0)}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = EcoChartColors[category.ordinal % EcoChartColors.size],
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Trajectory projection card showing monthly/yearly estimates.
 */
@Composable
fun TrajectoryCard(
    projectedMonthlyKg: Double,
    projectedYearlyKg: Double,
    worldAverageYearlyKg: Double = 4_600.0, // ~12.6 kg/day * 365
    modifier: Modifier = Modifier,
) {
    val percentOfAverage = (projectedYearlyKg / worldAverageYearlyKg * 100).coerceIn(0.0, 200.0)

    EcoGradientCard(
        modifier = modifier.fillMaxWidth(),
        gradientColors = if (percentOfAverage <= 100) {
            listOf(EcoGreen500, EcoTeal500)
        } else {
            listOf(EcoWarning, EcoDanger)
        }
    ) {
        Text(
            "Projected Emissions",
            style = MaterialTheme.typography.titleSmall,
            color = Color.White.copy(alpha = 0.9f)
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${projectedMonthlyKg.format(0)}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "kg/month",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${(projectedYearlyKg / 1000).format(1)}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    "tonnes/year",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            if (percentOfAverage <= 100) {
                "🎉 ${(100 - percentOfAverage).format(0)}% below world average!"
            } else {
                "📈 ${(percentOfAverage - 100).format(0)}% above world average"
            },
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Activity type selector card for logging entries.
 */
@Composable
fun ActivityTypeCard(
    emoji: String,
    name: String,
    description: String,
    factor: Double,
    unit: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (selected) 4.dp else 1.dp
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${factor.format(3)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = footprintColor(factor * 10) // Scale for visual effect
                )
                Text(
                    "kg/$unit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * An animated linear progress bar with rounded caps.
 */
@Composable
fun EcoProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val animatedProgress by animateFloatAsState(
        targetValue   = progress.coerceIn(0f, 1f),
        animationSpec = tween(800),
        label         = "progress",
    )
    LinearProgressIndicator(
        progress         = { animatedProgress },
        modifier         = modifier.fillMaxWidth().height(8.dp),
        color            = color,
        trackColor       = MaterialTheme.colorScheme.surfaceVariant,
        strokeCap        = StrokeCap.Round,
    )
}

/**
 * A small pill-shaped badge component for labels and tags.
 */
@Composable
fun EcoBadgePill(
    label: String,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier  = modifier,
        shape     = RoundedCornerShape(50),
        color     = color.copy(alpha = 0.15f),
    ) {
        Text(
            text      = label,
            modifier  = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style     = MaterialTheme.typography.labelSmall,
            color     = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Full-screen loading overlay with a standard [CircularProgressIndicator].
 */
@Composable
fun EcoLoadingSpinner(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Component to display an error message with an optional retry action.
 */
@Composable
fun EcoErrorState(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier            = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("⚠️", fontSize = 40.sp)
        Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onRetry != null) {
            EcoOutlinedButton(text = "Try again", onClick = onRetry)
        }
    }
}

/**
 * Component to display an empty state placeholder when no data is available.
 */
@Composable
fun EcoEmptyState(
    emoji: String = "🌱",
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier            = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(emoji, fontSize = 56.sp)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.invoke()
    }
}

/**
 * Extension function to format doubles with specified decimal places.
 */
/*private fun Double.format(decimals: Int): String {
    val factor = Math.pow(10.0, decimals.toDouble())
    return ((this * factor).roundToInt() / factor).toString()
}*/

private fun Double.format(decimals: Int): String {
    val factor = 10.0.pow(decimals.toDouble())
    return ((this * factor).roundToInt() / factor).toString()
}

@Preview
@Composable
fun CO2DonutChartPreview() {
    EcoTheme {
        Surface {
            CO2DonutChart(
                co2Kg = 12.5,
                maxKg = 20.0,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}