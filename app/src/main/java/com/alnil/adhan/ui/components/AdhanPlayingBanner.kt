package com.alnil.adhan.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alnil.adhan.R
import com.alnil.adhan.model.PrayerType
import com.alnil.adhan.service.AdhanPlaybackState
import com.alnil.adhan.ui.theme.DangerRed

@Composable
fun AdhanPlayingBanner(
    playbackState: AdhanPlaybackState,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = playbackState.isPlaying,
        enter = expandVertically(),
        exit = shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val prayerName = playbackState.prayerType?.let { prayerNameRes(it) }
                            ?.let { stringResource(it) }
                            ?: ""
                        val label = when {
                            playbackState.isIqamah && playbackState.isTest ->
                                stringResource(R.string.notification_test_iqamah_title)
                            playbackState.isIqamah ->
                                stringResource(R.string.notification_iqamah_title, prayerName)
                            playbackState.isTest ->
                                stringResource(R.string.notification_test_adhan_title)
                            else ->
                                stringResource(R.string.notification_adhan_title, prayerName)
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(
                                if (playbackState.isIqamah) {
                                    R.string.iqamah_playing_now
                                } else {
                                    R.string.adhan_playing_now
                                }
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
                Button(
                    onClick = onStopClick,
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.StopCircle,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (playbackState.isIqamah) {
                                R.string.action_dismiss_iqamah
                            } else {
                                R.string.action_stop_adhan
                            }
                        )
                    )
                }
            }
        }
    }
}

fun prayerNameRes(type: PrayerType): Int = when (type) {
    PrayerType.FAJR -> R.string.prayer_fajr
    PrayerType.SUNRISE -> R.string.prayer_sunrise
    PrayerType.DHUHR -> R.string.prayer_dhuhr
    PrayerType.ASR -> R.string.prayer_asr
    PrayerType.MAGHRIB -> R.string.prayer_maghrib
    PrayerType.ISHA -> R.string.prayer_isha
}
