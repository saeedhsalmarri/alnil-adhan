package com.alnil.adhan.ui.screens

import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alnil.adhan.R
import com.alnil.adhan.compass.CompassReading
import com.alnil.adhan.compass.QiblaCompassSensor
import com.alnil.adhan.ui.AdhanUiState
import com.alnil.adhan.ui.theme.GoldAccent
import com.alnil.adhan.ui.theme.SuccessGreen
import com.alnil.adhan.ui.theme.WarningAmber
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun QiblaScreen(
    uiState: AdhanUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0] ?: Locale.getDefault()
    val isArabicScript = locale.language.lowercase(Locale.ROOT) in setOf("ar", "ur", "fa")

    val lat = uiState.preferences.latitude
    val lon = uiState.preferences.longitude
    val qiblaDegrees = uiState.schedule?.qiblaDegrees ?: 258.0
    val distanceKm = uiState.schedule?.distanceToMakkahKm ?: 0.0

    val compassReading by produceState(
        initialValue = CompassReading(),
        key1 = lat,
        key2 = lon
    ) {
        QiblaCompassSensor.observeHeading(context, lat, lon).collect { reading ->
            value = reading
        }
    }

    val signedDelta = shortestAngleDiff(
        target = qiblaDegrees.toFloat(),
        current = compassReading.azimuthTrueNorth
    )
    val isAligned = compassReading.sensorAvailable && abs(signedDelta) <= 5f

    // Trigger gentle haptic feedback once each time the user aligns with Qibla
    var wasAligned by remember { mutableStateOf(false) }
    LaunchedEffect(isAligned) {
        if (isAligned && !wasAligned) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasAligned = isAligned
    }

    val formattedDistance = remember(distanceKm, locale) {
        NumberFormat.getIntegerInstance(locale).format(distanceKm.roundToInt())
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Text(
            text = stringResource(R.string.qibla_title),
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = uiState.preferences.displayCityName(isArabicScript),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Visual alignment indicator pill
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isAligned) {
                SuccessGreen.copy(alpha = 0.16f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (isAligned) Icons.Rounded.CheckCircle else Icons.Rounded.Explore,
                    contentDescription = null,
                    tint = if (isAligned) SuccessGreen else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        !compassReading.sensorAvailable -> stringResource(R.string.qibla_sensor_unavailable)
                        isAligned -> stringResource(R.string.qibla_aligned)
                        signedDelta > 0 -> stringResource(R.string.qibla_turn_right, abs(signedDelta).roundToInt())
                        else -> stringResource(R.string.qibla_turn_left, abs(signedDelta).roundToInt())
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isAligned) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Smooth Compass Dial
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .aspectRatio(1f)
                .padding(6.dp)
        ) {
            QiblaCompassDial(
                azimuth = compassReading.azimuthTrueNorth,
                qiblaBearing = qiblaDegrees.toFloat(),
                isAligned = isAligned,
                primaryColor = MaterialTheme.colorScheme.primary,
                surfaceColor = MaterialTheme.colorScheme.surface,
                outlineColor = MaterialTheme.colorScheme.outline
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "${qiblaDegrees.roundToInt()}°",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isAligned) SuccessGreen else MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = stringResource(R.string.qibla_from_north),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Heading & Distance to Makkah cards
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MetricCard(
                label = stringResource(R.string.qibla_heading_label),
                value = "${compassReading.azimuthTrueNorth.roundToInt()}°",
                forceLtrValue = true,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = stringResource(R.string.qibla_distance_label),
                value = stringResource(R.string.qibla_distance_km, formattedDistance),
                forceLtrValue = false,
                modifier = Modifier.weight(1f)
            )
        }

        // Calibration or sensor hint
        if (!compassReading.sensorAvailable ||
            compassReading.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WarningAmber.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = WarningAmber
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (!compassReading.sensorAvailable) {
                            stringResource(R.string.qibla_no_sensor_help, qiblaDegrees.roundToInt())
                        } else {
                            stringResource(R.string.qibla_calibration_tip)
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            Text(
                text = stringResource(R.string.qibla_flat_tip),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun QiblaCompassDial(
    azimuth: Float,
    qiblaBearing: Float,
    isAligned: Boolean,
    primaryColor: Color,
    surfaceColor: Color,
    outlineColor: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f - 10.dp.toPx()

        drawCircle(
            color = if (isAligned) SuccessGreen.copy(alpha = 0.22f) else surfaceColor,
            radius = radius + 6.dp.toPx(),
            center = center
        )
        drawCircle(
            color = if (isAligned) SuccessGreen else outlineColor.copy(alpha = 0.5f),
            radius = radius,
            center = center,
            style = Stroke(width = if (isAligned) 4.dp.toPx() else 2.dp.toPx())
        )

        val topNotch = Path().apply {
            moveTo(center.x, center.y - radius - 10.dp.toPx())
            lineTo(center.x - 7.dp.toPx(), center.y - radius + 2.dp.toPx())
            lineTo(center.x + 7.dp.toPx(), center.y - radius + 2.dp.toPx())
            close()
        }
        drawPath(topNotch, color = if (isAligned) SuccessGreen else primaryColor)

        rotate(degrees = -azimuth, pivot = center) {
            for (deg in 0 until 360 step 10) {
                val isCardinal = deg % 90 == 0
                val isMajor = deg % 30 == 0
                val tickLen = when {
                    isCardinal -> 16.dp.toPx()
                    isMajor -> 10.dp.toPx()
                    else -> 5.dp.toPx()
                }
                val rad = Math.toRadians((deg - 90).toDouble())
                val start = Offset(
                    x = center.x + (radius - tickLen) * cos(rad).toFloat(),
                    y = center.y + (radius - tickLen) * sin(rad).toFloat()
                )
                val end = Offset(
                    x = center.x + (radius - 2.dp.toPx()) * cos(rad).toFloat(),
                    y = center.y + (radius - 2.dp.toPx()) * sin(rad).toFloat()
                )
                drawLine(
                    color = when {
                        deg == 0 -> Color(0xFFD64545)
                        isCardinal -> primaryColor
                        else -> outlineColor.copy(alpha = 0.7f)
                    },
                    start = start,
                    end = end,
                    strokeWidth = if (isCardinal) 3.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            rotate(degrees = qiblaBearing, pivot = center) {
                val tipY = center.y - radius + 20.dp.toPx()
                val baseY = center.y - radius * 0.42f
                val arrowPath = Path().apply {
                    moveTo(center.x, tipY)
                    lineTo(center.x - 12.dp.toPx(), baseY)
                    lineTo(center.x, baseY - 10.dp.toPx())
                    lineTo(center.x + 12.dp.toPx(), baseY)
                    close()
                }
                drawPath(
                    path = arrowPath,
                    color = if (isAligned) SuccessGreen else GoldAccent
                )
                drawCircle(
                    color = Color(0xFF1A1A1A),
                    radius = 7.dp.toPx(),
                    center = Offset(center.x, tipY + 14.dp.toPx())
                )
                drawCircle(
                    color = GoldAccent,
                    radius = 7.dp.toPx(),
                    center = Offset(center.x, tipY + 14.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    forceLtrValue: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.wrapContentHeight()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (forceLtrValue) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun shortestAngleDiff(target: Float, current: Float): Float {
    var diff = (target - current) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return diff
}
