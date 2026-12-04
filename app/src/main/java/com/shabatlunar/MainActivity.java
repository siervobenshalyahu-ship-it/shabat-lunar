package com.shabatlunar;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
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
    private ScrollView scroll;
    private int verAnio, verMes;
    private boolean seccionLuna;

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
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(16, 21, 46));
        scroll.setFitsSystemWindows(true);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        int m = (int) (20 * getResources().getDisplayMetrics().density);
        raiz.setPadding(m, m, m, m);
        scroll.addView(raiz);

        texto("Calendario de Enoc", 28, Color.rgb(244, 208, 111));
        LinearLayout pestanas = fila();
        pestana(pestanas, "Enoc y Jubileos", false);
        pestana(pestanas, "Conteo por luna", true);
        texto(seccionLuna
                ? "La luna llena marca el día 4 y el 7.º día es Shabat. Cada día comienza en la tarde."
                : "Año de 364 días según Jubileos y las Luminarias de Enoc. Cada día comienza en la tarde.",
                15, Color.LTGRAY);
        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = Calc.diaBiblico(Instant.now(), Alarmas.lat(this), Alarmas.lon(this), zona);
        if (seccionLuna) {
            texto("Día actual\n" + rango(hoy, zona), 19, Color.WHITE);
        } else {
            Calc.Fecha f = Calc.fecha(hoy);
            String fiesta = Calc.fiesta(f);
            texto("Hoy: " + f.texto() + (Calc.esShabat(hoy) ? " · Shabat" : "")
                    + (fiesta == null ? "" : " · " + fiesta) + "\n" + rango(hoy, zona), 19, Color.WHITE);
            mes(hoy);
        }

        if (!Alarmas.puedeExactas(this)) {
            boton("Permitir alarmas exactas", () -> startActivity(new Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))));
        }

        if (seccionLuna) {
            interruptor("Alarmas del conteo por luna", "activasLuna", true);
            interruptor("Repetir cada 7 días hasta la próxima luna llena", "semanal", false);
        } else {
            interruptor("Alarmas de Enoc y Jubileos", "activas", true);
        }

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
        boton("Probar la alarma ahora", () -> AlarmaReceiver.avisar(this, "Así sonará tu alarma."));

        ZoneId z = ZoneId.systemDefault();
        texto("\nReloj de sol", 22, Color.rgb(244, 208, 111));
        raiz.addView(new RelojSol(this), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                getResources().getDisplayMetrics().widthPixels - 2 * m));
        if (seccionLuna) {
            for (Luna.Shabat l : Alarmas.listaLuna(this)) {
                texto("\n" + (l.semanal ? "Shabat semanal" : "Shabat") + ": empieza "
                        + HORA.format(l.inicio.atZone(z)), 19, Color.rgb(244, 208, 111));
                StringBuilder t = new StringBuilder("Luna llena: " + HORA.format(l.lunaLlena.atZone(z)));
                if (!l.semanal) {
                    for (int n = 4; n <= 7; n++) {
                        t.append("\n\n").append(n == 7 ? "Día 7 (Shabat)" : "Día " + n).append('\n')
                                .append(rango(l.dia4.plusDays(n - 4), z));
                    }
                } else {
                    t.append('\n').append(rango(l.dia7, z));
                }
                texto(t.toString(), 15, Color.WHITE);
            }
        } else {
            texto("\nPróximos Shabat y fiestas", 22, Color.rgb(244, 208, 111));
            for (Calc.Evento e : Alarmas.lista(this)) {
                texto("\n" + e.titulo, 18, Color.rgb(244, 208, 111));
                texto(e.fecha.texto() + "\nEmpieza " + HORA.format(e.inicio.atZone(z))
                        + "\nTermina " + HORA.format(e.fin.atZone(z)), 15, Color.WHITE);
            }
        }
        setContentView(scroll);
    }

    private void pestana(LinearLayout fila, String t, boolean luna) {
        Button b = new Button(this);
        b.setText(t);
        b.setEnabled(seccionLuna != luna);   // la sección abierta queda marcada
        b.setOnClickListener(v -> { seccionLuna = luna; pintar(); });
        fila.addView(b, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    }

    /** Rejilla del mes mostrado; dorado = Shabat, azul = fiesta, marco = hoy. */
    private void mes(LocalDate hoy) {
        Calc.Fecha actual = Calc.fecha(hoy);
        if (verMes == 0) { verAnio = actual.anio; verMes = Math.max(actual.mes, 1); }
        LocalDate d = Calc.inicioAnio(verAnio);
        for (int m = 1; m < verMes; m++) d = d.plusDays(Calc.largoMes(m));
        int largo = Calc.largoMes(verMes);

        texto("\nMes " + verMes + " · año iniciado en " + verAnio, 20, Color.rgb(244, 208, 111));
        texto("Fecha pequeña: parte de luz en el calendario civil. Dorado: Shabat. Azul: fiesta.", 12, Color.LTGRAY);
        LinearLayout fila = fila();
        for (String n : new String[]{"1º", "2º", "3º", "4º", "5º", "6º", "Sh"}) celda(fila, n, 0);
        fila = fila();
        int col = d.getDayOfWeek().getValue() % 7;   // domingo = primer día
        for (int i = 0; i < col; i++) celda(fila, "", 0);
        for (int n = 1; n <= largo; n++, d = d.plusDays(1), col++) {
            if (col == 7) { fila = fila(); col = 0; }
            int fondo = Calc.esShabat(d) ? Color.rgb(125, 95, 15)
                    : Calc.fiesta(Calc.fecha(d)) != null ? Color.rgb(40, 85, 160) : 0;
            TextView v = celda(fila, n + "\n" + d.getDayOfMonth() + "/" + d.getMonthValue(), fondo);
            if (d.equals(hoy)) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(fondo);
                g.setStroke(4, Color.WHITE);
                v.setBackground(g);
            }
        }
        while (col++ < 7) celda(fila, "", 0);
        boton("Mes anterior", () -> mover(-1));
        boton("Mes siguiente", () -> mover(1));
    }

    private void mover(int paso) {
        verMes += paso;
        if (verMes > 12) { verMes = 1; verAnio++; }
        if (verMes < 1) { verMes = 12; verAnio--; }
        int y = scroll.getScrollY();
        pintar();
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private LinearLayout fila() {
        LinearLayout f = new LinearLayout(this);
        raiz.addView(f);
        return f;
    }

    private TextView celda(LinearLayout fila, String t, int fondo) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(12);
        v.setTextColor(Color.WHITE);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, 8, 0, 8);
        v.setBackgroundColor(fondo);
        fila.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return v;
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
