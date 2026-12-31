package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalExpressiveAnimations
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val icon: ImageVector,
    val badgeIcons: List<ImageVector>,
    val titleRes: Int,
    val descRes: Int
)

private val OnboardingPages = listOf(
    OnboardingPage(
        icon = Icons.Rounded.Bedtime,
        badgeIcons = listOf(Icons.Rounded.GraphicEq, Icons.Rounded.Bedtime),
        titleRes = R.string.onboarding_title_1,
        descRes = R.string.onboarding_desc_1
    ),
    OnboardingPage(
        icon = Icons.Rounded.Tune,
        badgeIcons = listOf(Icons.Rounded.Schedule, Icons.Rounded.QrCode2),
        titleRes = R.string.onboarding_title_2,
        descRes = R.string.onboarding_desc_2
    ),
    OnboardingPage(
        icon = Icons.Rounded.NightsStay,
        badgeIcons = listOf(Icons.Rounded.BatteryChargingFull, Icons.Rounded.Widgets),
        titleRes = R.string.onboarding_title_3,
        descRes = R.string.onboarding_desc_3
    )
)

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expressive = LocalExpressiveAnimations.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { OnboardingPages.size })
    val scope = rememberCoroutineScope()
    val isFirstPage = pagerState.currentPage == 0
    val isLastPage = pagerState.currentPage == OnboardingPages.lastIndex

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(
                page = (pagerState.currentPage - 1).coerceAtLeast(0),
                animationSpec = if (expressive) spring(stiffness = Spring.StiffnessMediumLow) else tween(120)
            )
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            colorScheme.background,
            colorScheme.surfaceContainerLow,
            colorScheme.background
        )
    )

    val ambientPhase: Float
    val ambientDrift: Float
    if (expressive) {
        val transition = rememberInfiniteTransition(label = "onboarding_ambient")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "onboarding_breath"
        )
        val d by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "onboarding_orbit"
        )
        ambientPhase = p
        ambientDrift = d
    } else {
        ambientPhase = 0.5f
        ambientDrift = 0f
    }

    Surface(
        color = colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("onboarding_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Soft nocturnal ambient glow drifting gently in the background
            Canvas(modifier = Modifier.fillMaxSize()) {
                val glowCenter = Offset(
                    x = size.width * (0.5f + 0.08f * sin(ambientDrift)),
                    y = size.height * (0.34f + 0.025f * cos(ambientDrift))
                )
                val glowRadius = size.minDimension * (0.56f + 0.06f * ambientPhase)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = 0.14f),
                            colorScheme.secondary.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = glowCenter,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = glowCenter
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // Top bar: app title badge + clear Skip action
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.primaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onBackground
                        )
                    }

                    val skipAlpha by animateFloatAsState(
                        targetValue = if (isLastPage) 0f else 1f,
                        animationSpec = tween(durationMillis = if (expressive) 200 else 80),
                        label = "skip_alpha"
                    )
                    TextButton(
                        onClick = onFinish,
                        enabled = !isLastPage,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .alpha(skipAlpha)
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_skip),
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Swipeable onboarding content
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("onboarding_pager")
                ) { pageIndex ->
                    val page = OnboardingPages[pageIndex]
                    val pageOffset = (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                    val clampedDist = kotlin.math.abs(pageOffset).coerceIn(0f, 1f)

                    OnboardingPageContent(
                        page = page,
                        pageIndex = pageIndex,
                        ambientPhase = ambientPhase,
                        ambientDrift = ambientDrift,
                        pageOffset = pageOffset,
                        expressive = expressive,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = 1f - clampedDist * 0.45f
                                val s = 1f - clampedDist * 0.08f
                                scaleX = s
                                scaleY = s
                            }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Animated pill page indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    repeat(OnboardingPages.size) { idx ->
                        val selected = idx == pagerState.currentPage
                        val pillWidth by animateDpAsState(
                            targetValue = if (selected) 28.dp else 8.dp,
                            animationSpec = if (expressive) {
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                            } else {
                                tween(100)
                            },
                            label = "indicator_width_$idx"
                        )
                        val indicatorCd = stringResource(
                            R.string.onboarding_page_indicator_cd,
                            idx + 1,
                            OnboardingPages.size
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(pillWidth)
                                .clip(CircleShape)
                                .background(
                                    if (selected) colorScheme.primary
                                    else colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
                                )
                                .clickable {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            page = idx,
                                            animationSpec = if (expressive) spring(stiffness = Spring.StiffnessMediumLow) else tween(120)
                                        )
                                    }
                                }
                                .semantics { contentDescription = indicatorCd }
                                .testTag("onboarding_dot_$idx")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bottom Previous / Next (or Get started) controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    val prevAlpha by animateFloatAsState(
                        targetValue = if (isFirstPage) 0f else 1f,
                        animationSpec = tween(durationMillis = if (expressive) 180 else 80),
                        label = "prev_alpha"
                    )
                    TextButton(
                        onClick = {
                            if (!isFirstPage) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = (pagerState.currentPage - 1).coerceAtLeast(0),
                                        animationSpec = if (expressive) spring(stiffness = Spring.StiffnessMediumLow) else tween(120)
                                    )
                                }
                            }
                        },
                        enabled = !isFirstPage,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .alpha(prevAlpha)
                            .testTag("onboarding_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.onboarding_previous),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = {
                            if (isLastPage) {
                                onFinish()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = (pagerState.currentPage + 1).coerceAtMost(OnboardingPages.lastIndex),
                                        animationSpec = if (expressive) spring(stiffness = Spring.StiffnessMediumLow) else tween(120)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        AnimatedContent(
                            targetState = isLastPage,
                            transitionSpec = {
                                fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                            },
                            label = "next_button_content"
                        ) { last ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        if (last) R.string.onboarding_get_started
                                        else R.string.onboarding_next
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = if (last) Icons.Rounded.Check
                                    else Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPageContent(
    page: OnboardingPage,
    pageIndex: Int,
    ambientPhase: Float,
    ambientDrift: Float,
    pageOffset: Float,
    expressive: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val floatOffsetY = if (expressive) (ambientPhase - 0.5f) * 10f else 0f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 12.dp)
    ) {
        // Animated hero acoustic emblem
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(220.dp)
                .graphicsLayer {
                    translationY = floatOffsetY
                    translationX = -pageOffset * 28f
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                val ringScale = 0.92f + ambientPhase * 0.08f

                // Outer breathing halo
                drawCircle(
                    color = colorScheme.primary.copy(alpha = 0.08f + ambientPhase * 0.05f),
                    radius = maxR * ringScale,
                    center = center
                )
                // Middle concentric acoustic ring
                drawCircle(
                    color = colorScheme.primary.copy(alpha = 0.16f),
                    radius = maxR * (0.76f + (1f - ambientPhase) * 0.04f),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                // Subtle animated accent arc
                drawArc(
                    color = colorScheme.primary.copy(alpha = 0.48f),
                    startAngle = (ambientDrift * 180f / PI.toFloat()) + pageIndex * 45f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(center.x - maxR * 0.76f, center.y - maxR * 0.76f),
                    size = androidx.compose.ui.geometry.Size(maxR * 1.52f, maxR * 1.52f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Soft decorative orbiting stars/dots
                for (i in 0 until 5) {
                    val angle = ambientDrift * 0.6f + i * (2f * PI.toFloat() / 5f) + pageIndex
                    val r = maxR * (0.88f - (i % 2) * 0.09f)
                    val dotAlpha = 0.25f + 0.35f * (0.5f + 0.5f * sin(ambientDrift * 2f + i))
                    drawCircle(
                        color = if (i % 2 == 0) colorScheme.primary.copy(alpha = dotAlpha)
                        else colorScheme.tertiary.copy(alpha = dotAlpha * 0.85f),
                        radius = (if (i % 2 == 0) 3.5.dp else 2.5.dp).toPx(),
                        center = Offset(
                            x = center.x + cos(angle) * r,
                            y = center.y + sin(angle) * r
                        )
                    )
                }
            }

            // Central tonal glass icon sphere
            Surface(
                shape = CircleShape,
                color = colorScheme.primaryContainer,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = Modifier.size(116.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = page.icon,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }

            // Subtle paired supporting icon badges floating on opposite corners
            page.badgeIcons.getOrNull(0)?.let { badge ->
                Surface(
                    shape = CircleShape,
                    color = colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 26.dp, end = 18.dp)
                        .size(44.dp)
                        .graphicsLayer {
                            translationY = -floatOffsetY * 0.6f
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = badge,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            page.badgeIcons.getOrNull(1)?.let { badge ->
                Surface(
                    shape = CircleShape,
                    color = colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 24.dp, start = 18.dp)
                        .size(44.dp)
                        .graphicsLayer {
                            translationY = floatOffsetY * 0.55f
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = badge,
                            contentDescription = null,
                            tint = colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(page.titleRes),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(page.descRes),
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
        )
    }
}
