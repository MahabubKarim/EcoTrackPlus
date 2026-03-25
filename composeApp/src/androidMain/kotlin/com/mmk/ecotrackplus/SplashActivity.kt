package com.mmk.ecotrackplus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.mmk.ecotrackplus.core.settings.ThemeMode
import com.mmk.ecotrackplus.core.settings.ThemePreferenceManager
import com.mmk.ecotrackplus.design.theme.EcoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * SplashActivity — animated planet splash screen.
 *
 * Flow:
 *  1. Reads saved ThemeMode from DataStore.
 *  2. Renders the animated Compose splash (planet + blobs + orbiting dots).
 *  3. After SPLASH_DURATION_MS, navigates to MainActivity and finishes.
 *
 * The splash automatically respects dark/light theme — no manual toggle needed.
 */
class SplashActivity : ComponentActivity() {

    companion object {
        private const val SPLASH_DURATION_MS = 3_200L
    }

    private val themeManager: ThemePreferenceManager by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycleScope.launch {
            // Read saved theme preference (suspends briefly on first launch)
            val themeMode = themeManager.themeMode.first()

            // Navigate to MainActivity after the splash completes
            delay(SPLASH_DURATION_MS)
            startActivity(Intent(this@SplashActivity, MainActivity::class.java))
            finish()
            // Slide the transition: splash exits left, main enters from right
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }

        setContent {
            val themeMode by themeManager.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            val isSystemDark = isSystemInDarkTheme()
            EcoTheme(themeMode = themeMode) {
                val isDark = when (themeMode) {
                    ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                    ThemeMode.SYSTEM -> isSystemDark
                }

                SplashContent(isDark = isDark)
            }
        }
    }
}

// Composable splash content

