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
        // Источник звука будильника выбирается отдельно от обычного состояния радио.
        boolean useMusic = alarm && "music".equals(p.getString("alarm_source", "radio"));
        if (alarm) p.edit().putBoolean("radio_enabled", !useMusic).commit();
        Intent launch = new Intent(context, MainActivity.class);
        launch.putExtra("alarm_start_show", true);
        launch.putExtra("alarm_force_radio", alarm);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try { context.startActivity(launch); } catch (Throwable ignored) { }
        MainActivity.scheduleDailyAlarms(context);
    }
}
