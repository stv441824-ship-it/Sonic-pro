package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.SonicApplication
import com.example.audio.SonicForegroundService

class SonicSmallWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE_MASTER = "com.aistudio.sonic31pro.ACTION_TOGGLE_MASTER"
        const val ACTION_TOGGLE_8D = "com.aistudio.sonic31pro.ACTION_TOGGLE_8D"

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SonicSmallWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, SonicSmallWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? SonicApplication
        when (intent.action) {
            ACTION_TOGGLE_MASTER -> {
                SonicForegroundService.start(context)
                app?.container?.toggleMasterPower()
            }
            ACTION_TOGGLE_8D -> {
                SonicForegroundService.start(context)
                app?.container?.toggleEightD()
            }
        }
        super.onReceive(context, intent)
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, SonicSmallWidgetProvider::class.java))
        onUpdate(context, mgr, ids)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? SonicApplication
        val state = app?.container?.effectState?.value

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_sonic_small)
            val masterOn = state?.masterEnabled ?: true
            val eightDOn = state?.eightDEnabled ?: false

            views.setTextViewText(R.id.widget_small_preset, state?.activePresetName ?: "Studio Reference")
            views.setTextViewText(R.id.widget_small_power_btn, if (masterOn) "ON" else "OFF")
            views.setInt(
                R.id.widget_small_power_btn,
                "setBackgroundResource",
                if (masterOn) R.drawable.widget_pill_active else R.drawable.widget_pill_inactive
            )
            views.setInt(
                R.id.widget_small_8d_btn,
                "setBackgroundResource",
                if (eightDOn && masterOn) R.drawable.widget_pill_active else R.drawable.widget_pill_inactive
            )

            val openIntent = PendingIntent.getActivity(
                context, 10, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val masterIntent = PendingIntent.getBroadcast(
                context, 11,
                Intent(context, SonicSmallWidgetProvider::class.java).apply { action = ACTION_TOGGLE_MASTER },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val eightDIntent = PendingIntent.getBroadcast(
                context, 12,
                Intent(context, SonicSmallWidgetProvider::class.java).apply { action = ACTION_TOGGLE_8D },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.widget_small_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_small_power_btn, masterIntent)
            views.setOnClickPendingIntent(R.id.widget_small_8d_btn, eightDIntent)

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
