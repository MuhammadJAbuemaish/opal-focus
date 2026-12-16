package com.opalfocus.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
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
 * Pure OLED Black canvas with Opal's subtle ambient dark-stone radial glow at top.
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
                    colors = listOf(Color(0x1E9EE8BF), Color(0x0E70B8FF), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.width * 0.78f
                ),
                radius = size.width * 0.78f,
                center = Offset(size.width * 0.5f, size.height * 0.14f)
            )
        }
        content()
    }
}

@Composable
fun OpalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = OpalColors.CardBorder,
    containerColor: Color = OpalColors.Surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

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
        modifier = modifier.height(52.dp),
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
            containerColor = OpalColors.SurfaceElevated,
            contentColor = OpalColors.TextPrimary
        ),
        modifier = modifier.height(46.dp),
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
        color = color.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.38f))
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

/**
 * Circular locked app badge matching Opal's "Blocked apps" rings with padlock overlay.
 */
@Composable
fun LockedAppBadge(
    packageName: String,
    label: String,
    bottomCaption: String,
    ringColor: Color = OpalColors.MintSage,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(74.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A1C1B))
                .border(1.5.dp, ringColor.copy(alpha = 0.75f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            InstalledAppIcon(
                packageName = packageName,
                fallbackLabel = label,
                size = 46.dp,
                cornerRadius = 23.dp
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = OpalColors.TextPrimary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = bottomCaption,
            color = ringColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * 2x2 Category Box grid matching Opal's "Distracting / Always allowed" boxes.
 */
@Composable
fun AppCategoryBox(
    title: String,
    subtitle: String,
    packages: Set<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shown = remember(packages) { packages.take(3) }
    val extra = (packages.size - shown.size).coerceAtLeast(0)

    Column(
        modifier = modifier
            .width(126.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OpalColors.Surface,
            border = BorderStroke(1.dp, OpalColors.CardBorder),
            modifier = Modifier.size(126.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CategorySlotIcon(shown.getOrNull(0))
                    CategorySlotIcon(shown.getOrNull(1))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategorySlotIcon(shown.getOrNull(2))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF232624)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (extra > 0) "+$extra" else "+",
                            color = OpalColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = OpalColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(subtitle, color = OpalColors.TextMuted, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun CategorySlotIcon(pkg: String?) {
    if (pkg != null) {
        InstalledAppIcon(
            packageName = pkg,
            fallbackLabel = pkg.substringAfterLast('.'),
            size = 40.dp,
            cornerRadius = 11.dp
        )
    } else {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xFF1D201E))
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

/**
 * Opal's signature iridescent gemstone resting on a dark obsidian pedestal.
 */
@Composable
fun OpalGemHeroWithPedestal(
    modifier: Modifier = Modifier,
    size: Dp = 156.dp,
    accentColor: Color = OpalColors.MintSage
) {
    val transition = rememberInfiniteTransition(label = "gem_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gem_scale"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h * 0.44f

        // Soft aura behind the stone
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.34f),
                    OpalColors.ElectricBlue.copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = (w * 0.48f) * pulse
            ),
            radius = (w * 0.48f) * pulse,
            center = Offset(cx, cy)
        )

        // Stone pedestal
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF282B2A), Color(0xFF0E100F))
            ),
            topLeft = Offset(w * 0.30f, h * 0.78f),
            size = Size(w * 0.40f, h * 0.14f),
            cornerRadius = CornerRadius(14f, 14f)
        )
        drawOval(
            color = Color(0xFF191C1B),
            topLeft = Offset(w * 0.34f, h * 0.73f),
            size = Size(w * 0.32f, h * 0.08f)
        )

        // Organic faceted Opal gemstone
        val top = Offset(cx, h * 0.12f)
        val topRight = Offset(w * 0.76f, h * 0.28f)
        val midRight = Offset(w * 0.80f, h * 0.56f)
        val bottom = Offset(cx, h * 0.75f)
        val midLeft = Offset(w * 0.22f, h * 0.54f)
        val topLeft = Offset(w * 0.28f, h * 0.26f)
        val core = Offset(cx * 0.96f, h * 0.43f)

        val body = Path().apply {
            moveTo(top.x, top.y)
            lineTo(topRight.x, topRight.y)
            lineTo(midRight.x, midRight.y)
            lineTo(bottom.x, bottom.y)
            lineTo(midLeft.x, midLeft.y)
            lineTo(topLeft.x, topLeft.y)
            close()
        }
        drawPath(
            path = body,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFB8F2D0), Color(0xFF63D2FF), Color(0xFF9F7BFF)),
                start = topLeft,
                end = midRight
            )
        )

        val highlight = Path().apply {
            moveTo(top.x, top.y)
            lineTo(topLeft.x, topLeft.y)
            lineTo(core.x, core.y)
            close()
        }
        drawPath(highlight, color = Color.White.copy(alpha = 0.36f))

        val warmIridescence = Path().apply {
            moveTo(core.x, core.y)
            lineTo(topRight.x, topRight.y)
            lineTo(midRight.x, midRight.y)
            close()
        }
        drawPath(warmIridescence, color = Color(0x44FFE082))

        val shadow = Path().apply {
            moveTo(core.x, core.y)
            lineTo(midRight.x, midRight.y)
            lineTo(bottom.x, bottom.y)
            lineTo(midLeft.x, midLeft.y)
            close()
        }
        drawPath(shadow, color = Color.Black.copy(alpha = 0.18f))
    }
}

@Composable
fun OpalGemVisual(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    accentColor: Color = OpalColors.MintSage
) = OpalGemHeroWithPedestal(modifier = modifier, size = size, accentColor = accentColor)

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
    val installedPackageSet = remember(installedApps) {
        installedApps.map { it.packageName }.toSet()
    }
    var selected by remember(initialSelected, installedPackageSet) {
        mutableStateOf(
            if (installedPackageSet.isEmpty()) initialSelected
            else initialSelected.intersect(installedPackageSet)
        )
    }
    var search by remember { mutableStateOf("") }

    val filtered = remember(installedApps, search, selected) {
        val matching = if (search.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
        matching.sortedByDescending { it.packageName in selected }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = OpalColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (selected.isNotEmpty()) {
                        TextButton(onClick = { selected = emptySet() }) {
                            Text(
                                text = if (s.isArabic) "مسح الكل" else "Clear",
                                color = OpalColors.Crimson,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                if (appGroups.isNotEmpty()) {
                    Text(s.quickGroupsLabel, color = OpalColors.TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        appGroups.forEach { group ->
                            val availableInGroup = remember(group.packages, installedPackageSet) {
                                if (installedPackageSet.isEmpty()) group.packages
                                else group.packages.intersect(installedPackageSet)
                            }
                            if (availableInGroup.isNotEmpty()) {
                                val allIn = availableInGroup.all { it in selected }
                                FilterChip(
                                    selected = allIn,
                                    onClick = {
                                        selected = if (allIn) selected - availableInGroup else selected + availableInGroup
                                    },
                                    label = { Text("${group.name} (${availableInGroup.size})", fontSize = 11.sp) }
                                )
                            }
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
                        focusedBorderColor = OpalColors.MintSage,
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
                                    checkedColor = OpalColors.MintSage,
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
