package ru.magix.photoframe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Daily wake-up for the slideshow alarm and scheduled slideshow start. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!"ru.magix.photoframe.ALARM".equals(action) && !"ru.magix.photoframe.SCHEDULE_START".equals(action)) return;
        SharedPreferences p = context.getSharedPreferences("photoframe", Context.MODE_PRIVATE);
        boolean alarm = "ru.magix.photoframe.ALARM".equals(action);
        if (alarm && !p.getBoolean("alarm_enabled", false)) return;
        if (!alarm && !p.getBoolean("schedule_enabled", false)) return;
        MainActivity.setAlarmOverrideUntil(context);
        // На Android 4.0–4.3 сетевые источники недоступны: будильник всегда
        // использует локальную музыку независимо от старых сохранённых настроек.
        boolean legacyAndroid = android.os.Build.VERSION.SDK_INT < 19;
        boolean useMusic = alarm && (legacyAndroid || "music".equals(p.getString("alarm_source", "radio")));
        if (alarm) {
            android.content.SharedPreferences.Editor edit = p.edit().putBoolean("radio_enabled", !useMusic);
            if (legacyAndroid) edit.putString("alarm_source", "music");
            edit.commit();
        }
        Intent launch = new Intent(context, MainActivity.class);
        launch.putExtra("alarm_start_show", true);
        launch.putExtra("alarm_force_radio", alarm);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try { context.startActivity(launch); } catch (Throwable ignored) { }
        MainActivity.scheduleDailyAlarms(context);
    }
}
