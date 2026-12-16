package com.opalfocus.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.AppLanguage
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.InstalledAppInfo
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors

/**
 * Pure OLED Black canvas with subtle ambient Opal aurora glow at the top.
 */
@Composable
fun OpalAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x2A4F8EFF), Color(0x149D7BFF), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.06f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.06f)
            )
        }
        content()
    }
}

/**
 * Frosted dark glass card matching Opal's translucent black aesthetic.
 */
@Composable
fun OpalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = OpalColors.CardBorder,
    containerColor: Color = OpalColors.Surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

/**
 * Signature Opal Pure-White Capsule CTA Button.
 */
@Composable
fun OpalCapsuleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = OpalColors.PrimaryWhite,
    contentColor: Color = OpalColors.PrimaryOnWhite,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = Color(0x33FFFFFF),
            disabledContentColor = Color(0x88FFFFFF)
        ),
        modifier = modifier.height(54.dp),
        content = content
    )
}

@Composable
fun OpalOutlinedCapsuleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = OpalColors.CardBorder,
    content: @Composable RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = OpalColors.GlassFill,
            contentColor = OpalColors.TextPrimary
        ),
        modifier = modifier.height(48.dp),
        content = content
    )
}

@Composable
fun PillBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun LanguagePillSwitcher(
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = OpalColors.SurfaceElevated,
        border = BorderStroke(1.dp, OpalColors.CardBorder)
    ) {
        Row(modifier = Modifier.padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
            AppLanguage.entries.forEach { lang ->
                val selected = lang == current
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) OpalColors.PrimaryWhite else Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelect(lang) }
                ) {
                    Text(
                        text = if (lang == AppLanguage.AR) "عربي" else "EN",
                        color = if (selected) Color.Black else OpalColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OpalGemVisual(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    accentColor: Color = OpalColors.ElectricBlue
) {
    val transition = rememberInfiniteTransition(label = "gem_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gem_scale"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.36f),
                    OpalColors.Amethyst.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = (w / 2f) * pulse
            ),
            radius = (w / 2f) * pulse,
            center = Offset(cx, cy)
        )

        val top = Offset(cx, h * 0.10f)
        val right = Offset(w * 0.84f, h * 0.36f)
        val bottomRight = Offset(w * 0.68f, h * 0.88f)
        val bottomLeft = Offset(w * 0.32f, h * 0.88f)
        val left = Offset(w * 0.16f, h * 0.36f)
        val center = Offset(cx, h * 0.46f)

        val body = Path().apply {
            moveTo(top.x, top.y)
            lineTo(right.x, right.y)
            lineTo(bottomRight.x, bottomRight.y)
            lineTo(bottomLeft.x, bottomLeft.y)
            lineTo(left.x, left.y)
            close()
        }
        drawPath(
            path = body,
            brush = Brush.linearGradient(
                colors = listOf(OpalColors.CyanEmerald, accentColor, OpalColors.Amethyst),
                start = top,
                end = bottomRight
            )
        )

        val topLeftFacet = Path().apply {
            moveTo(top.x, top.y)
            lineTo(left.x, left.y)
            lineTo(center.x, center.y)
            close()
        }
        drawPath(topLeftFacet, color = Color.White.copy(alpha = 0.28f))

        val bottomRightFacet = Path().apply {
            moveTo(center.x, center.y)
            lineTo(right.x, right.y)
            lineTo(bottomRight.x, bottomRight.y)
            close()
        }
        drawPath(bottomRightFacet, color = Color.Black.copy(alpha = 0.24f))
    }
}

