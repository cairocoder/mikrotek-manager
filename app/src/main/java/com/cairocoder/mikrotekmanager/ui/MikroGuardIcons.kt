package com.cairocoder.mikrotekmanager.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom 16-icon duotone vector system for MikroGuard.
 * - INACTIVE: uniform outline stroke in Deep Navy (or crisp light slate in dark mode).
 * - ACTIVE: solid Deep Navy filled silhouette with Warm Gold (#C89B3C) accent details.
 */
enum class MikroGuardIcon {
    Home,
    Devices,
    FamilyGroups,
    SafePlus18,
    AppBlocker,
    Bedtime,
    PauseWifi,
    NewAlerts,
    Insights,
    RemoteVpn,
    RouterHealth,
    SpeedLimit,
    GuestWifi,
    BlockSites,
    ActivityLog,
    Settings
}

@Composable
fun MikroGuardDuotoneIcon(
    icon: MikroGuardIcon,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    primaryColor: Color = if (isSystemInDarkTheme()) Color(0xFFE6ECF5) else NavyPrimary,
    accentColor: Color = if (isSystemInDarkTheme()) WarmGoldLight else WarmGold,
    cutoutColor: Color = MaterialTheme.colorScheme.surface,
    contentDescription: String? = null
) {
    val semMod = if (contentDescription != null) {
        modifier.size(size).semantics { this.contentDescription = contentDescription }
    } else {
        modifier.size(size)
    }

    Canvas(modifier = semMod) {
        val u = this.size.minDimension / 24f
        fun stroke(w: Float, dashed: Boolean = false) = Stroke(
            width = w * u,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(3f * u, 2.3f * u)) else null
        )

        when (icon) {
            MikroGuardIcon.Home -> drawHome(u, active, primaryColor, accentColor, cutoutColor, ::stroke)
            MikroGuardIcon.Devices -> drawDevices(u, active, primaryColor, accentColor, cutoutColor, ::stroke)
            MikroGuardIcon.FamilyGroups -> drawFamilyGroups(u, active, primaryColor, accentColor, cutoutColor, ::stroke)
            MikroGuardIcon.SafePlus18 -> drawSafePlus18(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.AppBlocker -> drawAppBlocker(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.Bedtime -> drawBedtime(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.PauseWifi -> drawPauseWifi(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.NewAlerts -> drawNewAlerts(u, active, primaryColor, accentColor, cutoutColor, ::stroke)
            MikroGuardIcon.Insights -> drawInsights(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.RemoteVpn -> drawRemoteVpn(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.RouterHealth -> drawRouterHealth(u, active, primaryColor, accentColor, cutoutColor, ::stroke)
            MikroGuardIcon.SpeedLimit -> drawSpeedLimit(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.GuestWifi -> drawGuestWifi(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.BlockSites -> drawBlockSites(u, active, primaryColor, accentColor, cutoutColor, ::stroke)
            MikroGuardIcon.ActivityLog -> drawActivityLog(u, active, primaryColor, accentColor, ::stroke)
            MikroGuardIcon.Settings -> drawSettings(u, active, primaryColor, accentColor, cutoutColor, ::stroke)
        }
    }
}

private fun DrawScope.drawHome(
    u: Float, active: Boolean, primary: Color, accent: Color, cutout: Color, stroke: (Float, Boolean) -> Stroke
) {
    val house = Path().apply {
        moveTo(4f * u, 10.5f * u)
        lineTo(12f * u, 4f * u)
        lineTo(20f * u, 10.5f * u)
        lineTo(20f * u, 19.5f * u)
        quadraticTo(20f * u, 20.5f * u, 19f * u, 20.5f * u)
        lineTo(5f * u, 20.5f * u)
        quadraticTo(4f * u, 20.5f * u, 4f * u, 19.5f * u)
        close()
    }
    val door = Path().apply {
        moveTo(9.5f * u, 20.5f * u)
        lineTo(9.5f * u, 14.5f * u)
        quadraticTo(9.5f * u, 13f * u, 11f * u, 13f * u)
        lineTo(13f * u, 13f * u)
        quadraticTo(14.5f * u, 13f * u, 14.5f * u, 14.5f * u)
        lineTo(14.5f * u, 20.5f * u)
    }
    if (active) {
        drawPath(house, primary, style = Fill)
        drawPath(house, primary, style = stroke(1.5f, false))
        door.close()
        drawPath(door, cutout, style = Fill)
        drawCircle(accent, radius = 1.45f * u, center = Offset(12f * u, 17.2f * u))
    } else {
        drawPath(house, primary, style = stroke(1.6f, false))
        drawPath(door, primary, style = stroke(1.6f, false))
    }
}

private fun DrawScope.drawDevices(
    u: Float, active: Boolean, primary: Color, accent: Color, cutout: Color, stroke: (Float, Boolean) -> Stroke
) {
    if (active) {
        drawRoundRect(primary, Offset(3f * u, 4.5f * u), Size(13f * u, 10f * u), CornerRadius(2f * u), style = Fill)
        drawLine(primary, Offset(7.5f * u, 18f * u), Offset(11.5f * u, 18f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
        drawRoundRect(accent, Offset(14.5f * u, 9.5f * u), Size(6.5f * u, 10.5f * u), CornerRadius(1.6f * u), style = Fill)
        drawRoundRect(primary, Offset(14.5f * u, 9.5f * u), Size(6.5f * u, 10.5f * u), CornerRadius(1.6f * u), style = stroke(1.3f, false))
        drawCircle(primary, radius = 0.9f * u, center = Offset(17.75f * u, 17.5f * u))
    } else {
        drawRoundRect(primary, Offset(3f * u, 4.5f * u), Size(13f * u, 10f * u), CornerRadius(2f * u), style = stroke(1.6f, false))
        drawLine(primary, Offset(7.5f * u, 18f * u), Offset(11.5f * u, 18f * u), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
        drawRoundRect(cutout, Offset(14.5f * u, 9.5f * u), Size(6.5f * u, 10.5f * u), CornerRadius(1.6f * u), style = Fill)
        drawRoundRect(primary, Offset(14.5f * u, 9.5f * u), Size(6.5f * u, 10.5f * u), CornerRadius(1.6f * u), style = stroke(1.6f, false))
        drawCircle(primary, radius = 0.8f * u, center = Offset(17.75f * u, 17.5f * u))
    }
}

private fun DrawScope.drawFamilyGroups(
    u: Float, active: Boolean, primary: Color, accent: Color, cutout: Color, stroke: (Float, Boolean) -> Stroke
) {
    val leftBody = Path().apply {
        moveTo(3.5f * u, 18.8f * u)
        cubicTo(3.5f * u, 16f * u, 5.5f * u, 14.2f * u, 8f * u, 14.2f * u)
        cubicTo(10.5f * u, 14.2f * u, 12.5f * u, 16f * u, 12.5f * u, 18.8f * u)
    }
    val rightBody = Path().apply {
        moveTo(14.2f * u, 18.8f * u)
        cubicTo(14.2f * u, 16.5f * u, 15.5f * u, 15f * u, 17.5f * u, 15f * u)
        cubicTo(19.2f * u, 15f * u, 20.5f * u, 16.5f * u, 20.5f * u, 18.8f * u)
    }
    if (active) {
        drawCircle(primary, 2.5f * u, Offset(8f * u, 8.2f * u))
        drawCircle(primary, 2.2f * u, Offset(16.2f * u, 8.5f * u))
        leftBody.close()
        rightBody.close()
        drawPath(leftBody, primary, style = Fill)
        drawPath(rightBody, primary, style = Fill)
        val childBody = Path().apply {
            moveTo(9.7f * u, 19.2f * u)
            cubicTo(9.7f * u, 17.3f * u, 10.8f * u, 16.2f * u, 12.2f * u, 16.2f * u)
            cubicTo(13.6f * u, 16.2f * u, 14.7f * u, 17.3f * u, 14.7f * u, 19.2f * u)
            close()
        }
        drawCircle(accent, 1.9f * u, Offset(12.2f * u, 13.2f * u))
        drawCircle(cutout, 1.9f * u, Offset(12.2f * u, 13.2f * u), style = stroke(0.8f, false))
        drawPath(childBody, accent, style = Fill)
    } else {
        drawCircle(primary, 2.5f * u, Offset(8f * u, 8.2f * u), style = stroke(1.55f, false))
        drawCircle(primary, 2.2f * u, Offset(16.2f * u, 8.5f * u), style = stroke(1.55f, false))
        drawPath(leftBody, primary, style = stroke(1.55f, false))
        drawPath(rightBody, primary, style = stroke(1.55f, false))
        drawCircle(cutout, 1.7f * u, Offset(12.2f * u, 13.2f * u))
        drawCircle(primary, 1.7f * u, Offset(12.2f * u, 13.2f * u), style = stroke(1.5f, false))
    }
}

private fun DrawScope.drawSafePlus18(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    val shield = Path().apply {
        moveTo(12f * u, 3f * u)
        lineTo(19f * u, 6f * u)
        lineTo(19f * u, 11.5f * u)
        cubicTo(19f * u, 16.2f * u, 15.9f * u, 19.7f * u, 12f * u, 21f * u)
        cubicTo(8.1f * u, 19.7f * u, 5f * u, 16.2f * u, 5f * u, 11.5f * u)
        lineTo(5f * u, 6f * u)
        close()
    }
    val check = Path().apply {
        moveTo(9.2f * u, 12f * u)
        lineTo(11.2f * u, 14f * u)
        lineTo(15.2f * u, 9.8f * u)
    }
    if (active) {
        drawPath(shield, primary, style = Fill)
        drawPath(check, accent, style = stroke(2.1f, false))
    } else {
        drawPath(shield, primary, style = stroke(1.6f, false))
        drawPath(check, primary, style = stroke(1.7f, false))
    }
}

private fun DrawScope.drawAppBlocker(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    val s = Size(6.8f * u, 6.8f * u)
    val cr = CornerRadius(1.6f * u)
    val positions = listOf(
        Offset(4f * u, 4f * u),
        Offset(13.2f * u, 4f * u),
        Offset(4f * u, 13.2f * u),
        Offset(13.2f * u, 13.2f * u)
    )
    if (active) {
        positions.forEachIndexed { idx, pos ->
            drawRoundRect(if (idx == 1) accent else primary, pos, s, cr, style = Fill)
        }
    } else {
        positions.forEach { pos ->
            drawRoundRect(primary, pos, s, cr, style = stroke(1.6f, false))
        }
    }
}

private fun DrawScope.drawBedtime(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    val moon = Path().apply {
        // Crescent moon
        moveTo(18.2f * u, 14.5f * u)
        cubicTo(16.6f * u, 18.2f * u, 12.1f * u, 20.1f * u, 8.2f * u, 18.2f * u)
        cubicTo(4.6f * u, 16.4f * u, 3.6f * u, 11.7f * u, 5.7f * u, 8.1f * u)
        cubicTo(7f * u, 6f * u, 9.2f * u, 4.9f * u, 11.4f * u, 4.9f * u)
        cubicTo(9.3f * u, 7.6f * u, 9.7f * u, 11.5f * u, 12.4f * u, 13.6f * u)
        cubicTo(14.1f * u, 14.9f * u, 16.2f * u, 15.2f * u, 18.2f * u, 14.5f * u)
        close()
    }
    if (active) {
        drawPath(moon, primary, style = Fill)
        drawCircle(accent, 1.65f * u, Offset(17f * u, 6.8f * u))
    } else {
        drawPath(moon, primary, style = stroke(1.6f, false))
        drawCircle(primary, 1.2f * u, Offset(17f * u, 6.8f * u), style = stroke(1.4f, false))
    }
}

private fun DrawScope.drawPauseWifi(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    if (active) {
        drawCircle(primary, 8.5f * u, Offset(12f * u, 12f * u))
        drawLine(accent, Offset(9.8f * u, 8.8f * u), Offset(9.8f * u, 15.2f * u), strokeWidth = 2.1f * u, cap = StrokeCap.Round)
        drawLine(accent, Offset(14.2f * u, 8.8f * u), Offset(14.2f * u, 15.2f * u), strokeWidth = 2.1f * u, cap = StrokeCap.Round)
    } else {
        drawCircle(primary, 8.5f * u, Offset(12f * u, 12f * u), style = stroke(1.6f, false))
        drawLine(primary, Offset(9.8f * u, 8.8f * u), Offset(9.8f * u, 15.2f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
        drawLine(primary, Offset(14.2f * u, 8.8f * u), Offset(14.2f * u, 15.2f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawNewAlerts(
    u: Float, active: Boolean, primary: Color, accent: Color, cutout: Color, stroke: (Float, Boolean) -> Stroke
) {
    val bell = Path().apply {
        moveTo(6.5f * u, 15.5f * u)
        lineTo(6.5f * u, 10.5f * u)
        cubicTo(6.5f * u, 7.4f * u, 8.9f * u, 5f * u, 12f * u, 5f * u)
        cubicTo(15.1f * u, 5f * u, 17.5f * u, 7.4f * u, 17.5f * u, 10.5f * u)
        lineTo(17.5f * u, 15.5f * u)
        lineTo(19f * u, 17.5f * u)
        lineTo(5f * u, 17.5f * u)
        close()
    }
    val clapper = Path().apply {
        moveTo(10f * u, 18.5f * u)
        quadraticTo(12f * u, 20.6f * u, 14f * u, 18.5f * u)
    }
    if (active) {
        drawPath(bell, primary, style = Fill)
        drawPath(clapper, accent, style = stroke(2f, false))
        drawCircle(accent, 2.3f * u, Offset(17.5f * u, 6.5f * u))
        drawCircle(cutout, 2.3f * u, Offset(17.5f * u, 6.5f * u), style = stroke(0.9f, false))
    } else {
        drawPath(bell, primary, style = stroke(1.6f, false))
        drawPath(clapper, primary, style = stroke(1.6f, false))
    }
}

private fun DrawScope.drawInsights(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    val chart = Path().apply {
        moveTo(7f * u, 14.5f * u)
        lineTo(10f * u, 11f * u)
        lineTo(13f * u, 13f * u)
        lineTo(17f * u, 8.5f * u)
    }
    if (active) {
        drawRoundRect(primary, Offset(3.5f * u, 3.5f * u), Size(17f * u, 17f * u), CornerRadius(3.5f * u), style = Fill)
        drawPath(chart, accent, style = stroke(2.1f, false))
    } else {
        drawRoundRect(primary, Offset(3.5f * u, 3.5f * u), Size(17f * u, 17f * u), CornerRadius(3.5f * u), style = stroke(1.6f, false))
        drawPath(chart, primary, style = stroke(1.7f, false))
    }
}

private fun DrawScope.drawRemoteVpn(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    val shackle = Path().apply {
        moveTo(8.5f * u, 10.5f * u)
        lineTo(8.5f * u, 7.8f * u)
        cubicTo(8.5f * u, 5.8f * u, 10.1f * u, 4.2f * u, 12f * u, 4.2f * u)
        cubicTo(13.9f * u, 4.2f * u, 15.5f * u, 5.8f * u, 15.5f * u, 7.8f * u)
        lineTo(15.5f * u, 10.5f * u)
    }
    if (active) {
        drawPath(shackle, primary, style = stroke(1.8f, false))
        drawRoundRect(primary, Offset(5f * u, 10.5f * u), Size(14f * u, 9.5f * u), CornerRadius(2.5f * u), style = Fill)
        drawCircle(accent, 1.8f * u, Offset(12f * u, 15.2f * u))
    } else {
        drawPath(shackle, primary, style = stroke(1.6f, false))
        drawRoundRect(primary, Offset(5f * u, 10.5f * u), Size(14f * u, 9.5f * u), CornerRadius(2.5f * u), style = stroke(1.6f, false))
        drawCircle(primary, 1.4f * u, Offset(12f * u, 15.2f * u), style = stroke(1.5f, false))
    }
}

private fun DrawScope.drawRouterHealth(
    u: Float, active: Boolean, primary: Color, accent: Color, cutout: Color, stroke: (Float, Boolean) -> Stroke
) {
    val wave = Path().apply {
        moveTo(9.2f * u, 6f * u)
        quadraticTo(12f * u, 4.2f * u, 14.8f * u, 6f * u)
    }
    drawLine(primary, Offset(8.5f * u, 13f * u), Offset(8.5f * u, 7.5f * u), strokeWidth = 1.65f * u, cap = StrokeCap.Round)
    drawLine(primary, Offset(15.5f * u, 13f * u), Offset(15.5f * u, 7.5f * u), strokeWidth = 1.65f * u, cap = StrokeCap.Round)
    if (active) {
        drawPath(wave, accent, style = stroke(1.9f, false))
        drawRoundRect(primary, Offset(3.5f * u, 13f * u), Size(17f * u, 6.5f * u), CornerRadius(2f * u), style = Fill)
        drawCircle(accent, 1.2f * u, Offset(8f * u, 16.2f * u))
        drawCircle(cutout, 1.1f * u, Offset(11.5f * u, 16.2f * u))
    } else {
        drawPath(wave, primary, style = stroke(1.6f, false))
        drawRoundRect(primary, Offset(3.5f * u, 13f * u), Size(17f * u, 6.5f * u), CornerRadius(2f * u), style = stroke(1.6f, false))
        drawCircle(primary, 1f * u, Offset(8f * u, 16.2f * u))
        drawCircle(primary, 1f * u, Offset(11.5f * u, 16.2f * u))
    }
}

private fun DrawScope.drawSpeedLimit(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    val rect = Rect(4f * u, 6.5f * u, 20f * u, 22.5f * u)
    if (active) {
        val gauge = Path().apply {
            arcTo(rect, 190f, 160f, false)
            close()
        }
        drawPath(gauge, primary, style = Fill)
        drawLine(accent, Offset(12f * u, 15f * u), Offset(15.8f * u, 10.2f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
        drawCircle(accent, 1.8f * u, Offset(12f * u, 15.2f * u))
    } else {
        drawArc(primary, startAngle = 190f, sweepAngle = 160f, useCenter = false, topLeft = rect.topLeft, size = rect.size, style = stroke(1.6f, false))
        drawLine(primary, Offset(12f * u, 15f * u), Offset(15.8f * u, 10.2f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
        drawCircle(primary, 1.5f * u, Offset(12f * u, 15.2f * u), style = stroke(1.5f, false))
    }
}

private fun DrawScope.drawGuestWifi(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    val outer = Path().apply {
        moveTo(4.5f * u, 10f * u)
        quadraticTo(12f * u, 4.5f * u, 19.5f * u, 10f * u)
    }
    val inner = Path().apply {
        moveTo(7.5f * u, 13.2f * u)
        quadraticTo(12f * u, 9.8f * u, 16.5f * u, 13.2f * u)
    }
    if (active) {
        drawPath(outer, primary, style = stroke(2.1f, false))
        drawPath(inner, primary, style = stroke(2.1f, false))
        drawCircle(accent, 2.2f * u, Offset(12f * u, 16.8f * u))
    } else {
        drawPath(outer, primary, style = stroke(1.6f, false))
        drawPath(inner, primary, style = stroke(1.6f, false))
        drawCircle(primary, 1.7f * u, Offset(12f * u, 16.8f * u), style = stroke(1.6f, false))
    }
}

private fun DrawScope.drawBlockSites(
    u: Float, active: Boolean, primary: Color, accent: Color, cutout: Color, stroke: (Float, Boolean) -> Stroke
) {
    if (active) {
        drawCircle(primary, 8.2f * u, Offset(12f * u, 12f * u))
        drawOval(cutout.copy(alpha = 0.5f), Offset(8.2f * u, 3.8f * u), Size(7.6f * u, 16.4f * u), style = stroke(1.2f, false))
        drawLine(cutout.copy(alpha = 0.5f), Offset(4.5f * u, 12f * u), Offset(19.5f * u, 12f * u), strokeWidth = 1.2f * u)
        drawLine(accent, Offset(6.5f * u, 6.5f * u), Offset(17.5f * u, 17.5f * u), strokeWidth = 2.3f * u, cap = StrokeCap.Round)
    } else {
        drawCircle(primary, 8.2f * u, Offset(12f * u, 12f * u), style = stroke(1.6f, false))
        drawOval(primary, Offset(8.2f * u, 3.8f * u), Size(7.6f * u, 16.4f * u), style = stroke(1.4f, false))
        drawLine(primary, Offset(4.2f * u, 12f * u), Offset(19.8f * u, 12f * u), strokeWidth = 1.4f * u)
        drawLine(primary, Offset(6.5f * u, 6.5f * u), Offset(17.5f * u, 17.5f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawActivityLog(
    u: Float, active: Boolean, primary: Color, accent: Color, stroke: (Float, Boolean) -> Stroke
) {
    val hands = Path().apply {
        moveTo(12f * u, 7.5f * u)
        lineTo(12f * u, 12f * u)
        lineTo(15f * u, 14f * u)
    }
    if (active) {
        drawCircle(primary, 8.2f * u, Offset(12f * u, 12f * u))
        drawPath(hands, accent, style = stroke(2.1f, false))
    } else {
        drawCircle(primary, 8.2f * u, Offset(12f * u, 12f * u), style = stroke(1.6f, false))
        drawPath(hands, primary, style = stroke(1.6f, false))
    }
}

private fun DrawScope.drawSettings(
    u: Float, active: Boolean, primary: Color, accent: Color, cutout: Color, stroke: (Float, Boolean) -> Stroke
) {
    if (active) {
        drawCircle(primary, 7.5f * u, Offset(12f * u, 12f * u))
        drawCircle(accent, 3.1f * u, Offset(12f * u, 12f * u))
        drawCircle(cutout, 1.35f * u, Offset(12f * u, 12f * u))
    } else {
        drawCircle(primary, 3f * u, Offset(12f * u, 12f * u), style = stroke(1.6f, false))
        drawCircle(primary, 6.2f * u, Offset(12f * u, 12f * u), style = stroke(1.4f, true))
        val ticks = listOf(
            Offset(12f, 4f) to Offset(12f, 6f),
            Offset(12f, 18f) to Offset(12f, 20f),
            Offset(4f, 12f) to Offset(6f, 12f),
            Offset(18f, 12f) to Offset(20f, 12f),
            Offset(6.3f, 6.3f) to Offset(7.8f, 7.8f),
            Offset(16.2f, 16.2f) to Offset(17.7f, 17.7f),
            Offset(17.7f, 6.3f) to Offset(16.2f, 7.8f),
            Offset(7.8f, 16.2f) to Offset(6.3f, 17.7f)
        )
        ticks.forEach { (a, b) ->
            drawLine(primary, Offset(a.x * u, a.y * u), Offset(b.x * u, b.y * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
        }
    }
}
