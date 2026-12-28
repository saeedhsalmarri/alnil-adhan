package com.alnil.adhan.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alnil.adhan.R
import com.alnil.adhan.domain.PrayerTimeCalculator
import com.alnil.adhan.model.PrayerTimeEntry
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.model.ThemeMode
import com.alnil.adhan.ui.AdhanUiState
import com.alnil.adhan.ui.components.prayerNameRes
import com.alnil.adhan.ui.theme.GoldAccent
import com.alnil.adhan.ui.theme.HeroEmeraldEnd
import com.alnil.adhan.ui.theme.HeroEmeraldStart
import com.alnil.adhan.ui.theme.WarningAmber
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: AdhanUiState,
    onOpenCityPicker: () -> Unit,
    onRefreshGps: () -> Unit,
    onToggleTheme: () -> Unit,
    onTogglePrayerEnabled: (PrayerType, Boolean) -> Unit,
    onFixPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val locale: Locale = configuration.locales[0] ?: Locale.getDefault()
    val isArabicScript = locale.language.lowercase(Locale.ROOT) in setOf("ar", "ur", "fa")
    val zoneId = remember { ZoneId.systemDefault() }
    val todayDate = remember(uiState.now) { uiState.now.atZone(zoneId).toLocalDate() }

    val hijriSuffix = stringResource(R.string.hijri_era_suffix)
    val hijriText = remember(todayDate, locale, hijriSuffix) {
        PrayerTimeCalculator.formatHijriDate(todayDate, locale, hijriSuffix)
    }
    val gregorianText = remember(todayDate, locale) {
        PrayerTimeCalculator.formatGregorianDate(todayDate, locale)
    }
    val timeFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("hh:mm a", locale).withZone(zoneId)
    }

    val schedule = uiState.schedule

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Compact Top Bar: Location pill + GPS refresh + Quick Theme toggle
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenCityPicker)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.preferences.useGpsLocation) {
                                Icons.Rounded.MyLocation
                            } else {
                                Icons.Rounded.LocationOn
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = uiState.preferences.displayCityName(isArabicScript),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRefreshGps, enabled = !uiState.isFetchingGps) {
                        if (uiState.isFetchingGps) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = stringResource(R.string.location_use_gps_now),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (uiState.preferences.themeMode == ThemeMode.DARK) {
                                Icons.Rounded.LightMode
                            } else {
                                Icons.Rounded.DarkMode
                            },
                            contentDescription = stringResource(R.string.settings_theme_title),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Hero Card: Next Prayer + Tabular LTR Countdown + Hijri/Gregorian Date
        if (schedule != null && schedule.nextPrayer != null) {
            item {
                NextPrayerHeroCard(
                    nextPrayer = schedule.nextPrayer,
                    previousPrayerTime = schedule.previousPrayerTime,
                    isTomorrow = schedule.isNextPrayerTomorrow,
                    now = uiState.now,
                    formattedNextTime = timeFormatter.format(schedule.nextPrayer.time),
                    hijriText = hijriText,
                    gregorianText = gregorianText
                )
            }
        }

        // Permission reminder banner when critical reliability permissions are missing
        if (!uiState.permissionStatus.allCriticalGranted) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = WarningAmber.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.home_permissions_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onFixPermissions) {
                            Text(
                                text = stringResource(R.string.action_setup),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Section Header: Daily Timetable + Calculation Method
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_today_timetable),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = methodLabel(uiState.preferences.calculationMethod.key),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Compact Daily Prayer Timetable rows
        if (schedule != null) {
            items(schedule.entries, key = { it.type.id }) { entry ->
                val isNext = !schedule.isNextPrayerTomorrow &&
                    schedule.nextPrayer?.type == entry.type
                PrayerTimetableRow(
                    entry = entry,
                    formattedTime = timeFormatter.format(entry.time),
                    isHighlighted = isNext,
                    onToggleEnabled = { enabled -> onTogglePrayerEnabled(entry.type, enabled) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun NextPrayerHeroCard(
    nextPrayer: PrayerTimeEntry,
    previousPrayerTime: Instant?,
    isTomorrow: Boolean,
    now: Instant,
    formattedNextTime: String,
    hijriText: String,
    gregorianText: String
) {
    val remaining = Duration.between(now, nextPrayer.time).coerceAtLeast(Duration.ZERO)
    val hours = remaining.toHours()
    val minutes = (remaining.toMinutes() % 60)
    val seconds = (remaining.seconds % 60)
    val countdownString = String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)

    val progress = remember(now, nextPrayer.time, previousPrayerTime) {
        if (previousPrayerTime == null) {
            0f
        } else {
            val totalSec = Duration.between(previousPrayerTime, nextPrayer.time).seconds
                .coerceAtLeast(1L)
            val elapsedSec = Duration.between(previousPrayerTime, now).seconds
                .coerceIn(0L, totalSec)
            elapsedSec.toFloat() / totalSec.toFloat()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .clip(RoundedCornerShape(24.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(HeroEmeraldStart, HeroEmeraldEnd)
                )
            )
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isTomorrow) {
                        stringResource(R.string.home_next_prayer_tomorrow)
                    } else {
                        stringResource(R.string.home_next_prayer)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldAccent,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = formattedNextTime,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = stringResource(prayerNameRes(nextPrayer.type)),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )

            // Keep HH:MM:SS strictly LTR and tabular in all 12 languages including RTL scripts
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = countdownString,
                    style = MaterialTheme.typography.displayMedium,
                    color = GoldAccent,
                    maxLines = 1
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = GoldAccent,
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            // Gregorian + Hijri dates inside hero card for clean one-handed glanceability
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (hijriText.isNotBlank()) {
                    Text(
                        text = hijriText,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = gregorianText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PrayerTimetableRow(
    entry: PrayerTimeEntry,
    formattedTime: String,
    isHighlighted: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    val containerColor = if (isHighlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isHighlighted) 2.dp else 0.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isHighlighted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
            ) {
                Icon(
                    imageVector = prayerIcon(entry.type),
                    contentDescription = null,
                    tint = if (isHighlighted) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(prayerNameRes(entry.type)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isHighlighted) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.offsetMinutes != 0) {
                        val signedValue = if (entry.offsetMinutes > 0) {
                            "+${entry.offsetMinutes}"
                        } else {
                            "${entry.offsetMinutes}"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.offset_badge_format, signedValue),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (!entry.type.isAlarmEligible) {
                    Text(
                        text = stringResource(R.string.prayer_sunrise_info),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                    color = if (isHighlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1
                )
            }

            if (entry.type.isAlarmEligible) {
                IconButton(onClick = { onToggleEnabled(!entry.isEnabled) }) {
                    Icon(
                        imageVector = if (entry.isEnabled) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.NotificationsOff
                        },
                        contentDescription = stringResource(R.string.prayer_toggle_adhan),
                        tint = if (entry.isEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        }
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }
    }
}

private fun prayerIcon(type: PrayerType): ImageVector = when (type) {
    PrayerType.FAJR -> Icons.Rounded.WbTwilight
    PrayerType.SUNRISE -> Icons.Rounded.WbSunny
    PrayerType.DHUHR -> Icons.Rounded.WbSunny
    PrayerType.ASR -> Icons.Rounded.WbSunny
    PrayerType.MAGHRIB -> Icons.Rounded.WbTwilight
    PrayerType.ISHA -> Icons.Rounded.NightsStay
}

@Composable
private fun methodLabel(key: String): String = when (key) {
    "uae_dubai" -> stringResource(R.string.method_uae_dubai)
    "umm_al_qura" -> stringResource(R.string.method_umm_al_qura)
    else -> stringResource(R.string.method_mwl)
}
