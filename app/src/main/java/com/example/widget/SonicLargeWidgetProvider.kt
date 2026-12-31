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

class SonicLargeWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE_MASTER = "com.aistudio.sonic31pro.ACTION_TOGGLE_MASTER"
        const val ACTION_TOGGLE_8D = "com.aistudio.sonic31pro.ACTION_TOGGLE_8D"
        const val ACTION_NEXT_PRESET = "com.aistudio.sonic31pro.ACTION_NEXT_PRESET"
        const val ACTION_TOGGLE_BYPASS = "com.aistudio.sonic31pro.ACTION_TOGGLE_BYPASS"

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SonicLargeWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, SonicLargeWidgetProvider::class.java).apply {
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
            ACTION_NEXT_PRESET -> {
                SonicForegroundService.start(context)
                app?.container?.cycleNextPreset()
            }
            ACTION_TOGGLE_BYPASS -> {
                app?.container?.toggleBypass()
            }
        }
        super.onReceive(context, intent)
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, SonicLargeWidgetProvider::class.java))
        onUpdate(context, mgr, ids)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? SonicApplication
        val state = app?.container?.effectState?.value

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_sonic_large)
            val masterOn = state?.masterEnabled ?: true
            val eightDOn = state?.eightDEnabled ?: false
            val bypass = state?.bypassOriginal ?: false

            views.setTextViewText(R.id.widget_large_preset, state?.activePresetName ?: "Studio Reference")
            views.setTextViewText(
                R.id.widget_large_status,
                "${state?.eqMode?.label ?: "31B"} Mode • Reverb: ${state?.reverbPreset?.label ?: "None"}"
            )
            views.setTextViewText(R.id.widget_large_power_btn, if (masterOn) "ON" else "OFF")
            views.setTextViewText(R.id.widget_large_8d_btn, if (eightDOn) "8D: ON" else "8D: OFF")
            views.setTextViewText(R.id.widget_large_bypass_btn, if (bypass) "A/B: ORIG" else "A/B: EQ")

            views.setInt(
                R.id.widget_large_power_btn,
                "setBackgroundResource",
                if (masterOn) R.drawable.widget_pill_active else R.drawable.widget_pill_inactive
            )
            views.setInt(
                R.id.widget_large_8d_btn,
                "setBackgroundResource",
                if (eightDOn && masterOn) R.drawable.widget_pill_active else R.drawable.widget_pill_inactive
            )
            views.setInt(
                R.id.widget_large_bypass_btn,
                "setBackgroundResource",
                if (bypass) R.drawable.widget_pill_active else R.drawable.widget_pill_inactive
            )

            val openIntent = PendingIntent.getActivity(
                context, 20, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val masterIntent = PendingIntent.getBroadcast(
                context, 21,
                Intent(context, SonicLargeWidgetProvider::class.java).apply { action = ACTION_TOGGLE_MASTER },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val eightDIntent = PendingIntent.getBroadcast(
                context, 22,
                Intent(context, SonicLargeWidgetProvider::class.java).apply { action = ACTION_TOGGLE_8D },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val bypassIntent = PendingIntent.getBroadcast(
                context, 23,
                Intent(context, SonicLargeWidgetProvider::class.java).apply { action = ACTION_TOGGLE_BYPASS },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val nextIntent = PendingIntent.getBroadcast(
                context, 24,
                Intent(context, SonicLargeWidgetProvider::class.java).apply { action = ACTION_NEXT_PRESET },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.widget_large_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_large_power_btn, masterIntent)
            views.setOnClickPendingIntent(R.id.widget_large_8d_btn, eightDIntent)
            views.setOnClickPendingIntent(R.id.widget_large_bypass_btn, bypassIntent)
            views.setOnClickPendingIntent(R.id.widget_large_next_preset_btn, nextIntent)

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
