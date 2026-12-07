package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.UsbHardwareStatus
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.NavyBackground
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

/**
 * Fondo sutil con degradado radial azul marino para todas las pantallas de CABLELINK RD.
 */
@Composable
fun CableLinkBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        NavyBackground,
                        NavyDeep,
                        Color(0xFF050C1B)
                    )
                )
            )
    ) {
        content()
    }
}

/**
 * Botón primario comercial con degradado eléctrico azul-cian.
 */
@Composable
fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    leadingContent: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(16.dp)
    val gradient = if (enabled) {
        Brush.horizontalGradient(listOf(ElectricBlue, CyanSoft))
    } else {
        Brush.horizontalGradient(listOf(NavySurfaceElevated, NavySurfaceElevated))
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = TextPrimary,
            disabledContentColor = TextMuted
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(gradient)
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tarjeta comercial oscura con borde sutil y soporte opcional de selección brillante.
 */
@Composable
fun NavyCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val borderColor = if (highlighted) CyanAccent else NavyBorder
    val container = if (highlighted) NavySurfaceElevated else NavySurface
    val cardModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    } else {
        modifier
    }

    Surface(
        modifier = cardModifier,
        shape = RoundedCornerShape(18.dp),
        color = container,
        border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        content()
    }
}

/**
 * Barra superior uniforme para pantallas secundarias.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CableTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("top_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = TextPrimary
                    )
                }
            }
        },
        actions = {
            actions()
            if (onOpenSettings != null) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("top_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Ajustes",
                        tint = TextSecondary
                    )
                }
            }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = Color.Transparent
        )
    )
}

/**
 * Pastilla de estado físico real del cable USB.
 */
