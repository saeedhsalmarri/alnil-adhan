package com.alnil.adhan.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Lightweight receiver invoked strictly at prayer transitions and midnight by AlarmManager
 * to roll all active Home Screen widgets forward to the next prayer / date.
 */
class AlNilWidgetRefreshReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlNilWidgetUpdater.ACTION_WIDGET_REFRESH) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlNilWidgetUpdater.refreshAllWidgets(appContext)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to refresh widgets on scheduled alarm", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "AlNilWidgetRefresh"
    }
}
