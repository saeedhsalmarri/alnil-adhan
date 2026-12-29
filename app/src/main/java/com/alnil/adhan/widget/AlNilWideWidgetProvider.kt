package com.alnil.adhan.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import com.alnil.adhan.R
import com.alnil.adhan.data.PreferencesRepository
import com.alnil.adhan.model.PlaybackMode
import com.alnil.adhan.util.LocaleContextHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 4x2 Samsung One UI Wide Dashboard Home Screen widget displaying the next prayer,
 * location, Hijri/Gregorian dates, large live LTR countdown, 5-prayer horizontal strip,
 * and a circular quick-action button that toggles Full Adhan / Takbir 2x directly.
 */
class AlNilWideWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AlNilWidgetUpdater.ACTION_TOGGLE_PLAYBACK_MODE) {
            togglePlaybackModeAsync(context)
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        refreshAsync(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        refreshAsync(context)
    }

    override fun onDisabled(context: Context) {
        if (!AlNilWidgetUpdater.hasAnyActiveWidgets(context)) {
            AlNilWidgetUpdater.cancelWidgetRefreshAlarm(context)
        }
    }

    private fun refreshAsync(context: Context) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlNilWidgetUpdater.refreshAllWidgets(appContext)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update Wide widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun togglePlaybackModeAsync(context: Context) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = PreferencesRepository(appContext)
                val currentPrefs = repo.current()
                val nextMode = if (currentPrefs.playbackMode == PlaybackMode.FULL_ADHAN) {
                    PlaybackMode.TAKBIR_TWICE
                } else {
                    PlaybackMode.FULL_ADHAN
                }
                repo.setPlaybackMode(nextMode)

                val updatedPrefs = currentPrefs.copy(playbackMode = nextMode)
                AlNilWidgetUpdater.refreshAllWidgets(appContext, updatedPrefs)

                val localizedCtx = LocaleContextHelper.localizedContext(appContext, updatedPrefs.appLanguage)
                val toastRes = if (nextMode == PlaybackMode.TAKBIR_TWICE) {
                    R.string.widget_toast_mode_takbir
                } else {
                    R.string.widget_toast_mode_full
                }
                val toastMessage = localizedCtx.getString(toastRes)
                withContext(Dispatchers.Main) {
                    Toast.makeText(localizedCtx, toastMessage, Toast.LENGTH_SHORT).show()
                }
                Log.i(TAG, "Toggled playback mode from widget to ${nextMode.key}")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to toggle playback mode from Wide widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "AlNilWideWidget"
    }
}
