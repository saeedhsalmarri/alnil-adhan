package com.alnil.adhan.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alnil.adhan.R
import com.alnil.adhan.data.UserPreferences
import com.alnil.adhan.model.AudioChannelMode
import com.alnil.adhan.model.FridayIqamahMode
import com.alnil.adhan.model.IqamahSoundMode
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.service.AdhanPlaybackService
import com.alnil.adhan.ui.AdhanUiState
import com.alnil.adhan.ui.theme.DangerRed

/**
 * Generous, full-width stacked Iqamah (إقامة الصلاة) settings section designed to stay
 * readable without truncation or vertical word breaking across all 12 languages and large
 * Samsung One UI font scales.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IqamahSettingsCard(
    uiState: AdhanUiState,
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
    val context = LocalContext.current
    val hasTakbirClip = remember(context) {
        AdhanPlaybackService.isTakbirClipAvailable(context)
    }

    val hasNonDefaultDelays = prefs.iqamahFajrDelay != UserPreferences.DEFAULT_IQAMAH_FAJR_MINUTES ||
        prefs.iqamahDhuhrDelay != UserPreferences.DEFAULT_IQAMAH_DHUHR_MINUTES ||
        prefs.iqamahAsrDelay != UserPreferences.DEFAULT_IQAMAH_ASR_MINUTES ||
        prefs.iqamahMaghribDelay != UserPreferences.DEFAULT_IQAMAH_MAGHRIB_MINUTES ||
        prefs.iqamahIshaDelay != UserPreferences.DEFAULT_IQAMAH_ISHA_MINUTES ||
        prefs.iqamahFridayDelay != UserPreferences.DEFAULT_IQAMAH_FRIDAY_MINUTES

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // Card Title + Optional Reset Defaults button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.iqamah_section_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (prefs.iqamahEnabled && hasNonDefaultDelays) {
                    TextButton(onClick = onResetIqamahDelays) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.action_reset))
                    }
                }
            }

            // 1. Master Toggle: تنبيه إقامة الصلاة
            IqamahSwitchCard(
                title = stringResource(R.string.iqamah_master_toggle_title),
                description = stringResource(R.string.iqamah_master_toggle_desc),
                checked = prefs.iqamahEnabled,
                onCheckedChange = onIqamahEnabledChange
            )

            if (prefs.iqamahEnabled) {
                // 2. Display Countdown Toggle: إظهار عداد الإقامة في الشاشة الرئيسية والودجت
                IqamahSwitchCard(
                    title = stringResource(R.string.iqamah_show_countdown_title),
                    description = stringResource(R.string.iqamah_show_countdown_desc),
                    checked = prefs.showIqamahCountdown,
                    onCheckedChange = onShowIqamahCountdownChange
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // 3. Per-Prayer Delays (0..60 min) — Stacked 2-line rows for large font safety
                Text(
                    text = stringResource(R.string.iqamah_delays_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.iqamah_delays_section_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PrayerType.alarmPrayers.forEach { prayer ->
                    val enabled = prefs.isIqamahEnabledFor(prayer)
                    val delayMin = prefs.iqamahDelayMinutesFor(prayer)
                    IqamahPrayerDelayRow(
                        prayerName = stringResource(prayerNameRes(prayer)),
                        enabled = enabled,
                        delayMinutes = delayMin,
                        onEnabledChange = { onIqamahPrayerEnabledChange(prayer, it) },
                        onDecrease = { onAdjustIqamahDelay(prayer, -1) },
                        onIncrease = { onAdjustIqamahDelay(prayer, +1) }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // 4. Friday (Jumu'ah) Dhuhr Handling
                Text(
                    text = stringResource(R.string.iqamah_friday_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                IqamahRadioOptionCard(
                    title = stringResource(R.string.iqamah_friday_skip_title),
                    description = stringResource(R.string.iqamah_friday_skip_desc),
                    selected = prefs.iqamahFridayMode == FridayIqamahMode.SKIP,
                    onClick = { onIqamahFridayModeChange(FridayIqamahMode.SKIP) }
                )

                IqamahRadioOptionCard(
                    title = stringResource(R.string.iqamah_friday_custom_title),
                    description = stringResource(R.string.iqamah_friday_custom_desc),
                    selected = prefs.iqamahFridayMode == FridayIqamahMode.CUSTOM_DELAY,
                    onClick = { onIqamahFridayModeChange(FridayIqamahMode.CUSTOM_DELAY) }
                )

                if (prefs.iqamahFridayMode == FridayIqamahMode.CUSTOM_DELAY) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.iqamah_friday_delay_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IqamahMinuteStepper(
                                minutes = prefs.iqamahFridayDelay,
                                enabled = true,
                                onDecrease = { onAdjustIqamahFridayDelay(-1) },
                                onIncrease = { onAdjustIqamahFridayDelay(+1) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // 5. Iqamah Sound & Alert Modes (4 selectable options)
                Text(
                    text = stringResource(R.string.iqamah_sound_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                IqamahRadioOptionCard(
                    title = stringResource(R.string.iqamah_sound_vocal_title),
                    description = stringResource(R.string.iqamah_sound_vocal_desc),
                    selected = prefs.iqamahSoundMode == IqamahSoundMode.VOCAL_IQAMAH,
                    onClick = { onIqamahSoundModeChange(IqamahSoundMode.VOCAL_IQAMAH) }
                )

                if (hasTakbirClip) {
                    IqamahRadioOptionCard(
                        title = stringResource(R.string.iqamah_sound_takbir_title),
                        description = stringResource(R.string.iqamah_sound_takbir_desc),
                        selected = prefs.iqamahSoundMode == IqamahSoundMode.TAKBIR_CLIP,
                        onClick = { onIqamahSoundModeChange(IqamahSoundMode.TAKBIR_CLIP) }
                    )
                }

                IqamahCustomMp3OptionCard(
                    selected = prefs.iqamahSoundMode == IqamahSoundMode.CUSTOM_MP3,
                    customFileName = prefs.customIqamahAudioName,
                    onSelect = { onIqamahSoundModeChange(IqamahSoundMode.CUSTOM_MP3) },
                    onPickMp3 = onPickIqamahMp3,
                    onClearMp3 = onClearIqamahMp3
                )

                IqamahRadioOptionCard(
                    title = stringResource(R.string.iqamah_sound_vibrate_title),
                    description = stringResource(R.string.iqamah_sound_vibrate_desc),
                    selected = prefs.iqamahSoundMode == IqamahSoundMode.VIBRATE_ONLY,
                    onClick = { onIqamahSoundModeChange(IqamahSoundMode.VIBRATE_ONLY) }
                )

                // Shared Audio Channel selector (Alarm vs Media)
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.settings_audio_channel_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val channels = listOf(
                            AudioChannelMode.ALARM to R.string.audio_channel_alarm,
                            AudioChannelMode.MEDIA to R.string.audio_channel_media
                        )
                        channels.forEachIndexed { index, (mode, labelRes) ->
                            val selected = prefs.audioChannelMode == mode
                            SegmentedButton(
                                selected = selected,
                                onClick = { onAudioChannelChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, channels.size),
                                icon = {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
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
                    Text(
                        text = stringResource(
                            if (prefs.audioChannelMode == AudioChannelMode.ALARM) {
                                R.string.audio_channel_alarm_desc
                            } else {
                                R.string.audio_channel_media_desc
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 6. Test Iqamah Alert button directly underneath
                if (uiState.playbackState.isPlaying && uiState.playbackState.isIqamah) {
                    Button(
                        onClick = onStopPlayback,
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_dismiss_iqamah),
                            maxLines = 2,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    FilledTonalButton(
                        onClick = onTestIqamahAlert,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.iqamah_test_alert_button),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IqamahSwitchCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun IqamahPrayerDelayRow(
    prayerName: String,
    enabled: Boolean,
    delayMinutes: Int,
    onEnabledChange: (Boolean) -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = prayerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange
                )
            }

            if (enabled) {
                IqamahMinuteStepper(
                    minutes = delayMinutes,
                    enabled = true,
                    onDecrease = onDecrease,
                    onIncrease = onIncrease
                )
            }
        }
    }
}

@Composable
private fun IqamahMinuteStepper(
    minutes: Int,
    enabled: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.iqamah_after_adhan_label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = onDecrease,
                enabled = enabled && minutes > UserPreferences.MIN_IQAMAH_DELAY_MINUTES,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = stringResource(R.string.offset_decrease_cd)
                )
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = stringResource(R.string.offset_minutes_value, minutes.toString()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            FilledTonalIconButton(
                onClick = onIncrease,
                enabled = enabled && minutes < UserPreferences.MAX_IQAMAH_DELAY_MINUTES,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.offset_increase_cd)
                )
            }
        }
    }
}

@Composable
private fun IqamahRadioOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun IqamahCustomMp3OptionCard(
    selected: Boolean,
    customFileName: String?,
    onSelect: () -> Unit,
    onPickMp3: () -> Unit,
    onClearMp3: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                RadioButton(
                    selected = selected,
                    onClick = onSelect
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.iqamah_sound_custom_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.iqamah_sound_custom_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!customFileName.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = customFileName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IconButton(
                            onClick = onClearMp3,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onPickMp3,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.iqamah_import_mp3_button),
                    maxLines = 2,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
