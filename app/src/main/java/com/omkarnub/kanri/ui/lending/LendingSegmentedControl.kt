package com.omkarnub.kanri.ui.lending

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omkarnub.kanri.ui.common.GlassLevel
import com.omkarnub.kanri.ui.common.KanriGlassCard
import com.omkarnub.kanri.ui.theme.KanriMotion
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.ui.theme.kanriPressFeedback

@Composable
fun LendingSegmentedControl(
    selectedTab: LendingTabOption,
    onTabSelected: (LendingTabOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalKanriGlass.current
    val density = LocalDensity.current
    val tabs = LendingTabOption.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    var trackWidthPx by remember { mutableFloatStateOf(0f) }

    val pillIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 440f),
        label = "lendingSegmentedPill"
    )
    val selectedBg = tokens?.accent?.copy(alpha = 0.16f) ?: MaterialTheme.colorScheme.inverseSurface

    KanriGlassCard(
        modifier = modifier.fillMaxWidth(),
        level = GlassLevel.Blur,
        shape = RoundedCornerShape(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(4.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat() }
        ) {
            if (trackWidthPx > 0f) {
                val slotW = trackWidthPx / tabs.size
                val slotWDp = with(density) { slotW.toDp() }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(slotWDp)
                        .graphicsLayer {
                            translationX = pillIndex * slotW
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(selectedBg)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val selectedText = tokens?.accent ?: MaterialTheme.colorScheme.inverseOnSurface
                    val unselectedText = tokens?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) selectedText else unselectedText,
                        animationSpec = tween(durationMillis = 180, easing = KanriMotion.EaseOut),
                        label = "tabText"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .kanriPressFeedback(
                                pressedScale = 0.97f,
                                onClick = { onTabSelected(tab) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (tab) {
                                LendingTabOption.PEOPLE -> "People"
                                LendingTabOption.TIMELINE -> "Timeline"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 13.5.sp
                            ),
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}
