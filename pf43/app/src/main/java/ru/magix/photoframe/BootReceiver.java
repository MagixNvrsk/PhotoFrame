package ru.magix.photoframe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Запускает PhotoFrame после загрузки только при включённой настройке пользователя. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;

        // Восстанавливаем ежедневные будильники после перезагрузки Android.
        MainActivity.scheduleDailyAlarms(context);
        // Та же область SharedPreferences, что используется в MainActivity.
        SharedPreferences prefs = context.getSharedPreferences("photoframe", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("autostart_enabled", false)) return;

        Intent launch = new Intent(context, MainActivity.class);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            context.startActivity(launch);
        } catch (Exception ignored) {
            // Некоторые прошивки запрещают запуск Activity из BOOT_COMPLETED.
            // В таком случае пользователь сможет открыть приложение вручную.
        }
    }
}
