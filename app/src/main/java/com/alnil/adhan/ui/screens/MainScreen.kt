package com.alnil.adhan.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alnil.adhan.R
import com.alnil.adhan.ui.AdhanUiState
import com.alnil.adhan.ui.AdhanViewModel
import com.alnil.adhan.ui.UiMessageType
import com.alnil.adhan.ui.components.AdhanPlayingBanner
import com.alnil.adhan.ui.components.CityPickerDialog
import com.alnil.adhan.ui.components.LanguageSelectorSheet
import com.alnil.adhan.util.PermissionUtils
import java.util.Locale

private data class BottomTabSpec(
    val index: Int,
    val icon: ImageVector,
    val labelRes: Int
)

@Composable
fun MainScreen(
    uiState: AdhanUiState,
    viewModel: AdhanViewModel
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0] ?: Locale.getDefault()
    val isArabicScript = locale.language.lowercase(Locale.ROOT) in setOf("ar", "ur", "fa")

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showCityPicker by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionStatus()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        viewModel.refreshPermissionStatus()
        if (result.values.any { it }) {
            viewModel.refreshGpsLocation()
        }
    }

    val standardMp3Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomAudio(uri, isFajr = false)
        }
    }

    val fajrMp3Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomAudio(uri, isFajr = true)
        }
    }

    val iqamahMp3Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomIqamahAudio(uri)
        }
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.startActivity(PermissionUtils.buildNotificationSettingsIntent(context))
        }
    }

    val requestLocation: () -> Unit = {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )
    }

    val requestGpsOrAskPermission: () -> Unit = {
        if (PermissionUtils.hasLocationPermission(context)) {
            viewModel.refreshGpsLocation()
        } else {
            requestLocation()
        }
    }

    val requestExactAlarm: () -> Unit = {
        context.startActivity(PermissionUtils.buildExactAlarmSettingsIntent(context))
    }

    val requestBatteryUnrestricted: () -> Unit = {
        context.startActivity(PermissionUtils.buildRequestIgnoreBatteryOptimizationIntent(context))
    }

    val openAppInfo: () -> Unit = {
        context.startActivity(PermissionUtils.buildAppDetailsIntent(context))
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { messageType ->
            val text = when (messageType) {
                UiMessageType.GPS_UPDATED -> context.getString(R.string.msg_gps_updated)
                UiMessageType.GPS_FAILED -> context.getString(R.string.msg_gps_failed)
                UiMessageType.CUSTOM_AUDIO_IMPORTED -> context.getString(R.string.msg_audio_imported)
                UiMessageType.CUSTOM_AUDIO_FAILED -> context.getString(R.string.msg_audio_import_failed)
                UiMessageType.TEST_ADHAN_SCHEDULED -> context.getString(R.string.msg_test_adhan_scheduled)
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    if (uiState.isLoaded && uiState.showOnboardingOverlay) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            OnboardingScreen(
                permissionStatus = uiState.permissionStatus,
                onRequestNotifications = requestNotifications,
                onRequestLocation = requestLocation,
                onRequestExactAlarm = requestExactAlarm,
                onRequestBatteryUnrestricted = requestBatteryUnrestricted,
                onOpenAppInfoForSamsung = openAppInfo,
                onContinue = { viewModel.completeOnboarding() },
                modifier = Modifier.padding(padding)
            )
        }
        return
    }

    val tabs = remember {
        listOf(
            BottomTabSpec(0, Icons.Rounded.AccessTimeFilled, R.string.nav_prayers),
            BottomTabSpec(1, Icons.Rounded.Explore, R.string.nav_qibla),
            BottomTabSpec(2, Icons.Rounded.GraphicEq, R.string.nav_audio),
            BottomTabSpec(3, Icons.Rounded.Settings, R.string.nav_settings)
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AlNilBottomNavigationBar(
                tabs = tabs,
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AdhanPlayingBanner(
                playbackState = uiState.playbackState,
                onStopClick = { viewModel.stopAdhan() }
            )

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> HomeScreen(
                        uiState = uiState,
                        onOpenCityPicker = { showCityPicker = true },
                        onRefreshGps = requestGpsOrAskPermission,
                        onToggleTheme = { viewModel.toggleLightDarkQuick() },
                        onTogglePrayerEnabled = { prayer, enabled ->
                            viewModel.togglePrayerEnabled(prayer, enabled)
                        },
                        onFixPermissions = { viewModel.reopenOnboarding() }
                    )
                    1 -> QiblaScreen(uiState = uiState)
                    2 -> AudioScreen(
                        uiState = uiState,
                        onScheduleTestAdhan10s = { viewModel.scheduleTestAdhanIn10Seconds() },
                        onCancelTestAdhan = { viewModel.cancelTestAdhan() },
                        onPreviewAdhan = { prayer -> viewModel.previewAdhan(prayer) },
                        onStopAdhan = { viewModel.stopAdhan() },
                        onPlaybackModeChange = { viewModel.setPlaybackMode(it) },
                        onTestCurrentMode = { viewModel.testCurrentPlaybackMode() },
                        onAudioChannelChange = { viewModel.setAudioChannelMode(it) },
                        onPickStandardMp3 = {
                            standardMp3Picker.launch(arrayOf("audio/mpeg", "audio/*"))
                        },
                        onClearStandardMp3 = { viewModel.clearCustomAudio(isFajr = false) },
                        onPickFajrMp3 = {
                            fajrMp3Picker.launch(arrayOf("audio/mpeg", "audio/*"))
                        },
                        onClearFajrMp3 = { viewModel.clearCustomAudio(isFajr = true) }
                    )
                    else -> SettingsScreen(
                        uiState = uiState,
                        onOpenLanguageSheet = { showLanguageSheet = true },
                        onOpenCityPicker = { showCityPicker = true },
                        onRefreshGps = requestGpsOrAskPermission,
                        onCalculationMethodChange = { viewModel.setCalculationMethod(it) },
                        onAdjustOffset = { prayer, delta -> viewModel.adjustPrayerOffset(prayer, delta) },
                        onResetOffsets = { viewModel.resetAllOffsets() },
                        onThemeChange = { viewModel.setThemeMode(it) },
                        onRequestNotifications = requestNotifications,
                        onRequestLocation = requestLocation,
                        onRequestExactAlarm = requestExactAlarm,
                        onRequestBatteryUnrestricted = requestBatteryUnrestricted,
                        onOpenAppInfo = openAppInfo,
                        onReopenOnboarding = { viewModel.reopenOnboarding() },
                        onIqamahEnabledChange = { viewModel.setIqamahEnabled(it) },
                        onShowIqamahCountdownChange = { viewModel.setShowIqamahCountdown(it) },
                        onIqamahPrayerEnabledChange = { prayer, enabled ->
                            viewModel.setIqamahPrayerEnabled(prayer, enabled)
                        },
                        onAdjustIqamahDelay = { prayer, delta ->
                            viewModel.adjustIqamahDelay(prayer, delta)
                        },
                        onResetIqamahDelays = { viewModel.resetIqamahDelays() },
                        onIqamahFridayModeChange = { viewModel.setIqamahFridayMode(it) },
                        onAdjustIqamahFridayDelay = { viewModel.adjustIqamahFridayDelay(it) },
                        onIqamahSoundModeChange = { viewModel.setIqamahSoundMode(it) },
                        onPickIqamahMp3 = {
                            iqamahMp3Picker.launch(arrayOf("audio/mpeg", "audio/*"))
                        },
                        onClearIqamahMp3 = { viewModel.clearCustomIqamahAudio() },
                        onAudioChannelChange = { viewModel.setAudioChannelMode(it) },
                        onTestIqamahAlert = { viewModel.testIqamahAlert() },
                        onStopPlayback = { viewModel.stopAdhan() }
                    )
                }
            }
        }
    }

    if (showCityPicker) {
        CityPickerDialog(
            selectedCityId = uiState.preferences.cityPresetId,
            currentLat = uiState.preferences.latitude,
            currentLon = uiState.preferences.longitude,
            isArabic = isArabicScript,
            onDismiss = { showCityPicker = false },
            onSelectCity = { viewModel.selectManualCity(it) },
            onSaveCustomCoords = { lat, lon, label ->
                viewModel.setCustomCoordinates(lat, lon, label)
            },
            onRequestGps = requestGpsOrAskPermission
        )
    }

    if (showLanguageSheet) {
        LanguageSelectorSheet(
            selectedLanguage = uiState.preferences.appLanguage,
            onSelectLanguage = { viewModel.setAppLanguage(it) },
            onDismiss = { showLanguageSheet = false }
        )
    }
}

