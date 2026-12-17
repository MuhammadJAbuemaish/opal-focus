package com.opalfocus.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.opalfocus.app.R
import com.opalfocus.app.domain.engine.DomainMatcher
import com.opalfocus.app.domain.engine.MilestoneCategory
import com.opalfocus.app.domain.engine.PinSecurity
import com.opalfocus.app.domain.model.AppGroup
import com.opalfocus.app.domain.model.AppLanguage
import com.opalfocus.app.domain.model.DifficultyLevel
import com.opalfocus.app.domain.model.InstalledAppInfo
import com.opalfocus.app.service.PermissionHelper
import com.opalfocus.app.ui.theme.LocalOpalThemePalette
import com.opalfocus.app.ui.theme.LocalStrings
import com.opalfocus.app.ui.theme.OpalColors
import com.opalfocus.app.ui.theme.OpalFocusTheme

/**
 * Pure OLED Black (#000000) canvas with soft top green-teal glow (#1B3A2D ~40% alpha fading out by ~25% height).
 */
@Composable
fun OpalAuroraBackground(
    modifier: Modifier = Modifier,
    showTopGlow: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val themePalette = LocalOpalThemePalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (showTopGlow) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val topGlow = Brush.radialGradient(
                            colors = listOf(
                                themePalette.topGlow.copy(alpha = 0.46f),
                                themePalette.topGlow.copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.04f),
                            radius = size.width * 0.92f
                        )
                        onDrawBehind {
                            drawCircle(
                                brush = topGlow,
                                radius = size.width * 0.92f,
                                center = Offset(size.width * 0.5f, size.height * 0.04f)
                            )
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            content()
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    borderColor: Color = Color.White.copy(alpha = 0.07f),
    containerColor: Color = Color(0xFF121212),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            content = content
        )
    }
}

@Composable
fun OpalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = OpalColors.CardBorder,
    containerColor: Color = OpalColors.Surface,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 28.dp,
        borderColor = borderColor,
        containerColor = containerColor,
        content = content
    )
}

@Composable
fun OpalCircleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    fillColor: Color = OpalColors.CircleBtnFill,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        shape = CircleShape,
        color = fillColor,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, content = content)
    }
}

/**
 * High-contrast OLED Switch clearly visible in BOTH ON and OFF states across all dark surfaces.
 */
@Composable
fun OpalSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedTrackColor: Color = OpalColors.MintSage,
    checkedThumbColor: Color = Color.Black
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = checkedThumbColor,
            checkedTrackColor = checkedTrackColor,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color(0xFFE5E5EA),
            uncheckedTrackColor = Color(0xFF2C2C2E),
            uncheckedBorderColor = Color.White.copy(alpha = 0.36f),
            disabledCheckedThumbColor = Color(0xFF1C1C1E),
            disabledCheckedTrackColor = checkedTrackColor.copy(alpha = 0.45f),
            disabledUncheckedThumbColor = Color(0xFF8E8E93),
            disabledUncheckedTrackColor = Color(0xFF1C1C1E),
            disabledUncheckedBorderColor = Color.White.copy(alpha = 0.16f)
        )
    )
}

/**
 * Smooth, glitch-free rounded progress bar (zero Material3 stop-indicator dots, NaN-guarded).
 */
