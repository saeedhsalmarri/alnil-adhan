package com.alnil.adhan.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.alnil.adhan.R
import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.model.AppLanguage
import com.alnil.adhan.model.AudioChannelMode
import com.alnil.adhan.model.CalculationMethodOption
import com.alnil.adhan.model.FridayIqamahMode
import com.alnil.adhan.model.IqamahSoundMode
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.model.ThemeMode
import com.alnil.adhan.ui.AdhanUiState
import com.alnil.adhan.ui.components.IqamahSettingsCard
import com.alnil.adhan.ui.components.prayerNameRes
import com.alnil.adhan.ui.theme.SuccessGreen
import com.alnil.adhan.ui.theme.WarningAmber
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: AdhanUiState,
    onOpenLanguageSheet: () -> Unit,
    onOpenCityPicker: () -> Unit,
    onRefreshGps: () -> Unit,
    onCalculationMethodChange: (CalculationMethodOption) -> Unit,
    onAdjustOffset: (PrayerType, Int) -> Unit,
    onResetOffsets: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onReopenOnboarding: () -> Unit,
    onIqamahEnabledChange: (Boolean) -> Unit,
    onShowIqamahCountdownChange: (Boolean) -> Unit,
    onIqamahPrayerEnabledChange: (PrayerType, Boolean) -> Unit,
    onAdjustIqamahDelay: (PrayerType, Int) -> Unit,
    onResetIqamahDelays: () -> Unit,
    onIqamahFridayModeChange: (FridayIqamahMode) -> Unit,
    onAdjustIqamahFridayDelay: (Int) -> Unit,
    onIqamahSoundModeChange: (IqamahSoundMode) -> Unit,
    onPickIqamahMp3: () -> Unit,
    onClearIqamahMp3: () -> Unit,
    onAudioChannelChange: (AudioChannelMode) -> Unit,
    onTestIqamahAlert: () -> Unit,
    onStopPlayback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0] ?: Locale.getDefault()
    val isArabicScript = locale.language.lowercase(Locale.ROOT) in setOf("ar", "ur", "fa")

    val currentLanguageDisplay = if (prefs.appLanguage == AppLanguage.SYSTEM) {
        "${prefs.appLanguage.flagEmoji} ${stringResource(R.string.language_system_default)}"
    } else {
        "${prefs.appLanguage.flagEmoji} ${prefs.appLanguage.nativeName}"
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // 1. Appearance & Language (Language Selector Sheet + Theme Toggle)
        item {
            SettingsCard(title = stringResource(R.string.settings_appearance_title)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenLanguageSheet)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_language_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = currentLanguageDisplay,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.settings_theme_title),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val themes = listOf(
                        ThemeMode.SYSTEM to R.string.theme_system,
                        ThemeMode.LIGHT to R.string.theme_light,
                        ThemeMode.DARK to R.string.theme_dark
                    )
                    themes.forEachIndexed { index, (mode, labelRes) ->
                        val selected = prefs.themeMode == mode
                        SegmentedButton(
                            selected = selected,
                            onClick = { onThemeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, themes.size),
                            icon = {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 2,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // 2. Location & Calculation Method
        item {
            SettingsCard(title = stringResource(R.string.settings_location_calc_title)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = prefs.displayCityName(isArabicScript),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (prefs.useGpsLocation) {
                                stringResource(R.string.location_mode_gps)
                            } else {
                                stringResource(R.string.location_mode_manual)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalButton(
                            onClick = onRefreshGps,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.action_gps),
                                maxLines = 2,
                                textAlign = TextAlign.Center
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenCityPicker,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.action_city),
                                maxLines = 2,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Text(
                    text = stringResource(R.string.settings_method_label),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(4.dp))

                val methods = listOf(
                    CalculationMethodOption.UAE_DUBAI to R.string.method_uae_dubai,
                    CalculationMethodOption.UMM_AL_QURA to R.string.method_umm_al_qura,
                    CalculationMethodOption.MUSLIM_WORLD_LEAGUE to R.string.method_mwl
                )
                methods.forEach { (option, resId) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCalculationMethodChange(option) }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = prefs.calculationMethod == option,
                            onClick = { onCalculationMethodChange(option) }
                        )
                        Text(
                            text = stringResource(resId),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }

        // 3. Iqamah (إقامة الصلاة) Alerts & Countdown
        item {
            IqamahSettingsCard(
                uiState = uiState,
                onIqamahEnabledChange = onIqamahEnabledChange,
                onShowIqamahCountdownChange = onShowIqamahCountdownChange,
                onIqamahPrayerEnabledChange = onIqamahPrayerEnabledChange,
                onAdjustIqamahDelay = onAdjustIqamahDelay,
                onResetIqamahDelays = onResetIqamahDelays,
                onIqamahFridayModeChange = onIqamahFridayModeChange,
                onAdjustIqamahFridayDelay = onAdjustIqamahFridayDelay,
                onIqamahSoundModeChange = onIqamahSoundModeChange,
                onPickIqamahMp3 = onPickIqamahMp3,
                onClearIqamahMp3 = onClearIqamahMp3,
                onAudioChannelChange = onAudioChannelChange,
                onTestIqamahAlert = onTestIqamahAlert,
                onStopPlayback = onStopPlayback
            )
        }

        // 4. Per-Prayer Minute Offsets (-10 to +10)
        item {
            val hasAnyOffset = PrayerType.alarmPrayers.any { prefs.offsetFor(it) != 0 }
            SettingsCard(
                title = stringResource(R.string.settings_offsets_title),
                headerAction = if (hasAnyOffset) {
                    {
                        TextButton(onClick = onResetOffsets) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.action_reset))
                        }
                    }
                } else null
            ) {
                Text(
                    text = stringResource(R.string.settings_offsets_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                PrayerType.alarmPrayers.forEachIndexed { idx, prayer ->
                    val offset = prefs.offsetFor(prayer)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(prayerNameRes(prayer)),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalIconButton(
                            onClick = { onAdjustOffset(prayer, -1) },
                            enabled = offset > UserPreferences.MIN_OFFSET_MINUTES,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.offset_decrease_cd)
                            )
                        }
                        val formattedOffset = if (offset > 0) "+$offset" else "$offset"
                        Text(
                            text = stringResource(R.string.offset_minutes_value, formattedOffset),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        FilledTonalIconButton(
                            onClick = { onAdjustOffset(prayer, +1) },
                            enabled = offset < UserPreferences.MAX_OFFSET_MINUTES,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.offset_increase_cd)
                            )
                        }
                    }
                    if (idx < PrayerType.alarmPrayers.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    }
                }
            }
        }

        // 4. Permissions & Samsung One UI Reliability
        item {
            val perms = uiState.permissionStatus
            SettingsCard(title = stringResource(R.string.settings_permissions_title)) {
                PermissionStatusRow(
                    label = stringResource(R.string.perm_notifications_title),
                    granted = perms.notificationsGranted,
                    onFix = onRequestNotifications
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                PermissionStatusRow(
                    label = stringResource(R.string.perm_location_title),
                    granted = perms.locationGranted,
                    onFix = onRequestLocation
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                PermissionStatusRow(
                    label = stringResource(R.string.perm_exact_alarm_title),
                    granted = perms.exactAlarmGranted,
                    onFix = onRequestExactAlarm
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                PermissionStatusRow(
                    label = stringResource(R.string.perm_battery_title),
                    granted = perms.batteryOptimizationIgnored,
                    onFix = onRequestBatteryUnrestricted
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.samsung_oneui_guide_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.samsung_oneui_guide_steps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onRequestBatteryUnrestricted,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = stringResource(R.string.action_disable_battery_opt),
                                    maxLines = 2,
                                    textAlign = TextAlign.Center
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenAppInfo,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = stringResource(R.string.action_app_info),
                                    maxLines = 2,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onReopenOnboarding,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.settings_open_onboarding),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                headerAction?.invoke()
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onFix: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (granted) SuccessGreen else WarningAmber,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        if (granted) {
            Text(
                text = stringResource(R.string.status_granted),
                style = MaterialTheme.typography.labelLarge,
                color = SuccessGreen
            )
        } else {
            TextButton(onClick = onFix) {
                Text(text = stringResource(R.string.action_fix))
            }
        }
    }
}
