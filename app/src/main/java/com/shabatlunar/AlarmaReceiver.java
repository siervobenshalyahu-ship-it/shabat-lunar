package com.shabatlunar;

import android.app.*;
import android.content.*;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;

public class AlarmaReceiver extends BroadcastReceiver {
    static void avisar(Context c, String texto) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        Uri sonido = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        NotificationChannel canal = new NotificationChannel("shabat", "Shabat y fiestas",
                NotificationManager.IMPORTANCE_HIGH);
        canal.setSound(sonido, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM).build());
        canal.enableVibration(true);
        nm.createNotificationChannel(canal);

        Notification n = new Notification.Builder(c, "shabat")
                .setSmallIcon(R.drawable.ic_luna)
                .setContentTitle("Calendario de Enoc")
                .setContentText(texto)
                .setCategory(Notification.CATEGORY_ALARM)
                .setContentIntent(PendingIntent.getActivity(c, 0,
                        new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .setTimeoutAfter(120000)
                .build();
        n.flags |= Notification.FLAG_INSISTENT; // suena hasta que la atiendas (máx. 2 min)
        nm.notify(texto.hashCode(), n);
    }

    @Override public void onReceive(Context c, Intent i) {
        String texto = i.getStringExtra("texto");
        if (texto != null) avisar(c, texto);
        Alarmas.programar(c);
    }
}
