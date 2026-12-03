package com.shabatlunar;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final Locale ES = new Locale("es", "VE");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("EEEE d MMM yyyy, h:mm a", ES);
    private LinearLayout raiz;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        pintar();
    }

    private void pintar() {
        Alarmas.programar(this);
        SharedPreferences p = Alarmas.prefs(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(16, 21, 46));
        scroll.setFitsSystemWindows(true);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        int m = (int) (20 * getResources().getDisplayMetrics().density);
        raiz.setPadding(m, m, m, m);
        scroll.addView(raiz);

        texto("Shabat Lunar", 28, Color.rgb(244, 208, 111));
        texto("La luna llena marca el día 4. El 7.º día es Shabat. Cada día comienza en la tarde: "
                + "«Y fue la tarde y la mañana» (Génesis 1:5).", 15, Color.LTGRAY);

        if (!Alarmas.puedeExactas(this)) {
            boton("Permitir alarmas exactas", () -> startActivity(new Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))));
        }

        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = Calc.diaBiblico(Instant.now(), Alarmas.lat(this), Alarmas.lon(this), zona);
        texto("Día actual\n" + rango(hoy, zona), 18, Color.WHITE);

        interruptor("Alarmas activadas", "activas", true);
        interruptor("Repetir cada 7 días hasta la próxima luna llena", "semanal", false);

        EditText antes = campo("Avisar cuántos minutos antes del atardecer", String.valueOf(p.getInt("antes", 30)));
        antes.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText lat = campo("Latitud (para la hora del atardecer)", String.valueOf((float) Alarmas.lat(this)));
        EditText lon = campo("Longitud (oeste en negativo)", String.valueOf((float) Alarmas.lon(this)));
        boton("Guardar ajustes", () -> {
            try {
                int a = Integer.parseInt(antes.getText().toString().trim());
                float la = Float.parseFloat(lat.getText().toString().trim());
                float lo = Float.parseFloat(lon.getText().toString().trim());
                if (a < 0 || a > 1440 || Math.abs(la) > 66 || Math.abs(lo) > 180) throw new NumberFormatException();
                p.edit().putInt("antes", a).putFloat("lat", la).putFloat("lon", lo).apply();
                Toast.makeText(this, "Ajustes guardados", Toast.LENGTH_SHORT).show();
                pintar();
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Revisa los números: minutos 0 a 1440, latitud -66 a 66, longitud -180 a 180",
                        Toast.LENGTH_LONG).show();
            }
        });
        boton("Probar la alarma ahora", () -> AlarmaReceiver.avisar(this, "Así sonará tu alarma de Shabat."));

        ZoneId z = ZoneId.systemDefault();
        texto("\nReloj de sol", 22, Color.rgb(244, 208, 111));
        raiz.addView(new RelojSol(this), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                getResources().getDisplayMetrics().widthPixels - 2 * m));
        for (Calc.Shabat s : Alarmas.lista(this)) {
            texto("\n" + (s.semanal ? "Shabat semanal" : "Shabat") + ": empieza "
                    + HORA.format(s.inicio.atZone(z)), 19, Color.rgb(244, 208, 111));
            StringBuilder t = new StringBuilder("Luna llena: " + HORA.format(s.lunaLlena.atZone(z)));
            if (!s.semanal) {
                for (int n = 4; n <= 7; n++) {
                    t.append("\n\n").append(n == 7 ? "Día 7 (Shabat)" : "Día " + n).append('\n')
                            .append(rango(s.dia4.plusDays(n - 4), z));
                }
            } else {
                t.append('\n').append(rango(s.dia7, z));
            }
            texto(t.toString(), 15, Color.WHITE);
        }
        setContentView(scroll);
    }

    /** Un día completo: del atardecer anterior al atardecer de esa fecha. */
    private String rango(LocalDate d, ZoneId z) {
        double lat = Alarmas.lat(this), lon = Alarmas.lon(this);
        return "Desde " + HORA.format(Calc.atardecer(d.minusDays(1), lat, lon, z).atZone(z))
                + "\nhasta " + HORA.format(Calc.atardecer(d, lat, lon, z).atZone(z));
    }

    private TextView texto(String t, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setPadding(0, 6, 0, 6);
        raiz.addView(v);
        return v;
    }

    private EditText campo(String etiqueta, String valor) {
        texto(etiqueta, 13, Color.LTGRAY);
        EditText e = new EditText(this);
        e.setText(valor);
        e.setTextColor(Color.WHITE);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        raiz.addView(e);
        return e;
    }

    private void boton(String t, Runnable accion) {
        Button b = new Button(this);
        b.setText(t);
        b.setOnClickListener(v -> accion.run());
        raiz.addView(b);
    }

    private void interruptor(String t, String clave, boolean porDefecto) {
        Switch s = new Switch(this);
        s.setText(t);
        s.setTextColor(Color.WHITE);
        s.setPadding(0, 16, 0, 16);
        s.setChecked(Alarmas.prefs(this).getBoolean(clave, porDefecto));
        s.setOnCheckedChangeListener((v, on) -> {
            Alarmas.prefs(this).edit().putBoolean(clave, on).apply();
            pintar();
        });
        raiz.addView(s);
    }
}