@Composable
fun OpalThinProgressBar(
    progress: Float,
    fillColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp
) {
    val safeTarget = if (progress.isNaN() || progress.isInfinite()) 0f else progress.coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = safeTarget,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "opalThinProgress"
    )
    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
    ) {
        if (animatedFill > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedFill)
                    .clip(CircleShape)
                    .background(fillColor)
            )
        }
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
    ringColor: Color = Color(0xFFC4D9AE),
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(78.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A1C1B))
                .border(1.5.dp, ringColor.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            InstalledAppIcon(
                packageName = packageName,
                fallbackLabel = label,
                size = 52.dp,
                cornerRadius = 26.dp
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = label,
            color = OpalColors.TextPrimary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = bottomCaption,
            color = ringColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Circular locked website badge matching Opal's "Blocked websites" row:
 * dark muted circular medallion with mint ring, centered padlock, bottom-right green globe badge,
 * domain label, and "Unblock" caption.
 */
@Composable
fun LockedDomainBadge(
    domain: String,
    bottomCaption: String,
    variantIndex: Int = 0,
    ringColor: Color = Color(0xFFC4D9AE),
    onClick: (() -> Unit)? = null
) {
    val fillTones = listOf(
        Color(0xFF282217),
        Color(0xFF162426),
        Color(0xFF251A2B),
        Color(0xFF252417)
    )
    val orbFill = fillTones[variantIndex.mod(fillTones.size)]
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(82.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) {
        Box(modifier = Modifier.size(68.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(orbFill)
                    .border(1.5.dp, ringColor.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0E100F))
                    .border(1.5.dp, ringColor.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = OpalColors.MintSage,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = domain,
            color = OpalColors.TextPrimary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = bottomCaption,
            color = ringColor,
            fontSize = 12.sp,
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
            .width(172.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(34.dp),
            color = OpalColors.Surface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f)),
            modifier = Modifier.size(172.dp)
        ) {
            if (shown.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(OpalColors.CardSurfaceGradient))
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0x1AFFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            color = OpalColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(OpalColors.CardSurfaceGradient))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CategorySlotIcon(shown.getOrNull(0))
                        if (shown.size >= 2) {
                            CategorySlotIcon(shown[1])
                        } else {
                            CategoryPlusPill(extra = 0)
                        }
                    }
                    if (shown.size >= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (shown.size >= 3) {
                                CategorySlotIcon(shown[2])
                                CategoryPlusPill(extra = extra)
                            } else {
                                CategoryPlusPill(extra = 0)
                                Spacer(Modifier.size(56.dp))
                            }
                        }
                    } else {
                        Spacer(Modifier.size(56.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            color = OpalColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(subtitle, color = OpalColors.TextSecondary, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun CategoryPlusPill(extra: Int) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color(0xFF232524)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (extra > 0) "+$extra" else "+",
            color = OpalColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CategorySlotIcon(pkg: String?) {
    if (pkg != null) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            InstalledAppIcon(
                packageName = pkg,
                fallbackLabel = pkg.substringAfterLast('.'),
                size = 56.dp,
                cornerRadius = 28.dp
            )
        }
    }
}

/**
 * Prominent Google Play Accessibility API Disclosure Dialog shown prior to Accessibility Settings.
 */
@Composable
fun AccessibilityDisclosureDialog(
    isArabic: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = OpalColors.SheetSurface,
        title = {
            Text(
                text = if (isArabic) "إفصاح خدمة إمكانية الوصول (Accessibility)" else "Accessibility Service Disclosure",
                color = OpalColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = if (isArabic) {
                    "يستخدم تطبيق Focus Flow واجهة برمجة AccessibilityService للكشف عن التطبيقات المفتوحة وعنوان الموقع الظاهر في شريط المتصفح فقط لتطبيق قواعد الحظر التي أنشأتها على جهازك.\n\nتتم جميع عمليات المطابقة محلياً بالكامل؛ لا يتم جمع أو تخزين أو إرسال أي روابط أو بيانات استخدام خارج هاتفك."
                } else {
                    "Focus Flow uses Android's AccessibilityService API to detect foreground app switches and the visible browser URL bar strictly to enforce the app & website blocking rules you configure.\n\nAll matching runs 100% on-device. Focus Flow never stores, logs, or transmits visited URLs or browsing history off your phone."
                },
                color = OpalColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onAccept) {
                Text(
                    text = if (isArabic) "أوافق ومتابعة" else "I Agree & Continue",
                    color = OpalColors.MintSage,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline) {
                Text(
                    text = if (isArabic) "ليس الآن" else "Decline",
                    color = OpalColors.TextSecondary
                )
            }
        }
    )
}

/**
 * Clean 2-step guided Accessibility & Battery-Safe Unlock bottom sheet for Android 13+ / MIUI / Samsung.
 * Eliminates hunting through menus & reassures users that No Restrictions causes 0 extra battery drain.
 */
@Composable
fun AccessibilityGuidedSetupSheet(
    isArabic: Boolean,
    accessibilityGranted: Boolean,
    batteryUnrestricted: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isXiaomi = remember { PermissionHelper.isXiaomiOrMiui() }

    OpalSafeBottomSheet(onBackPressed = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OpalCircleIconButton(onClick = onDismiss, size = 40.dp) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = OpalColors.TextPrimary, modifier = Modifier.size(18.dp))
                }
                PillBadge(
                    text = if (accessibilityGranted) {
                        if (isArabic) "مفعل بنجاح" else "Shield Active"
                    } else {
                        if (isArabic) "خطوتان سريعتان" else "2 Quick Steps"
                    },
                    color = if (accessibilityGranted) OpalColors.MintSage else OpalColors.Amber
                )
            }

            Text(
                text = if (isArabic) "تفعيل درع إمكانية الوصول بسهولة" else "Easy Accessibility Unlock",
                color = OpalColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            // Step 1: Android 13+ Restricted Settings + Battery No Restrictions
            GlassCard(cornerRadius = 22.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "1. السماح بالإعدادات + البطارية (بدون سحب)" else "1. Allow Restricted & No Battery Kill",
                        color = OpalColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (batteryUnrestricted) {
                        PillBadge(text = if (isArabic) "جاهز" else "OK", color = OpalColors.MintSage)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) {
                        "إذا ظهر لك الزر باهتاً: افتح معلومات التطبيق واضغط (⋮) فوق على اليمين ← السماح بالإعدادات المقيدة، واضبط البطارية على (بلا قيود) حتى لا يقتل النظام المحرك."
                    } else {
                        "If Accessibility is greyed out: tap App Info below -> 3 dots (⋮) -> Allow restricted settings, and set Battery to No restrictions so MIUI/Samsung never kills the blocker."
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OpalOutlinedCapsuleButton(
                        onClick = { PermissionHelper.openAppInfoSettings(context) },
                        borderColor = OpalColors.Amber.copy(alpha = 0.55f),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isArabic) "معلومات التطبيق (⋮)" else "App Info (⋮)",
                            color = OpalColors.Amber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    if (!batteryUnrestricted || isXiaomi) {
                        OpalOutlinedCapsuleButton(
                            onClick = {
                                if (isXiaomi) PermissionHelper.openMiuiBatteryNoRestrictions(context)
                                else PermissionHelper.requestIgnoreBatteryOptimizations(context)
                            },
                            borderColor = OpalColors.MintSage.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isArabic) "البطارية: بلا قيود" else "Battery: No Restrict",
                                color = OpalColors.MintSage,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Step 2: Open Accessibility highlighted directly to Focus Flow
            GlassCard(cornerRadius = 22.dp) {
                Text(
                    text = if (isArabic) "2. شغّل Focus Flow من قائمة إمكانية الوصول" else "2. Turn ON Focus Flow in Accessibility",
                    color = OpalColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) {
                        "اضغط الزر بالأسفل ← التطبيقات التي تم تنزيلها ← Focus Flow ← تشغيل."
                    } else {
                        "Tap below -> Downloaded apps -> Focus Flow Blocking Engine -> Toggle ON."
                    },
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(10.dp))
                OpalCapsuleButton(
                    onClick = { PermissionHelper.openAccessibilitySettings(context) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isArabic) "فتح إمكانية الوصول الآن" else "Open Accessibility Settings",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Battery reassurance banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OpalColors.MintPillBg.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, OpalColors.MintSage.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isArabic) {
                        "تطمين البطارية: خيار «بلا قيود» لا يستهلك أي طاقة إضافية لأن التطبيق يعمل بالأحداث الفورية فقط ويتوقف تماماً عند إطفاء الشاشة."
                    } else {
                        "Battery Safe: \"No restrictions\" uses 0 extra polling battery — Focus Flow only wakes on app/browser window changes and sleeps when your screen is off."
                    },
                    color = OpalColors.MintSage,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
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
    accentColor: Color = OpalColors.ElectricBlue,
    useMilestoneCrystal: Boolean = false,
    gemStage: Int = 1
) {
    val transition = rememberInfiniteTransition(label = "gem_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gem_scale"
    )

    if (useMilestoneCrystal) {
        val growthScale = (0.88f + gemStage.coerceIn(0, 6) * 0.025f).coerceAtMost(1.03f)
        val resId = if (gemStage > 0) R.drawable.milestone_unlocked_opal else R.drawable.milestone_locked_1
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = (this.size.width * 0.50f) * pulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF67E8F9).copy(alpha = if (gemStage > 0) 0.28f else 0.12f),
                            OpalColors.MintSage.copy(alpha = if (gemStage > 0) 0.20f else 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
            }
            Image(
                painter = painterResource(id = resId),
                contentDescription = "Focus Crystal",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val breathe = 0.97f + (pulse - 0.92f) * 0.22f
                        scaleX = growthScale * breathe
                        scaleY = growthScale * breathe
                    }
                    .clip(CircleShape)
            )
        }
        return
    }

    val orbSize = size * 0.78f
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h * 0.44f

            // Soft luminous aura behind the Focus Flow emblem
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF67E8F9).copy(alpha = 0.28f),
                        accentColor.copy(alpha = 0.22f),
                        Color(0xFF818CF8).copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = (w * 0.49f) * pulse
                ),
                radius = (w * 0.49f) * pulse,
                center = Offset(cx, cy)
            )

            // Obsidian stone pedestal base beneath emblem
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF282D37), Color(0xFF0B0E14))
                ),
                topLeft = Offset(w * 0.29f, h * 0.80f),
                size = Size(w * 0.42f, h * 0.13f),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawOval(
                color = Color(0xFF151A24),
                topLeft = Offset(w * 0.34f, h * 0.76f),
                size = Size(w * 0.32f, h * 0.07f)
            )
        }

        // Expressive Focus Flow 3D Emblem (matches outer launcher icon inside & out)
        Box(
            modifier = Modifier
                .padding(bottom = size * 0.12f)
                .size(orbSize)
                .graphicsLayer {
                    val s = 0.98f + (pulse - 0.90f) * 0.18f
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .border(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0x88E2E8F0),
                            Color(0x6667E8F9),
                            Color(0x55818CF8),
                            Color(0x44FDE68A)
                        )
                    ),
                    shape = CircleShape
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_focus_flow_launcher),
                contentDescription = "Focus Flow Icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.16f)
            )
        }
    }
}