@Composable
fun FocusScoreGauge(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 122.dp
) {
    val s = LocalStrings.current
    val clamped = score.coerceIn(0, 100)
    val sweep = (clamped / 100f) * 260f

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = 10.dp.toPx()
            val pad = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = Color(0x1FFFFFFF),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(OpalColors.Amethyst, OpalColors.ElectricBlue, OpalColors.CyanEmerald)
                ),
                startAngle = 140f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped%",
                color = OpalColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = s.focusScoreLabel,
                color = OpalColors.TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DifficultySelector(
    selected: DifficultyLevel,
    onSelect: (DifficultyLevel) -> Unit
) {
    val s = LocalStrings.current
    Column {
        Text(
            text = s.protectionLevel,
            color = OpalColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DifficultyLevel.entries.forEach { level ->
                val isSelected = selected == level
                val (label, accent) = when (level) {
                    DifficultyLevel.NORMAL -> s.diffNormal to OpalColors.PrimaryWhite
                    DifficultyLevel.TIMEOUT -> s.diffTimeout to OpalColors.Amber
                    DifficultyLevel.DEEP_FOCUS -> s.diffDeepFocus to OpalColors.Crimson
                }
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(level) },
                    label = { Text(label, fontSize = 12.sp) },
                    leadingIcon = if (level == DifficultyLevel.DEEP_FOCUS) {
                        { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.20f),
                        selectedLabelColor = accent,
                        selectedLeadingIconColor = accent
                    )
                )
            }
        }
        val hint = when (selected) {
            DifficultyLevel.NORMAL -> s.diffNormalHint
            DifficultyLevel.TIMEOUT -> s.diffTimeoutHint
            DifficultyLevel.DEEP_FOCUS -> s.diffDeepFocusHint
        }
        Spacer(Modifier.height(4.dp))
        Text(text = hint, color = OpalColors.TextMuted, fontSize = 11.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppPickerDialog(
    title: String,
    installedApps: List<InstalledAppInfo>,
    appGroups: List<AppGroup>,
    initialSelected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    val s = LocalStrings.current
    var selected by remember { mutableStateOf(initialSelected) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(installedApps, search) {
        if (search.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = OpalColors.Surface,
            border = BorderStroke(1.dp, OpalColors.CardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = title,
                    color = OpalColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))

                if (appGroups.isNotEmpty()) {
                    Text(s.quickGroupsLabel, color = OpalColors.TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        appGroups.forEach { group ->
                            val allIn = group.packages.isNotEmpty() && group.packages.all { it in selected }
                            FilterChip(
                                selected = allIn,
                                onClick = {
                                    selected = if (allIn) selected - group.packages else selected + group.packages
                                },
                                label = { Text("${group.name} (${group.packages.size})", fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(s.searchAppsPlaceholder) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OpalColors.PrimaryWhite,
                        unfocusedBorderColor = OpalColors.CardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val isChecked = app.packageName in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selected = if (isChecked) selected - app.packageName else selected + app.packageName
                                }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InstalledAppIcon(
                                packageName = app.packageName,
                                fallbackLabel = app.label,
                                size = 40.dp,
                                cornerRadius = 11.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(app.packageName, color = OpalColors.TextMuted, fontSize = 11.sp, maxLines = 1)
                            }
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = {
                                    selected = if (isChecked) selected - app.packageName else selected + app.packageName
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = OpalColors.PrimaryWhite,
                                    checkmarkColor = Color.Black
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.35f)
                    ) {
                        Text(s.cancel, color = OpalColors.TextSecondary)
                    }
                    OpalCapsuleButton(
                        onClick = { onConfirm(selected) },
                        modifier = Modifier
                            .weight(0.65f)
                            .height(46.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${s.save} (${selected.size})", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PinVerifyDialog(
    title: String,
    expectedPin: String,
    onDismiss: () -> Unit,
    onVerified: () -> Unit
) {
    val s = LocalStrings.current
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OpalColors.Surface,
        title = { Text(title, color = OpalColors.TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            input = it
                            error = false
                        }
                    },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    isError = error,
                    singleLine = true
                )
                if (error) {
                    Spacer(Modifier.height(6.dp))
                    Text("Incorrect PIN", color = OpalColors.Crimson, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (input == expectedPin) onVerified() else error = true
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = OpalColors.PrimaryWhite, contentColor = Color.Black)
            ) {
                Text("OK", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel, color = OpalColors.TextSecondary)
            }
        }
    )
}
