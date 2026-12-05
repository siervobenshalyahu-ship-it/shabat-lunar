package com.shabatlunar;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.*;
import android.os.Build;
import java.time.*;
import java.util.List;

final class Alarmas {
    static final int MAX = 12;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("ajustes", Context.MODE_PRIVATE); }
    static double lat(Context c) { return prefs(c).getFloat("lat", 10.4806f); }   // Caracas
    static double lon(Context c) { return prefs(c).getFloat("lon", -66.9036f); }

    static List<Calc.Evento> lista(Context c) {
        return Calc.proximos(Instant.now(), MAX, false, lat(c), lon(c), ZoneId.systemDefault());
    }

    static List<Calc.Evento> listaEnoc(Context c) {
        return Calc.proximos(Instant.now(), MAX, true, lat(c), lon(c), ZoneId.systemDefault());
    }

    static List<Luna.Shabat> listaLuna(Context c) {
        return Luna.proximos(Instant.now(), MAX, prefs(c).getBoolean("semanal", false),
                lat(c), lon(c), ZoneId.systemDefault());
    }

    static List<Hebreo.Dia> listaHebrea(Context c, boolean caraita) {
        return Hebreo.proximos(Instant.now(), MAX, caraita, prefs(c).getInt("aviv", 0),
                lat(c), lon(c), ZoneId.systemDefault());
    }

    static boolean puedeExactas(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
    }

    /** Borra las alarmas anteriores y programa las de cada sección activada. */
    static void programar(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        for (int i = 0; i < 5 * MAX; i++) am.cancel(pi(c, i, null));

        // Si Enoc ya avisa un día, Jubileos no repite la alarma de ese mismo atardecer
        java.util.Set<java.time.LocalDate> avisados = new java.util.HashSet<>();
        if (prefs(c).getBoolean("activasEnoc", true)) {
            List<Calc.Evento> l = listaEnoc(c);
            for (int i = 0; i < l.size(); i++) {
                poner(c, 2 * MAX + i, l.get(i).inicio, l.get(i).titulo);
                avisados.add(l.get(i).civil);
            }
        }
        if (prefs(c).getBoolean("activas", true)) {
            List<Calc.Evento> l = lista(c);
            for (int i = 0; i < l.size(); i++) {
                if (avisados.add(l.get(i).civil)) poner(c, i, l.get(i).inicio, l.get(i).titulo);
            }
        }
        // Judío y caraíta: apagadas al principio; no repiten un atardecer ya avisado
        for (int k = 0; k < 2; k++) {
            if (!prefs(c).getBoolean(k == 0 ? "activasJudio" : "activasCaraita", false)) continue;
            List<Hebreo.Dia> l = listaHebrea(c, k == 1);
            for (int i = 0; i < l.size(); i++) {
                if (avisados.add(l.get(i).civil)) {
                    poner(c, (3 + k) * MAX + i, Calc.atardecer(l.get(i).civil.minusDays(1), lat(c), lon(c),
                            ZoneId.systemDefault()), l.get(i).nombre);
                }
            }
        }
        if (prefs(c).getBoolean("activasLuna", true)) {
            List<Luna.Shabat> l = listaLuna(c);
            for (int i = 0; i < l.size(); i++) poner(c, MAX + i, l.get(i).inicio, "Shabat lunisolar");
        }
    }

    private static void poner(Context c, int id, Instant inicio, String titulo) {
        long antes = prefs(c).getInt("antes", 30) * 60L;
        Instant cuando = inicio.minusSeconds(antes);
        if (!cuando.isAfter(Instant.now())) return;
        String texto = titulo + (antes == 0 ? ": comienza ahora, al atardecer."
                : ": comienza al atardecer, en " + antes / 60 + " minutos.");
        AlarmManager am = c.getSystemService(AlarmManager.class);
        long ms = cuando.toEpochMilli();
        if (puedeExactas(c)) {
            PendingIntent abrir = PendingIntent.getActivity(c, 0,
                    new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(ms, abrir), pi(c, id, texto));
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi(c, id, texto));
        }
    }

    private static PendingIntent pi(Context c, int id, String texto) {
        Intent i = new Intent(c, AlarmaReceiver.class).putExtra("texto", texto);
        return PendingIntent.getBroadcast(c, id, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
