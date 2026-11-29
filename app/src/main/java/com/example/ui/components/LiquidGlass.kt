package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class LiquidNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun LiquidGlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    tintStrength: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f

    val baseFill = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF252D38).copy(alpha = 0.78f * tintStrength),
                Color(0xFF151B23).copy(alpha = 0.86f * tintStrength),
                Color(0xFF0E131A).copy(alpha = 0.90f * tintStrength)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF).copy(alpha = 0.86f * tintStrength),
                Color(0xFFF2F6FA).copy(alpha = 0.80f * tintStrength),
                Color(0xFFE6EDF5).copy(alpha = 0.84f * tintStrength)
            )
        )
    }

    val specularBorder = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.36f),
                colorScheme.secondary.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f),
                colorScheme.primary.copy(alpha = 0.18f)
            ),
            start = Offset(0f, 0f),
            end = Offset(700f, 350f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                colorScheme.secondary.copy(alpha = 0.22f),
                Color.Black.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.75f)
            ),
            start = Offset(0f, 0f),
            end = Offset(700f, 350f)
        )
    }

    val topSheenColor = if (isDark) {
        Color.White.copy(alpha = 0.13f)
    } else {
        Color.White.copy(alpha = 0.65f)
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (isDark) 18.dp else 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f),
                spotColor = colorScheme.secondary.copy(alpha = if (isDark) 0.22f else 0.12f)
            )
            .clip(shape)
            .background(baseFill)
            .drawBehind {
                // Subtle top specular refraction arc
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topSheenColor, Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.45f
                    ),
                    topLeft = Offset(2f, 2f),
                    size = Size(size.width - 4f, size.height * 0.48f),
                    cornerRadius = CornerRadius(64f, 64f)
                )
            }
            .border(width = 1.dp, brush = specularBorder, shape = shape),
        content = content
    )
}

@Composable
fun LiquidGlassBottomNavBar(
    items: List<LiquidNavItem>,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val selectedIndex = items.indexOfFirst { it.selected }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassContainer(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .height(68.dp),
            shape = RoundedCornerShape(34.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
            ) {
                val count = items.size.coerceAtLeast(1)
                val tabWidth = maxWidth / count
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "liquidPillOffset"
                )

                val activeCapsuleBrush = if (isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = 0.34f),
                            colorScheme.secondary.copy(alpha = 0.20f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.96f),
                            colorScheme.primaryContainer.copy(alpha = 0.85f)
                        )
                    )
                }

                val activeCapsuleBorder = if (isDark) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.48f),
                            colorScheme.primary.copy(alpha = 0.55f),
                            colorScheme.secondary.copy(alpha = 0.35f)
                        )
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White,
                            colorScheme.primary.copy(alpha = 0.32f)
                        )
                    )
                }

                // Sliding Liquid Glass Lens Pill
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(activeCapsuleBrush)
                        .drawBehind {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isDark) 0.22f else 0.85f),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.55f
                                ),
                                cornerRadius = CornerRadius(56f, 56f)
                            )
                        }
                        .border(1.dp, activeCapsuleBorder, RoundedCornerShape(28.dp))
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val iconTint by animateColorAsState(
                            targetValue = if (item.selected) {
                                if (isDark) colorScheme.primary else colorScheme.primary
                            } else {
                                colorScheme.onSurfaceVariant
                            },
                            label = "navIconTint"
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (item.selected) {
                                colorScheme.onSurface
                            } else {
                                colorScheme.onSurfaceVariant
                            },
                            label = "navLabelColor"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (item.selected) 1.08f else 0.96f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                            label = "navIconScale"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true),
                                    role = Role.Tab,
                                    onClick = item.onClick
                                )
                                .testTag(item.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(21.dp)
                                    .scale(iconScale)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidGlassNavRail(
    items: List<LiquidNavItem>,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f

    Box(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassContainer(
            modifier = Modifier.width(82.dp),
            shape = RoundedCornerShape(32.dp)
        ) {
            Column(
                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items.forEach { item ->
                    val activeBrush = if (item.selected) {
                        Brush.verticalGradient(
                            colors = listOf(
                                colorScheme.primary.copy(alpha = if (isDark) 0.34f else 0.20f),
                                colorScheme.secondary.copy(alpha = if (isDark) 0.18f else 0.12f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                    val borderBrush = if (item.selected) {
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.42f else 0.90f),
                                colorScheme.primary.copy(alpha = 0.45f)
                            )
                        )
                    } else {
                        Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(activeBrush)
                            .border(1.dp, borderBrush, RoundedCornerShape(22.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                role = Role.Tab,
                                onClick = item.onClick
                            )
                            .padding(vertical = 8.dp)
                            .testTag(item.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = if (item.selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (item.selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidGlassTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f

    val shape = RoundedCornerShape(50)
    val fillBrush = if (selected) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    colorScheme.secondary.copy(alpha = 0.34f),
                    colorScheme.primary.copy(alpha = 0.22f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    colorScheme.secondaryContainer.copy(alpha = 0.92f)
                )
            )
        }
    } else {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF232A35).copy(alpha = 0.62f),
                    Color(0xFF161B22).copy(alpha = 0.72f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.75f),
                    Color(0xFFEAF0F6).copy(alpha = 0.65f)
                )
            )
        }
    }

    val borderBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.50f else 0.98f),
                colorScheme.secondary.copy(alpha = 0.55f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.16f else 0.85f),
                colorScheme.outline.copy(alpha = 0.45f)
            )
        )
    }

    val textColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
        label = "chipTextColor"
    )

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .shadow(
                elevation = if (selected) 6.dp else 1.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = if (selected) colorScheme.secondary.copy(alpha = 0.25f) else Color.Transparent
            )
            .clip(shape)
            .background(fillBrush)
            .drawBehind {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (selected) (if (isDark) 0.20f else 0.75f) else 0.08f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.55f
                    ),
                    cornerRadius = CornerRadius(100f, 100f)
                )
            }
            .border(1.dp, borderBrush, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (selected) colorScheme.secondary else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun <T> LiquidGlassSegmentedTabs(
    options: List<T>,
    selectedOption: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagFor: (T) -> String = { "" }
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)

    LiquidGlassContainer(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(25.dp),
        tintStrength = 0.92f
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val count = options.size.coerceAtLeast(1)
            val segmentWidth = maxWidth / count
            val indicatorOffset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
                label = "segmentOffset"
            )

            val lensBrush = if (isDark) {
                Brush.verticalGradient(
                    colors = listOf(
                        colorScheme.secondary.copy(alpha = 0.36f),
                        colorScheme.primary.copy(alpha = 0.24f)
                    )
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.98f),
                        colorScheme.secondaryContainer.copy(alpha = 0.85f)
                    )
                )
            }

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(21.dp))
                    .background(lensBrush)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.45f else 1f),
                                colorScheme.secondary.copy(alpha = 0.45f)
                            )
                        ),
                        shape = RoundedCornerShape(21.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                options.forEach { option ->
                    val isSelected = option == selectedOption
                    val tag = testTagFor(option)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(21.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                role = Role.Tab,
                                onClick = { onSelect(option) }
                            )
                            .let { base -> if (tag.isNotBlank()) base.testTag(tag) else base },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