/**
 * Custom Material 3 bottom navigation bar with generous horizontal label width and
 * automatic font-size fitting so all 4 localized labels (including Arabic "الإعدادات",
 * German "Optionen", French "Réglages", etc.) render without ellipsis even at large
 * Samsung system font scales.
 */
@Composable
private fun AlNilBottomNavigationBar(
    tabs: List<BottomTabSpec>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        color = NavigationBarDefaults.containerColor,
        tonalElevation = NavigationBarDefaults.Elevation,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            tabs.forEach { tab ->
                val selected = selectedTab == tab.index
                val label = stringResource(tab.labelRes)
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectTab(tab.index) }
                        )
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(56.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    Color.Transparent
                                }
                            )
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = label,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    AutoFitNavLabel(
                        text = label,
                        selected = selected
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoFitNavLabel(
    text: String,
    selected: Boolean
) {
    var fontSizeSp by remember(text) { mutableStateOf(11.5f) }
    val color = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp + 2f).sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        ),
        maxLines = 1,
        softWrap = false,
        textAlign = TextAlign.Center,
        onTextLayout = { result ->
            if (result.didOverflowWidth && fontSizeSp > 8.0f) {
                fontSizeSp = (fontSizeSp - 0.5f).coerceAtLeast(8.0f)
            }
        }
    )
}