@Composable
fun OpalMilestoneStoneArtwork(
    unlocked: Boolean,
    category: MilestoneCategory,
    variantIndex: Int,
    size: Dp = 80.dp,
    highlighted: Boolean = false
) {
    val resId = when {
        unlocked && category == MilestoneCategory.DAY_STREAK -> R.drawable.milestone_unlocked_amber
        unlocked -> R.drawable.milestone_unlocked_opal
        variantIndex % 3 == 1 -> R.drawable.milestone_locked_2
        variantIndex % 3 == 2 -> R.drawable.milestone_locked_3
        else -> R.drawable.milestone_locked_1
    }

    val auraScale by rememberInfiniteTransition(label = "stoneAura").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "stoneAuraScale"
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (unlocked || highlighted) {
            val auraCol = when {
                unlocked && category == MilestoneCategory.DAY_STREAK -> OpalColors.Amber.copy(alpha = 0.24f)
                unlocked -> Color(0xFF67E8F9).copy(alpha = 0.24f)
                else -> OpalColors.MintSage.copy(alpha = 0.11f)
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(auraCol, Color.Transparent),
                        center = center,
                        radius = (this.size.width * 0.48f) * auraScale
                    ),
                    radius = (this.size.width * 0.48f) * auraScale,
                    center = center
                )
            }
        }
        Image(
            painter = painterResource(id = resId),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .alpha(if (unlocked) 1f else if (highlighted) 0.96f else 0.88f)
        )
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
            modifier = Modifier.fillMaxWidth(),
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
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) accent.copy(alpha = 0.18f) else Color(0xFF181B1A),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) accent.copy(alpha = 0.65f) else OpalColors.CardBorder
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(level) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (level == DifficultyLevel.DEEP_FOCUS) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (isSelected) accent else OpalColors.TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = label,
                            color = if (isSelected) accent else OpalColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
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

