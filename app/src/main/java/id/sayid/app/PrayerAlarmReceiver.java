package id.sayid.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

public class PrayerAlarmReceiver extends BroadcastReceiver {
    static final String CHANNEL_ID = "sayid_prayer_times";

    @Override
    public void onReceive(Context context, Intent intent) {
        String prayerName = intent.getStringExtra("prayer_name");
        if (prayerName == null) prayerName = "Sholat";
        SharedPreferences prefs = context.getSharedPreferences("sayid_settings", Context.MODE_PRIVATE);
        boolean adzan = prefs.getBoolean("adzan_enabled", true);
        boolean vibrate = prefs.getBoolean("vibrate_enabled", true);
        Uri soundUri = null;
        String manual = prefs.getString("manual_adzan_uri", null);
        if (adzan && manual != null && !manual.isEmpty()) soundUri = Uri.parse(manual);

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Pengingat Jadwal Sholat", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Notifikasi adzan dan getar untuk waktu sholat Sayid");
            if (soundUri != null) {
                AudioAttributes attrs = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
                channel.setSound(soundUri, attrs);
            }
            channel.enableVibration(vibrate);
            manager.createNotificationChannel(channel);
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, 0, openIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        android.app.Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new android.app.Notification.Builder(context, CHANNEL_ID)
                : new android.app.Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Waktu " + prayerName)
                .setContentText("Ayah mengingatkan: sudah masuk waktu " + prayerName + ".")
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(android.app.Notification.PRIORITY_HIGH);
        if (soundUri != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) builder.setSound(soundUri);
        if (vibrate) builder.setVibrate(new long[]{0, 500, 250, 500});
        manager.notify(prayerName.hashCode(), builder.build());

        if (vibrate) {
            Vibrator vibrator;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                vibrator = ((VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE)).getDefaultVibrator();
            } else {
                vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 500, 250, 500}, -1));
                else vibrator.vibrate(new long[]{0, 500, 250, 500}, -1);
            }
        }
    }
}