@Composable
fun UsbStatusPill(
    status: UsbHardwareStatus,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when (status) {
        UsbHardwareStatus.CONNECTED_HOST,
        UsbHardwareStatus.CONNECTED_ACCESSORY,
        UsbHardwareStatus.CONNECTED_WIRELESS -> SuccessGreen
        UsbHardwareStatus.CONNECTING_AOA,
        UsbHardwareStatus.RECONNECTING,
        UsbHardwareStatus.CABLE_DETECTED_WAITING_MODE,
        UsbHardwareStatus.PERMISSION_REQUIRED -> WarningAmber
        UsbHardwareStatus.UNSUPPORTED_OR_CHARGE_ONLY -> ErrorRed
        UsbHardwareStatus.DISCONNECTED -> TextMuted
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("usb_status_pill"),
        shape = RoundedCornerShape(50),
        color = NavySurfaceElevated,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Ilustración vectorial animada de los dos teléfonos unidos por el cable USB (Pantallas 1 y 2).
 */
@Composable
fun DualPhonesCableIllustration(
    isConnected: Boolean,
    modifier: Modifier = Modifier,
    showArrow: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "cable_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val phoneWidth = w * 0.29f
        val phoneHeight = h * 0.58f
        val phoneTop = h * 0.08f
        val leftPhoneX = w * 0.13f
        val rightPhoneX = w - leftPhoneX - phoneWidth
        val corner = CornerRadius(phoneWidth * 0.14f, phoneWidth * 0.14f)

        val strokeBrush = Brush.linearGradient(
            colors = listOf(ElectricBlue, CyanAccent),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val phoneStroke = Stroke(width = (w * 0.022f).coerceIn(4f, 10f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val glowAlpha = if (isConnected) pulse else 0.72f

        // Teléfono izquierdo
        drawRoundRect(
            color = NavySurfaceElevated.copy(alpha = 0.55f),
            topLeft = Offset(leftPhoneX, phoneTop),
            size = Size(phoneWidth, phoneHeight),
            cornerRadius = corner
        )
        drawRoundRect(
            brush = strokeBrush,
            topLeft = Offset(leftPhoneX, phoneTop),
            size = Size(phoneWidth, phoneHeight),
            cornerRadius = corner,
            style = phoneStroke,
            alpha = glowAlpha
        )
        // Detalle auricular superior izquierdo
        drawLine(
            color = ElectricBlueBright,
            start = Offset(leftPhoneX + phoneWidth * 0.35f, phoneTop + phoneHeight * 0.09f),
            end = Offset(leftPhoneX + phoneWidth * 0.65f, phoneTop + phoneHeight * 0.09f),
            strokeWidth = phoneStroke.width * 0.7f,
            cap = StrokeCap.Round
        )

        // Teléfono derecho
        drawRoundRect(
            color = NavySurfaceElevated.copy(alpha = 0.55f),
            topLeft = Offset(rightPhoneX, phoneTop),
            size = Size(phoneWidth, phoneHeight),
            cornerRadius = corner
        )
        drawRoundRect(
            brush = strokeBrush,
            topLeft = Offset(rightPhoneX, phoneTop),
            size = Size(phoneWidth, phoneHeight),
            cornerRadius = corner,
            style = phoneStroke,
            alpha = glowAlpha
        )
        // Detalle auricular superior derecho
        drawLine(
            color = CyanAccent,
            start = Offset(rightPhoneX + phoneWidth * 0.35f, phoneTop + phoneHeight * 0.09f),
            end = Offset(rightPhoneX + phoneWidth * 0.65f, phoneTop + phoneHeight * 0.09f),
            strokeWidth = phoneStroke.width * 0.7f,
            cap = StrokeCap.Round
        )

        // Cable USB con lazo inferior y conector USB central
        val leftPortX = leftPhoneX + phoneWidth * 0.5f
        val rightPortX = rightPhoneX + phoneWidth * 0.5f
        val portBottomY = phoneTop + phoneHeight
        val loopBottomY = h * 0.90f
        val centerX = w * 0.5f

        val cablePath = Path().apply {
            moveTo(leftPortX, portBottomY)
            lineTo(leftPortX, portBottomY + h * 0.08f)
            cubicTo(
                leftPortX, loopBottomY,
                centerX - w * 0.06f, loopBottomY,
                centerX - w * 0.04f, portBottomY + h * 0.05f
            )
            cubicTo(
                centerX - w * 0.01f, portBottomY - h * 0.06f,
                centerX + w * 0.07f, portBottomY - h * 0.06f,
                centerX + w * 0.04f, portBottomY + h * 0.06f
            )
            cubicTo(
                centerX + w * 0.02f, loopBottomY,
                rightPortX, loopBottomY,
                rightPortX, portBottomY + h * 0.08f
            )
            lineTo(rightPortX, portBottomY)
        }

        drawPath(
            path = cablePath,
            brush = strokeBrush,
            style = phoneStroke,
            alpha = glowAlpha
        )

        // Conectores pequeños en la base de cada teléfono
        val plugW = phoneWidth * 0.24f
        val plugH = h * 0.055f
        drawRoundRect(
            color = ElectricBlue,
            topLeft = Offset(leftPortX - plugW / 2f, portBottomY),
            size = Size(plugW, plugH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = CyanAccent,
            topLeft = Offset(rightPortX - plugW / 2f, portBottomY),
            size = Size(plugW, plugH),
            cornerRadius = CornerRadius(4f, 4f)
        )

        if (showArrow) {
            val arrowY = h * 0.78f
            val arrowStart = centerX + w * 0.09f
            val arrowEnd = arrowStart + w * 0.09f
            drawLine(
                color = CyanAccent,
                start = Offset(arrowStart, arrowY),
                end = Offset(arrowEnd, arrowY),
                strokeWidth = phoneStroke.width * 0.8f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = CyanAccent,
                start = Offset(arrowEnd - w * 0.025f, arrowY - h * 0.028f),
                end = Offset(arrowEnd, arrowY),
                strokeWidth = phoneStroke.width * 0.8f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = CyanAccent,
                start = Offset(arrowEnd - w * 0.025f, arrowY + h * 0.028f),
                end = Offset(arrowEnd, arrowY),
                strokeWidth = phoneStroke.width * 0.8f,
                cap = StrokeCap.Round
            )
        }

        // Pulso animado de paquetes viajando por el cable cuando el enlace está activo
        if (isConnected) {
            val packetX = leftPortX + (rightPortX - leftPortX) * ((pulse - 0.65f) / 0.35f).coerceIn(0f, 1f)
            val packetY = portBottomY + h * 0.22f
            drawCircle(
                color = CyanAccent.copy(alpha = 0.28f),
                radius = (w * 0.045f).coerceIn(6f, 14f),
                center = Offset(packetX, packetY)
            )
            drawCircle(
                color = CyanAccent,
                radius = (w * 0.022f).coerceIn(3f, 7f),
                center = Offset(packetX, packetY)
            )
        }
    }
}
