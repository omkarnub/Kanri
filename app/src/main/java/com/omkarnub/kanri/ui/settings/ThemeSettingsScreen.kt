package com.omkarnub.kanri.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omkarnub.kanri.ui.common.GlassBackgroundType
import com.omkarnub.kanri.ui.common.GlassLevel
import com.omkarnub.kanri.ui.common.KanriGlassCard
import com.omkarnub.kanri.ui.theme.GoogleSansFlex
import com.omkarnub.kanri.ui.theme.KanriMotion
import com.omkarnub.kanri.ui.theme.LocalKanriGlass
import com.omkarnub.kanri.ui.theme.Panchang
import com.omkarnub.kanri.ui.theme.ThemeMode
import com.omkarnub.kanri.ui.theme.ThemePreferences
import com.omkarnub.kanri.util.rememberKanriHaptics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSettingsScreen(
    onBack: () -> Unit,
    onNavigateToGlassCustomizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberKanriHaptics()
    val themePrefs = remember { ThemePreferences.getInstance(context) }

    val currentThemeMode by themePrefs.themeModeFlow.collectAsStateWithLifecycle()
    val activeShader by themePrefs.glassBackgroundFlow.collectAsStateWithLifecycle()
    val isBackgroundAnimationEnabled by themePrefs.animateBackgroundFlow.collectAsStateWithLifecycle()

    BackHandler { onBack() }

    val tokens = LocalKanriGlass.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (tokens != null) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "APPEARANCE",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = Panchang,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            fontSize = 14.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        haptics.click()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Section 1: Minimal Theme Mode Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "THEME",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp,
                            fontSize = 11.sp
                        ),
                        color = tokens?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThemePreviewCard(
                                mode = ThemeMode.DARK,
                                isSelected = currentThemeMode == ThemeMode.DARK,
                                onClick = { themePrefs.themeMode = ThemeMode.DARK },
                                modifier = Modifier.weight(1f)
                            )
                            ThemePreviewCard(
                                mode = ThemeMode.AMOLED,
                                isSelected = currentThemeMode == ThemeMode.AMOLED,
                                onClick = { themePrefs.themeMode = ThemeMode.AMOLED },
                                modifier = Modifier.weight(1f)
                            )
                            ThemePreviewCard(
                                mode = ThemeMode.LIGHT,
                                isSelected = currentThemeMode == ThemeMode.LIGHT,
                                onClick = { themePrefs.themeMode = ThemeMode.LIGHT },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThemePreviewCard(
                                mode = ThemeMode.MATERIAL_YOU,
                                isSelected = currentThemeMode == ThemeMode.MATERIAL_YOU,
                                onClick = { themePrefs.themeMode = ThemeMode.MATERIAL_YOU },
                                modifier = Modifier.weight(1f)
                            )
                            ThemePreviewCard(
                                mode = ThemeMode.GLASS,
                                isSelected = currentThemeMode == ThemeMode.GLASS,
                                onClick = { themePrefs.themeMode = ThemeMode.GLASS },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Section 2: Glass Controls & Minimal Backdrop List
            item {
                AnimatedVisibility(
                    visible = currentThemeMode == ThemeMode.GLASS,
                    enter = expandVertically(
                        animationSpec = tween(KanriMotion.DurationNormal, easing = KanriMotion.EaseOut)
                    ) + fadeIn(
                        animationSpec = tween(KanriMotion.DurationNormal, easing = KanriMotion.EaseOut)
                    ),
                    exit = shrinkVertically(
                        animationSpec = tween(KanriMotion.DurationFast, easing = KanriMotion.EaseOut)
                    ) + fadeOut(
                        animationSpec = tween(KanriMotion.DurationFast, easing = KanriMotion.EaseOut)
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        // Grouped Glass Controls
                        SettingsGroup(title = "GLASS") {
                            SettingsRow(
                                title = "Customise glass",
                                subtitle = "Blur depth, tint, border opacity, and corners",
                                icon = Icons.Default.Tune,
                                onClick = onNavigateToGlassCustomizer
                            )
                            SettingsDivider()
                            SettingsSwitchRow(
                                title = "Animate background",
                                subtitle = "Pause motion to save battery",
                                icon = Icons.Default.PlayCircleOutline,
                                checked = isBackgroundAnimationEnabled,
                                onCheckedChange = { themePrefs.isBackgroundAnimationEnabled = it }
                            )
                        }

                        // Grouped Minimal Backdrop List (single clean container, zero redundant buttons)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "BACKGROUNDS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = GoogleSansFlex,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.1.sp,
                                    fontSize = 11.sp
                                ),
                                color = tokens?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp)
                            )

                            val listContent = @Composable {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    val entries = GlassBackgroundType.entries
                                    entries.forEachIndexed { index, shaderType ->
                                        BackdropRowItem(
                                            type = shaderType,
                                            isSelected = activeShader == shaderType,
                                            onSelect = {
                                                haptics.click()
                                                themePrefs.glassBackground = shaderType
                                            }
                                        )
                                        if (index < entries.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                thickness = 0.5.dp,
                                                color = tokens?.borderStart?.copy(alpha = 0.14f)
                                                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                            )
                                        }
                                    }
                                }
                            }

                            if (tokens != null) {
                                KanriGlassCard(
                                    level = GlassLevel.Blur,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listContent()
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        0.8.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listContent()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackdropRowItem(
    type: GlassBackgroundType,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalKanriGlass.current
    val titleColor by animateColorAsState(
        targetValue = if (isSelected) {
            tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface
        } else {
            (tokens?.textPrimary ?: MaterialTheme.colorScheme.onSurface).copy(alpha = 0.86f)
        },
        animationSpec = tween(durationMillis = KanriMotion.DurationFast),
        label = "backdrop_title_color"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = onSelect
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = type.displayName,
                fontFamily = GoogleSansFlex,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.5.sp,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = getShaderDescription(type),
                fontFamily = GoogleSansFlex,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = tokens?.textSecondary ?: MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier.size(22.dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isSelected,
                enter = scaleIn(
                    initialScale = 0.85f,
                    animationSpec = tween(KanriMotion.DurationFast, easing = KanriMotion.EaseDrawer)
                ) + fadeIn(tween(KanriMotion.DurationFast, easing = KanriMotion.EaseDrawer)),
                exit = scaleOut(targetScale = 0.7f, animationSpec = tween(100)) + fadeOut(tween(100))
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}
