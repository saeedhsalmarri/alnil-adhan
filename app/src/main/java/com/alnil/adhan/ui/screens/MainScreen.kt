package com.alnil.adhan.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTimeFilled
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.AccessTimeFilled, contentDescription = null) },
                    label = { NavTabLabel(stringResource(R.string.nav_prayers)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Explore, contentDescription = null) },
                    label = { NavTabLabel(stringResource(R.string.nav_qibla)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
                    label = { NavTabLabel(stringResource(R.string.nav_audio)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { NavTabLabel(stringResource(R.string.nav_settings)) }
                )
            }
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
                        onReopenOnboarding = { viewModel.reopenOnboarding() }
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

@Composable
private fun NavTabLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}