@Composable
private fun SplashContent(isDark: Boolean) {

    // Color tokens
    val bgColor = if (isDark) Color(0xFF060E0A) else Color(0xFFF0FAF4)
    val gridColor = if (isDark) Color(0xCD178D43) else Color(0xBE22C55E)
    val planetDark1 = Color(0xFF091A0F)
    val planetDark2 = Color(0xFF040D07)
    val planetLight = Color(0xFF0D2C18)
    val orbitColor = Color(0xA322C55E)
    val textColor = Color(0xFF33754D)
    val subColor = Color(0x7043A665)

    // Entry scale animation (0.4 → 1.0 in 1.2 s)
    val entryAnim = remember { Animatable(0.4f) }
    val alphaAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch {
            entryAnim.animateTo(1f, animationSpec = tween(1_200, easing = FastOutSlowInEasing))
        }
        launch {
            alphaAnim.animateTo(1f, animationSpec = tween(900, easing = LinearEasing))
        }
    }

    // Infinite time for continuous animations
    val infiniteTransition = rememberInfiniteTransition(label = "splash")
    val time by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 100f,
        animationSpec = infiniteRepeatable(tween(100_000, easing = LinearEasing)),
        label = "time"
    )
    val t = time * 0.001f  // seconds-like unit

    // Branding fade-in (delayed 1.4 s)
    val brandAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(1_400)
        brandAlpha.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing))
    }

    // Text measurer for drawText
    val textMeasurer = rememberTextMeasurer()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {

        // Grid background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = size.width / 9f
            for (x in 0..(size.width / step + 1).toInt()) {
                drawLine(gridColor, Offset(x * step, 0f), Offset(x * step, size.height), 0.7f)
            }
            for (y in 0..(size.height / step + 1).toInt()) {
                drawLine(gridColor, Offset(0f, y * step), Offset(size.width, y * step), 0.7f)
            }
        }

        // Planet + orbit + dots
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .aspectRatio(1f)
                .graphicsLayer {
                    scaleX = entryAnim.value
                    scaleY = entryAnim.value
                    alpha = alphaAnim.value
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val pr = size.width * 0.38f  // planet radius

            // ── Atmosphere glow ──────────────────────────────────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x00000000),
                        if (isDark) Color(0x14228B22) else Color(0xD2124F12),
                        Color(0x00000000),
                    ),
                    center = Offset(cx, cy),
                    radius = pr * 1.25f,
                ),
                radius = pr * 1.25f,
                center = Offset(cx, cy),
            )

            // ── Planet body ──────────────────────────────────────────────────
            val planetBrush = Brush.radialGradient(
                colors = listOf(planetLight, planetDark1, planetDark2),
                center = Offset(cx - pr * 0.22f, cy - pr * 0.22f),
                radius = pr * 1.35f,
            )
            drawCircle(brush = planetBrush, radius = pr, center = Offset(cx, cy))

            // ── Highlight (top-left shimmer) ─────────────────────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3A1E4026), Color(0x00000000)),
                    center = Offset(cx - pr * 0.28f, cy - pr * 0.28f),
                    radius = pr * 1.0f,
                ),
                radius = pr,
                center = Offset(cx, cy),
            )

            // ── Depth ring ───────────────────────────────────────────────────
            drawCircle(
                color = Color(0x99000000),
                radius = pr,
                center = Offset(cx, cy),
                style = Stroke(width = pr * 0.022f),
            )

            // ── Green blobs ──────────────────────────────────────────────────
            clipPath(Path().apply {
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        center = Offset(cx, cy), radius = pr * 0.97f
                    )
                )
            }) {
                data class Blob(
                    val ox: Float, val oy: Float, val rx: Float, val ry: Float,
                    val phase: Float, val speed: Float, val r: Int, val g: Int, val b: Int
                )

                val blobs = listOf(
                    Blob(-0.08f, -0.22f, 0.20f, 0.15f, 0.0f, 0.6f, 39, 160, 80),
                    Blob(0.05f, -0.06f, 0.14f, 0.11f, 1.2f, 0.5f, 22, 140, 65),
                    Blob(-0.12f, 0.08f, 0.11f, 0.09f, 2.4f, 0.7f, 15, 115, 55),
                    Blob(0.06f, 0.16f, 0.09f, 0.07f, 3.6f, 0.55f, 18, 100, 48),
                    Blob(-0.02f, 0.05f, 0.07f, 0.06f, 0.8f, 0.65f, 28, 130, 62),
                )

                blobs.forEach { b ->
                    val breathe = 1f + 0.06f * sin((t * b.speed + b.phase))
                    val wobX = pr * 0.03f * sin(t * b.speed * 0.7f + b.phase)
                    val wobY = pr * 0.025f * cos(t * b.speed * 0.9f + b.phase + 1f)
                    val bx = cx + pr * b.ox + wobX
                    val by = cy + pr * b.oy + wobY
                    val rx = pr * b.rx * breathe
                    val ry = pr * b.ry * breathe

                    // Glow
                    drawOval(
                        brush = Brush.radialGradient(
                            listOf(Color(b.r, b.g, b.b, 56), Color.Transparent),
                            center = Offset(bx, by), radius = rx * 1.6f,
                        ),
                        topLeft = Offset(bx - rx * 1.6f, by - ry * 1.6f),
                        size = Size(rx * 3.2f, ry * 3.2f),
                    )

                    // Body
                    val alpha = (0.82f + 0.12f * sin(t * b.speed * 0.5f + b.phase)).coerceIn(0f, 1f)
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(
                                    min(255, b.r + 25),
                                    min(255, b.g + 25),
                                    min(255, b.b + 15),
                                    (alpha * 255).toInt()
                                ),
                                Color(b.r, b.g, b.b, (alpha * 220).toInt()),
                                Color(
                                    max(0, b.r - 15),
                                    max(0, b.g - 20),
                                    max(0, b.b - 10),
                                    (alpha * 178).toInt()
                                ),
                            ),
                            center = Offset(bx - rx * 0.2f, by - ry * 0.2f),
                            radius = rx,
                        ),
                        topLeft = Offset(bx - rx, by - ry),
                        size = Size(rx * 2f, ry * 2f),
                    )
                }
            }

            // ── Orbit ring (dashed ellipse, tilted) ──────────────────────────
            val orx = pr * 1.44f
            val ory = pr * 0.22f
            val tilt = -0.08f
            val orbitCy = cy + pr * 0.05f

            withTransform({
                translate(cx, orbitCy)
                rotate(Math.toDegrees(tilt.toDouble()).toFloat())
            }) {
                // Back half
                drawArc(
                    color = orbitColor.copy(alpha = if (isDark) 0.18f else 0.14f),
                    startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(-orx, -ory),
                    size = Size(orx * 2f, ory * 2f),
                    style = Stroke(
                        width = 1.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f))
                    ),
                )
                // Front half
                drawArc(
                    color = orbitColor.copy(alpha = if (isDark) 0.35f else 0.24f),
                    startAngle = 0f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(-orx, -ory),
                    size = Size(orx * 2f, ory * 2f),
                    style = Stroke(width = 1.2f),
                )
            }

            // ── Orbiting dots ────────────────────────────────────────────────
            data class OrbitDot(
                val phase: Float, val distMul: Float, val r: Float,
                val speed: Float, val red: Int, val grn: Int, val blu: Int, val glow: Boolean
            )

            val dots = listOf(
                OrbitDot(0.3f, 1.38f, 0.028f, 0.55f, 34, 197, 94, true),
                OrbitDot(2.1f, 1.52f, 0.018f, -0.38f, 99, 179, 214, false),
                OrbitDot(3.8f, 1.42f, 0.014f, 0.42f, 144, 238, 144, false),
            )

            dots.forEach { d ->
                val angle = d.phase + t * d.speed
                val ex = orx * cos(angle)
                val ey = ory * sin(angle)
                val px = cx + ex * cos(tilt) - ey * sin(tilt)
                val py = orbitCy + ex * sin(tilt) + ey * cos(tilt)
                val dotR = pr * d.r
                val inFront = sin(angle) > 0
                val distC = sqrt((px - cx).pow(2) + (py - cy).pow(2))

                if (!inFront && distC < pr * 0.92f) return@forEach  // hidden by planet

                if (!inFront) {
                    drawCircle(Color(d.red, d.grn, d.blu, 77), dotR * 0.7f, Offset(px, py))
                    return@forEach
                }

                if (d.glow) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(d.red, d.grn, d.blu, 115), Color.Transparent),
                            center = Offset(px, py), radius = dotR * 3f,
                        ),
                        radius = dotR * 3f, center = Offset(px, py),
                    )
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(min(255, d.red + 60), min(255, d.grn + 60), min(255, d.blu + 60)),
                            Color(d.red, d.grn, d.blu),
                            Color(max(0, d.red - 40), max(0, d.grn - 40), max(0, d.blu - 40)),
                        ),
                        center = Offset(px - dotR * 0.25f, py - dotR * 0.25f),
                        radius = dotR,
                    ),
                    radius = dotR, center = Offset(px, py),
                )
            }
        }

        // Branding below planet
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 72.dp)
                .graphicsLayer { alpha = brandAlpha.value },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            androidx.compose.material3.Text(
                text = "EcoTrack+",
                style = TextStyle(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Spacer(Modifier.height(6.dp))
            androidx.compose.material3.Text(
                text = "TRACK · REDUCE · THRIVE",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    color = subColor,
                    letterSpacing = 2.5.sp,
                ),
            )

            // Loading bar
            Spacer(Modifier.height(28.dp))
            val loaderAnim = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                delay(1_600)
                loaderAnim.animateTo(
                    1f,
                    animationSpec = tween(1_300, easing = FastOutSlowInEasing)
                )
            }
            Box(
                modifier = Modifier
                    .width(160.dp)
                    .height(2.dp)
                    .graphicsLayer { alpha = if (loaderAnim.value > 0f) 1f else 0f }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Track
                    drawRect(Color(0x2F22C55E))
                    // Bar
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFF22C55E), Color(0xFF4ADE80), Color(0xFF2DD4BF))
                        ),
                        size = Size(size.width * loaderAnim.value, size.height),
                    )
                }
            }
        }
    }
}