@Composable
fun OpalRoundedCheckbox(
    checked: Boolean,
    checkedColor: Color = OpalColors.PrimaryWhite,
    onToggle: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (checked) checkedColor else Color.Transparent)
            .border(
                width = 1.6.dp,
                color = if (checked) checkedColor else Color(0xFFD1D5DB),
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

fun formatUsageTodayLabel(minutes: Int, isArabic: Boolean): String {
    if (minutes <= 0) {
        return if (isArabic) "0 د اليوم" else "0m today"
    }
    val h = minutes / 60
    val m = minutes % 60
    return if (isArabic) {
        when {
            h > 0 && m > 0 -> "${h}س ${m}د اليوم"
            h > 0 -> "${h}س اليوم"
            else -> "${m}د اليوم"
        }
    } else {
        when {
            h > 0 && m > 0 -> "${h}h ${m}m today"
            h > 0 -> "${h}h today"
            else -> "${m}m today"
        }
    }
}

@Composable
fun OpalAppPickerRow(
    app: InstalledAppInfo,
    isChecked: Boolean,
    isArabic: Boolean,
    checkColor: Color = OpalColors.PrimaryWhite,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InstalledAppIcon(
            packageName = app.packageName,
            fallbackLabel = app.label,
            size = 42.dp,
            cornerRadius = 21.dp
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                color = OpalColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatUsageTodayLabel(app.todayUsageMinutes, isArabic),
                color = OpalColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
        OpalRoundedCheckbox(
            checked = isChecked,
            checkedColor = checkColor,
            onToggle = onToggle
        )
    }
}

@Composable
fun OpalSafeBottomSheet(
    onBackPressed: () -> Unit,
    fillHeightFraction: Float? = null,
    topCornerRadius: Dp = 34.dp,
    topGlowColor: Color = OpalColors.TopGlowTeal,
    scrimAlpha: Float = 0.75f,
    content: @Composable ColumnScope.() -> Unit
) {
    val enterAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
        )
    }

    Dialog(
        onDismissRequest = onBackPressed,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(dialogWindow) {
            dialogWindow?.let { win ->
                WindowCompat.setDecorFitsSystemWindows(win, false)
                @Suppress("DEPRECATION")
                win.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                win.navigationBarColor = android.graphics.Color.TRANSPARENT
            }
        }

        val progress = enterAnim.value
        val sheetShape = RoundedCornerShape(topStart = topCornerRadius, topEnd = topCornerRadius)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha * progress))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* Ignore accidental outside taps cleanly without hanging touches */ }
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = sheetShape,
                color = Color(0xFF141414),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        0.00f to Color(0x52809A86),
                        0.12f to Color(0x204F6355),
                        0.32f to Color.Transparent
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .let {
                        if (fillHeightFraction != null) it.fillMaxHeight(fillHeightFraction)
                        else it.heightIn(max = 760.dp)
                    }
                    .graphicsLayer {
                        translationY = (1f - progress) * 320f
                        alpha = 0.40f + 0.60f * progress
                        val s = 0.96f + 0.04f * progress
                        scaleX = s
                        scaleY = s
                    }
                    .shadow(
                        elevation = 26.dp,
                        shape = sheetShape,
                        ambientColor = Color(0xFF496250),
                        spotColor = Color(0xFF496250)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF141414))
                        .drawWithCache {
                            val topGlowCenter = Offset(size.width * 0.5f, -size.height * 0.02f)
                            val glowRadius = (size.width * 0.88f).coerceAtLeast(size.height * 0.36f)
                            val radial = Brush.radialGradient(
                                0.00f to Color(0xEE3C4A41),
                                0.12f to Color(0xCC354339),
                                0.24f to Color(0xA32C3731),
                                0.38f to Color(0x75222824),
                                0.52f to Color(0x471B1E1C),
                                0.68f to Color(0x24171817),
                                0.84f to Color(0x0A141514),
                                1.00f to Color.Transparent,
                                center = topGlowCenter,
                                radius = glowRadius
                            )
                            val verticalWash = Brush.verticalGradient(
                                0.00f to Color(0x3D39473D),
                                0.12f to Color(0x242B362E),
                                0.26f to Color(0x0F1F2520),
                                0.42f to Color.Transparent,
                                startY = 0f,
                                endY = (size.height * 0.52f).coerceAtLeast(220f)
                            )
                            onDrawBehind {
                                drawRect(brush = verticalWash)
                                drawRect(brush = radial)
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                        content = content
                    )
                }
            }
        }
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
    onConfirm: (Set<String>) -> Unit,
    initialDomains: Set<String> = emptySet(),
    onConfirmWithDomains: ((Set<String>, Set<String>) -> Unit)? = null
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
    var domains by remember(initialDomains) { mutableStateOf(initialDomains) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Apps, 1 = Websites
    var search by remember { mutableStateOf("") }
    var domainInput by remember { mutableStateOf("") }
    var domainError by remember { mutableStateOf(false) }

    fun addDomainInput() {
        val parts = domainInput.split(',', ' ', '\n').mapNotNull { DomainMatcher.normalizeHost(it) }
        if (parts.isEmpty()) {
            domainError = domainInput.isNotBlank()
            return
        }
        domains = domains + parts
        domainInput = ""
        domainError = false
    }

    val filtered = remember(installedApps, search, selected) {
        val matching = if (search.isBlank()) installedApps
        else installedApps.filter {
            it.label.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
        matching.sortedWith(
            compareByDescending<InstalledAppInfo> { it.packageName in selected }
                .thenByDescending { it.todayUsageMinutes }
                .thenBy { it.label.lowercase() }
        )
    }

    OpalSafeBottomSheet(
        onBackPressed = onDismiss,
        fillHeightFraction = 0.92f
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0x44FFFFFF))
            )
            Spacer(Modifier.height(10.dp))

            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF232624),
                    modifier = Modifier
                        .size(38.dp)
                        .align(Alignment.CenterStart)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = s.cancel,
                            tint = OpalColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    color = OpalColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp)
                )
                if (selected.isNotEmpty() || domains.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            selected = emptySet()
                            domains = emptySet()
                        },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Text(
                            text = if (s.isArabic) "مسح" else "Clear",
                            color = OpalColors.Crimson,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (onConfirmWithDomains != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        0 to (if (s.isArabic) "التطبيقات (${selected.size})" else "Apps (${selected.size})"),
                        1 to (if (s.isArabic) "المواقع (${domains.size})" else "Websites (${domains.size})")
                    ).forEach { (tabIdx, tabLabel) ->
                        val isTab = activeTab == tabIdx
                        Surface(
                            shape = CircleShape,
                            color = if (isTab) OpalColors.MintPillBg else Color(0xFF171A19),
                            border = BorderStroke(1.dp, if (isTab) OpalColors.MintSage.copy(alpha = 0.55f) else OpalColors.CardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { activeTab = tabIdx }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tabLabel,
                                    color = if (isTab) OpalColors.MintSage else OpalColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (activeTab == 0) {
                if (appGroups.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                    label = { Text("${group.name} (${availableInGroup.size})", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = OpalColors.MintPillBg,
                                        selectedLabelColor = OpalColors.MintSage
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text(
                            text = if (s.isArabic) "بحث" else "Search",
                            color = OpalColors.TextSecondary,
                            fontSize = 15.sp
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = OpalColors.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF191C1B),
                        unfocusedContainerColor = Color(0xFF161918),
                        focusedBorderColor = Color(0x38FFFFFF),
                        unfocusedBorderColor = OpalColors.CardBorder,
                        focusedTextColor = OpalColors.TextPrimary,
                        unfocusedTextColor = OpalColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF141716),
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filtered, key = { it.packageName }) { app ->
                            val isChecked = app.packageName in selected
                            OpalAppPickerRow(
                                app = app,
                                isChecked = isChecked,
                                isArabic = s.isArabic,
                                checkColor = OpalColors.PrimaryWhite,
                                onToggle = {
                                    selected = if (isChecked) selected - app.packageName else selected + app.packageName
                                }
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = {
                            domainInput = it
                            domainError = false
                        },
                        placeholder = {
                            Text(
                                text = if (s.isArabic) "أدخل النطاق مثل: youtube.com" else "Add domain e.g. youtube.com",
                                color = OpalColors.TextSecondary,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Language, contentDescription = null, tint = OpalColors.MintSage, modifier = Modifier.size(18.dp))
                        },
                        isError = domainError,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { addDomainInput() }),
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF191C1B),
                            unfocusedContainerColor = Color(0xFF161918),
                            focusedBorderColor = OpalColors.MintSage.copy(alpha = 0.55f),
                            unfocusedBorderColor = OpalColors.CardBorder,
                            focusedTextColor = OpalColors.TextPrimary,
                            unfocusedTextColor = OpalColors.TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OpalCapsuleButton(
                        onClick = { addDomainInput() },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (s.isArabic) "إضافة" else "Add", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (domainError) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (s.isArabic) "أدخل رابطاً أو نطاقاً صحيحاً مثل instagram.com" else "Enter a valid domain like instagram.com",
                        color = OpalColors.RoseBright,
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF141716),
                    border = BorderStroke(1.dp, OpalColors.CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                ) {
                    if (domains.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (s.isArabic) "أضف أي موقع (مثل google.com) ليتم حجبه فور فتحه" else "Add any domain (e.g. google.com) to block it in all supported browsers",
                                color = OpalColors.TextMuted,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            domains.sorted().forEach { dom ->
                                FilterChip(
                                    selected = true,
                                    onClick = { domains = domains - dom },
                                    label = { Text(dom, fontSize = 13.sp) },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = OpalColors.MintPillBg,
                                        selectedLabelColor = OpalColors.MintSage
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            val totalChosen = selected.size + domains.size
            val ctaText = if (s.isArabic) {
                if (totalChosen > 0) "إضافة ($totalChosen)" else "إضافة"
            } else {
                if (totalChosen > 0) "Add ($totalChosen)" else "Add"
            }
            OpalCapsuleButton(
                onClick = {
                    val committedDomains = if (domainInput.isNotBlank()) {
                        domains + domainInput.split(',', ' ', '\n').mapNotNull { DomainMatcher.normalizeHost(it) }
                    } else domains
                    if (onConfirmWithDomains != null) {
                        onConfirmWithDomains(selected, committedDomains)
                    } else {
                        onConfirm(selected)
                    }
                },
                enabled = true,
                containerColor = if (totalChosen > 0) OpalColors.PrimaryWhite else Color(0xFF6B6D70),
                contentColor = Color.Black,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = ctaText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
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
        title = { Text(title, color = OpalColors.TextPrimary, fontWeight = FontWeight.Bold) },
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
                    label = { Text(if (s.isArabic) "أدخل رمز PIN" else "Enter PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = error,
                    singleLine = true
                )
                if (error) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (s.isArabic) "رمز PIN غير صحيح" else "Incorrect PIN",
                        color = OpalColors.Crimson,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (PinSecurity.verifyPin(input, expectedPin)) onVerified() else error = true
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = OpalColors.PrimaryWhite, contentColor = Color.Black)
            ) {
                Text(if (s.isArabic) "تأكيد" else "Verify", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel, color = OpalColors.TextSecondary)
            }
        }
    )
}

/**
 * Opal's partially-filled countdown progress pill ("6h 9m left", "Starts in 2h", "Paused").
 * The left-to-right translucent mint fill animates smoothly to reflect remaining/elapsed ratio.
 */
@Composable
fun OpalProgressCountdownPill(
    text: String,
    progress: Float,
    isActive: Boolean,
    accentColor: Color = OpalColors.MintSage,
    modifier: Modifier = Modifier
) {
    val clamped = if (progress.isNaN() || progress.isInfinite()) 0f else progress.coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = if (isActive) clamped.coerceAtLeast(0.18f) else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "countdownPillFill"
    )
    val containerColor = if (isActive) OpalColors.RulePillActiveTrack else OpalColors.RulePillInactiveTrack
    val borderColor = if (isActive) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .height(28.dp),
        contentAlignment = Alignment.Center
    ) {
        if (animatedFill > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val w = (size.width * animatedFill).coerceAtLeast(1f)
                        val fillBrush = Brush.horizontalGradient(
                            listOf(
                                OpalColors.RulePillActiveFillSoft,
                                OpalColors.RulePillActiveFill.copy(alpha = 0.85f)
                            )
                        )
                        onDrawBehind {
                            drawRect(
                                brush = fillBrush,
                                size = Size(w, size.height)
                            )
                        }
                    }
            )
        }
        Text(
            text = text,
            color = if (isActive) Color(0xFFF3F7F4) else Color(0xFFB5B8BC),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 13.dp)
        )
    }
}

/**
 * Opal's signature long-press friction button ("Hold to commit" / "Hold to leave" -> "Keep holding...").
 * Sweeps an animated fill across the capsule with haptic pulses; resets cleanly if released early.
 * Consumes zero background CPU/battery when idle.
 */
@Composable
fun OpalHoldToConfirmButton(
    idleText: String,
    holdingText: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = OpalColors.RoseBright,
    baseColor: Color = OpalColors.RoseMuted,
    textColor: Color = OpalColors.TextPrimary,
    holdDurationMs: Int = 2000,
    enabled: Boolean = true,
    doneText: String = "Done"
) {
    HoldToConfirmButton(
        label = idleText,
        holdLabel = holdingText,
        holdMillis = holdDurationMs,
        onConfirm = onConfirmed,
        modifier = modifier,
        idleColor = baseColor,
        activeFillColor = accentColor,
        textColor = textColor,
        enabled = enabled,
        doneLabel = doneText
    )
}

/**
 * Opal-style vertical spinning wheel duration picker ("بكرة / العجل") in Opal's signature
 * top-glow frosted dark bottom sheet:
 * - Focus mode at rest: only the chosen center time is shown inside the center pill, with adjacent
 *   options hidden. Touching or scrolling reveals neighboring options above and below smoothly, then
 *   fades them away cleanly once settled on the selected value.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpalDurationWheelDialog(
    title: String,
    durationsMinutes: List<Int>,
    selectedMinutes: Int,
    isArabic: Boolean,
    confirmLabel: String,
    cancelLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
    labelFormatter: (Int, Boolean) -> String = com.opalfocus.app.domain.engine.RuleEvaluator::formatDurationLabel
) {
    val safeList = durationsMinutes.ifEmpty { listOf(selectedMinutes) }
    val initialIndex = remember(safeList, selectedMinutes) {
        safeList.indexOfFirst { it == selectedMinutes }
            .takeIf { it >= 0 }
            ?: safeList.indexOfFirst { it >= selectedMinutes }.takeIf { it >= 0 }
            ?: 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val itemHeightDp = 40.dp
    val viewportHeightDp = 200.dp
    val verticalPadDp = 80.dp // (200 - 40) / 2 so centered item aligns squarely inside focus pill

    val centeredIndex by remember(safeList) {
        androidx.compose.runtime.derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) {
                listState.firstVisibleItemIndex.coerceIn(0, safeList.lastIndex)
            } else {
                val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
                visible.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - viewportCenter) }
                    ?.index?.coerceIn(0, safeList.lastIndex)
                    ?: listState.firstVisibleItemIndex.coerceIn(0, safeList.lastIndex)
            }
        }
    }

    var lastTickIndex by remember { mutableIntStateOf(initialIndex) }
    LaunchedEffect(centeredIndex) {
        if (centeredIndex != lastTickIndex) {
            lastTickIndex = centeredIndex
            if (listState.isScrollInProgress) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = true,
            dismissOnBackPress = true,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xAD000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF151616),
                border = BorderStroke(1.dp, Color(0x1CFFFFFF)),
                shadowElevation = 28.dp,
                modifier = Modifier
                    .width(248.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeightDp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(114.dp)
                                .height(itemHeightDp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF2B2D2D))
                        )

                        LazyColumn(
                            state = listState,
                            flingBehavior = flingBehavior,
                            contentPadding = PaddingValues(vertical = verticalPadDp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(safeList.size) { index ->
                                val value = safeList[index]
                                val isCenter = index == centeredIndex
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(itemHeightDp)
                                        .graphicsLayer {
                                            val info = listState.layoutInfo
                                            val visible = info.visibleItemsInfo.firstOrNull { it.index == index }
                                            val distFraction = if (visible != null) {
                                                val vc = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                                                val ic = visible.offset + visible.size / 2f
                                                (kotlin.math.abs(ic - vc) / visible.size.coerceAtLeast(1)).coerceIn(0f, 3f)
                                            } else {
                                                if (isCenter) 0f else 1.5f
                                            }
                                            alpha = when {
                                                distFraction < 0.35f -> 1f
                                                distFraction < 1.35f -> 0.46f
                                                distFraction < 2.35f -> 0.24f
                                                else -> 0.05f
                                            }
                                            val scale = (1f - distFraction * 0.07f).coerceIn(0.84f, 1f)
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .clickable {
                                            coroutineScope.launch { listState.animateScrollToItem(index) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = labelFormatter(value, isArabic),
                                        color = Color.White,
                                        fontSize = if (isCenter) 17.sp else 15.sp,
                                        fontWeight = if (isCenter) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(36.dp)
                                .background(Brush.verticalGradient(listOf(Color(0xEB151616), Color.Transparent)))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(36.dp)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEB151616))))
                        )
                    }

                    OpalCapsuleButton(
                        onClick = { onConfirm(safeList[centeredIndex]) },
                        containerColor = Color.White,
                        contentColor = Color(0xFF060606),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text(
                            text = if (isArabic) "تم" else "Done",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Opal's 2-phase Unblock workflow when Hard Mode is disabled:
 * Phase 1: Mindful 8-second Breathing Exercise ("Breathe in..." -> "Breathe out...") with animated pulsing orb.
 * Phase 2: Animated duration selector ("Unblock Distractions for 1 min .. 15 min") with Never mind / Unblock.
 */
private val breathingPatternCounter = java.util.concurrent.atomic.AtomicInteger(0)

@Composable
fun OpalBreathingUnblockDialog(
    ruleName: String,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onConfirmMinutes: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val variant = remember { breathingPatternCounter.getAndIncrement() % 4 }
    var phase by remember { mutableIntStateOf(0) } // 0 = 5s breathing pause, 1 = pick 1..15 min
    var breathingIn by remember { mutableStateOf(true) }
    var selectedMinutes by remember { mutableIntStateOf(5) }
    val orbScale = remember { Animatable(0.55f) }
    val waitBar = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // 2.5s Breathe In -> 2.5s Breathe Out (5.0s countdown matching Opal), then Continue / Never mind
        val progressJob = launch {
            waitBar.animateTo(1f, animationSpec = tween(durationMillis = 5000, easing = LinearEasing))
        }
        breathingIn = true
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        orbScale.animateTo(1.0f, animationSpec = tween(durationMillis = 2500, easing = FastOutSlowInEasing))
        breathingIn = false
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        orbScale.animateTo(0.62f, animationSpec = tween(durationMillis = 2500, easing = FastOutSlowInEasing))
        progressJob.join()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val bgColors = when (variant) {
            1 -> if (breathingIn) listOf(Color(0xFF0A2422), Color(0xFF0D2E2A), Color(0xFF04090A)) else listOf(Color(0xFF06161C), Color(0xFF0C2430), Color(0xFF030709))
            2 -> if (breathingIn) listOf(Color(0xFF201338), Color(0xFF14182D), Color(0xFF05060C)) else listOf(Color(0xFF0E1B2E), Color(0xFF0B252B), Color(0xFF04070B))
            3 -> if (breathingIn) listOf(Color(0xFF332111), Color(0xFF21170E), Color(0xFF080706)) else listOf(Color(0xFF122320), Color(0xFF091A18), Color(0xFF040808))
            else -> if (breathingIn && waitBar.value < 0.55f) {
                listOf(Color(0xFF563218), Color(0xFF311E13), Color(0xFF0A0D0E))
            } else {
                listOf(Color(0xFF081416), Color(0xFF0E2924), Color(0xFF050809))
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(bgColors))
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            AnimatedContent(
                targetState = phase,
                transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(220)) },
                modifier = Modifier.fillMaxSize(),
                label = "breathingUnblockPhase"
            ) { currentPhase ->
                if (currentPhase == 0) {
                    val waitDone = waitBar.value >= 0.99f
                    val secsLeft = ((1f - waitBar.value) * 5f).toInt().coerceIn(0, 5).coerceAtLeast(1)
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = ruleName,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 12.dp)
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            // Varied 4-pattern soothing GPU Canvas animations matching Opal's rotating breath visuals
                            Box(
                                modifier = Modifier.size(220.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val sVal = orbScale.value
                                    val p = waitBar.value
                                    val rBase = size.minDimension * 0.42f * sVal
                                    when (variant) {
                                        1 -> {
                                            // Lotus Geometric Petals unfolding smoothly with breath
                                            val petalCount = 8
                                            for (i in 0 until petalCount) {
                                                val ang = (2.0 * Math.PI * i / petalCount) + p * Math.PI * 0.35
                                                val cx = center.x + (kotlin.math.cos(ang) * rBase * 0.34f).toFloat()
                                                val cy = center.y + (kotlin.math.sin(ang) * rBase * 0.34f).toFloat()
                                                drawCircle(
                                                    brush = Brush.radialGradient(
                                                        listOf(
                                                            OpalColors.MintSage.copy(alpha = 0.34f),
                                                            Color(0xFF8BE9FD).copy(alpha = 0.14f),
                                                            Color.Transparent
                                                        ),
                                                        center = Offset(cx, cy),
                                                        radius = rBase * 0.56f
                                                    ),
                                                    radius = rBase * 0.56f,
                                                    center = Offset(cx, cy)
                                                )
                                            }
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.85f),
                                                radius = rBase * 0.50f,
                                                style = Stroke(width = 4.dp.toPx())
                                            )
                                        }
                                        2 -> {
                                            // Cosmic Ripple Waves expanding gently
                                            for (ring in 1..4) {
                                                val prog = ((p * 2f + ring * 0.25f) % 1f)
                                                val rr = size.minDimension * 0.16f + (size.minDimension * 0.34f * prog)
                                                val alpha = (1f - prog).coerceIn(0f, 1f) * 0.42f
                                                drawCircle(
                                                    color = OpalColors.Amethyst.copy(alpha = alpha),
                                                    radius = rr,
                                                    style = Stroke(width = (3.5f - prog * 2f).dp.toPx())
                                                )
                                            }
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    listOf(Color.White.copy(alpha = 0.40f), OpalColors.Amethyst.copy(alpha = 0.22f), Color.Transparent)
                                                ),
                                                radius = rBase * 0.85f
                                            )
                                        }
                                        3 -> {
                                            // Aurora Starlight Orbiting Arcs
                                            for (ring in 0..2) {
                                                val radius = rBase * (0.65f + ring * 0.22f)
                                                val sweep = 110f + ring * 30f
                                                val startDeg = p * (360f * (ring + 1))
                                                drawArc(
                                                    color = if (ring % 2 == 0) OpalColors.Amber.copy(alpha = 0.65f) else OpalColors.MintSage.copy(alpha = 0.65f),
                                                    startAngle = startDeg,
                                                    sweepAngle = sweep,
                                                    useCenter = false,
                                                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                                                    topLeft = Offset(center.x - radius, center.y - radius),
                                                    size = Size(radius * 2f, radius * 2f)
                                                )
                                            }
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    listOf(Color(0xFFFFF4D6).copy(alpha = 0.38f), Color.Transparent)
                                                ),
                                                radius = rBase * 0.72f
                                            )
                                        }
                                        else -> {
                                            // Eclipse Halo Ring
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = 0.25f),
                                                        OpalColors.MintSage.copy(alpha = 0.30f),
                                                        Color.Transparent
                                                    )
                                                ),
                                                radius = rBase * 1.15f
                                            )
                                            drawCircle(
                                                brush = Brush.linearGradient(listOf(Color.White, Color(0xFFFFF4D6), Color.White)),
                                                radius = rBase * 0.72f,
                                                style = Stroke(width = 7.dp.toPx())
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = if (breathingIn) {
                                    if (isArabic) "تَنفَّس (شهيق)..." else "Breathe in..."
                                } else {
                                    if (isArabic) "أخرِج النفس (زفير)" else "Breathe Out"
                                },
                                color = Color.White,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!waitDone) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .fillMaxWidth(waitBar.value)
                                            .fillMaxHeight()
                                            .background(Color.White.copy(alpha = 0.28f))
                                    )
                                    Text(
                                        text = if (isArabic) "انتظر لمدة ${secsLeft} ث..." else "Waiting for ${secsLeft}s...",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else {
                                OpalCapsuleButton(
                                    onClick = { phase = 1 },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isArabic) "متابعة" else "Continue",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = if (isArabic) "تراجع" else "Nevermind",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else {
                    val minuteOptions = (1..15).toList()
                    val rowState = rememberLazyListState(initialFirstVisibleItemIndex = (selectedMinutes - 2).coerceAtLeast(0))

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = if (isArabic) "فك حظر المشتتات لمدة" else "Unblock Distractions for",
                                color = OpalColors.TextPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isArabic) "اختر المدة من 1 إلى 15 دقيقة" else "Choose how long you want a short break (1 – 15 min)",
                                color = OpalColors.TextSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedContent(
                                targetState = selectedMinutes,
                                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                label = "selectedUnblockMinute"
                            ) { mins ->
                                Text(
                                    text = if (isArabic) {
                                        "$mins ${if (mins == 1) "دقيقة" else "دقائق"}"
                                    } else {
                                        "$mins ${if (mins == 1) "minute" else "minutes"}"
                                    },
                                    color = OpalColors.MintSage,
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Spacer(Modifier.height(24.dp))

                            LazyRow(
                                state = rowState,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                itemsIndexed(minuteOptions) { _, minVal ->
                                    val isSelected = minVal == selectedMinutes
                                    val itemScale by animateFloatAsState(
                                        targetValue = if (isSelected) 1.08f else 0.94f,
                                        animationSpec = tween(220),
                                        label = "minuteChipScale"
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) OpalColors.MintSage else Color(0xFF181B1A),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) OpalColors.MintSage else OpalColors.CardBorder
                                        ),
                                        modifier = Modifier
                                            .scale(itemScale)
                                            .clip(CircleShape)
                                            .clickable {
                                                selectedMinutes = minVal
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                    ) {
                                        Text(
                                            text = if (isArabic) "$minVal د" else "$minVal min",
                                            color = if (isSelected) Color.Black else OpalColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OpalCapsuleButton(
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isArabic) "تراجع" else "Never mind",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OpalOutlinedCapsuleButton(
                                onClick = { onConfirmMinutes(selectedMinutes) },
                                borderColor = OpalColors.MintSage.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isArabic) "متابعة (فك لمدة $selectedMinutes د)" else "Continue ($selectedMinutes min)",
                                    color = OpalColors.MintSage,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Opal-authentic Hard Mode / Strict Shield Confirmation Bottom Sheet.
 * Slides up over dark frosted gradient sheet before enabling any irreversible lock so the user
 * knows beforehand that unblocks, breaks, rule edits/deletes, and shield weakening are locked.
 */
@Composable
fun OpalHardModeConfirmSheet(
    title: String,
    subtitle: String,
    bullets: List<String>,
    isArabic: Boolean,
    confirmLabel: String = if (isArabic) "تأكيد وتفعيل الوضع الصارم" else "Enable Hard mode",
    cancelLabel: String = if (isArabic) "إلغاء" else "Cancel",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    OpalSafeBottomSheet(
        onBackPressed = onDismiss,
        topGlowColor = OpalColors.Crimson
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0x55FFFFFF))
            )
            Surface(
                shape = CircleShape,
                color = OpalColors.Crimson.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, OpalColors.Crimson.copy(alpha = 0.42f)),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = OpalColors.Crimson,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = OpalColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    color = OpalColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF1B1E1D),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    bullets.forEach { bullet ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(OpalColors.Crimson)
                            )
                            Text(
                                text = bullet,
                                color = OpalColors.TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            OpalCapsuleButton(
                onClick = onConfirm,
                containerColor = Color.White,
                contentColor = Color(0xFF0A0A0A),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = confirmLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            OpalOutlinedCapsuleButton(
                onClick = onDismiss,
                borderColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = cancelLabel,
                    color = OpalColors.TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun OpalCardPreview() {
    OpalFocusTheme(AppLanguage.EN) {
        Box(
            modifier = Modifier
                .background(OpalColors.Background)
                .padding(16.dp)
        ) {
            GlassCard {
                Text(
                    text = "Focus Flow Card",
                    color = OpalColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pure OLED #121212 surface with 7% border and 28dp corners.",
                    color = OpalColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
        }
    }
}
