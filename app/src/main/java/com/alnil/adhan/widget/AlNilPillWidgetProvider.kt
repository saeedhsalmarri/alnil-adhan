package com.alnil.adhan.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 2x1 Samsung One UI Pill / Capsule Home Screen widget displaying the next prayer,
 * its exact time, and a live zero-polling countdown.
 */
class AlNilPillWidgetProvider : AppWidgetProvider() {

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
                Log.e(TAG, "Failed to update Pill widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "AlNilPillWidget"
    }
}
