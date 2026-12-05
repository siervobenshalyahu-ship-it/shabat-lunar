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
    private static final int LUNISOLAR = 0, ENOC = 1, JUBILEOS = 2;
    private static final int[] PORTAL = {4, 5, 6, 6, 5, 4, 3, 2, 1, 1, 2, 3};
    private static final int[] LUZ = {10, 11, 12, 11, 10, 9, 8, 7, 6, 7, 8, 9};
    private int seccion;
    private boolean deDia;
    private int fondoApp, tinta, tenue, acento;
    private final Runnable luzDelSol = new Runnable() {
        @Override public void run() {
            if (haySol() != deDia) { recreate(); return; }
            brillo();
            raiz.postDelayed(this, 60000);
        }
    };

    private double alturaSol() {
        return Calc.sol(Instant.now(), Alarmas.lat(this), Alarmas.lon(this))[0];
    }

    private boolean haySol() { return alturaSol() > -0.8; }

    /** El brillo de esta pantalla baja poco a poco con el sol; no cambia el del teléfono. */
    private void brillo() {
        android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = !Alarmas.prefs(this).getBoolean("brillo", true) ? -1f
                : (float) Math.max(0.12, Math.min(0.9, 0.35 + alturaSol() / 55));
        getWindow().setAttributes(lp);
    }

    @Override protected void onCreate(Bundle b) {
        deDia = haySol();
        setTheme(deDia ? android.R.style.Theme_Material_Light_NoActionBar
                : android.R.style.Theme_Material_NoActionBar);
        super.onCreate(b);
        fondoApp = deDia ? Color.rgb(253, 244, 224) : Color.rgb(10, 13, 32);
        tinta = deDia ? Color.rgb(48, 30, 12) : Color.WHITE;
        tenue = deDia ? Color.rgb(110, 85, 55) : Color.LTGRAY;
        acento = deDia ? Color.rgb(160, 75, 10) : Color.rgb(244, 208, 111);
        getWindow().setStatusBarColor(fondoApp);
        getWindow().setNavigationBarColor(fondoApp);
        if (deDia) getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    @Override protected void onPause() {
        if (raiz != null) raiz.removeCallbacks(luzDelSol);
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (haySol() != deDia) { recreate(); return; }
        pintar();
    }

    private void pintar() {
        Alarmas.programar(this);
        SharedPreferences p = Alarmas.prefs(this);
        final int posicion = scroll == null ? 0 : scroll.getScrollY();
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(fondoApp);
        scroll.setFitsSystemWindows(true);
        if (raiz != null) raiz.removeCallbacks(luzDelSol);
        raiz = new LinearLayout(this);
        raiz.postDelayed(luzDelSol, 60000);
        raiz.setOrientation(LinearLayout.VERTICAL);
        int m = (int) (20 * getResources().getDisplayMetrics().density);
        raiz.setPadding(m, m, m, m);
        scroll.addView(raiz);

        seccion = p.getInt("seccion", LUNISOLAR);
        int ancho = getResources().getDisplayMetrics().widthPixels - 2 * m;
        portada(ancho);
        texto("\nEl cielo ahora", 22, acento);
        raiz.addView(new Cielo(this), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (ancho * 1.15f)));
        texto("\nReloj de sol y de luna", 22, acento);
        raiz.addView(new RelojSol(this), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                getResources().getDisplayMetrics().widthPixels - 2 * m));
        interruptor("Bajar el brillo según el sol", "brillo", true);
        texto("Calendarios", 28, acento);
        pestana("Calendario lunisolar", LUNISOLAR);
        pestana("Calendario de Enoc", ENOC);
        pestana("Jubileos y Qumrán", JUBILEOS);
        texto(seccion == LUNISOLAR
                ? "La luna llena marca el día 4 y el 7.º día es Shabat."
                : seccion == ENOC
                ? "Luminarias de Enoc: 364 días y portales del sol, con los Shabat y las fiestas del Tanaj."
                : "Año de 364 días, Shabat semanal y fiestas de Jubileos y Qumrán.", 15, tenue);
        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoy = Calc.diaBiblico(Instant.now(), Alarmas.lat(this), Alarmas.lon(this), zona);
        if (seccion == LUNISOLAR) {
            texto("Día actual\n" + rango(hoy, zona), 19, tinta);
        } else {
            Calc.Fecha f = Calc.fecha(hoy);
            String extra = "";
            if (Calc.esShabat(hoy)) extra += " · Shabat";
            String deHoy = seccion == ENOC ? Calc.fiestaTanaj(f) : Calc.fiesta(f);
            if (deHoy != null) extra += " · " + deHoy;
            texto("Hoy: " + f.texto() + extra + "\n" + rango(hoy, zona), 19, tinta);
            mes(hoy);
        }

        if (!Alarmas.puedeExactas(this)) {
            boton("Permitir alarmas exactas", () -> startActivity(new Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))));
        }

        if (seccion == LUNISOLAR) {
            interruptor("Alarmas del calendario lunisolar", "activasLuna", true);
            interruptor("Repetir cada 7 días hasta la próxima luna llena", "semanal", false);
        } else if (seccion == ENOC) {
            interruptor("Alarmas de Enoc (Shabat y fiestas del Tanaj)", "activasEnoc", true);
        } else {
            interruptor("Alarmas de Jubileos y Qumrán", "activas", true);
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
        if (seccion == LUNISOLAR) {
            for (Luna.Shabat l : Alarmas.listaLuna(this)) {
                texto("\n" + (l.semanal ? "Shabat semanal" : "Shabat") + ": empieza "
                        + HORA.format(l.inicio.atZone(z)), 19, acento);
                StringBuilder t = new StringBuilder("Luna llena: " + HORA.format(l.lunaLlena.atZone(z)));
                if (!l.semanal) {
                    for (int n = 4; n <= 7; n++) {
                        t.append("\n\n").append(n == 7 ? "Día 7 (Shabat)" : "Día " + n).append('\n')
                                .append(rango(l.dia4.plusDays(n - 4), z));
                    }
                } else {
                    t.append('\n').append(rango(l.dia7, z));
                }
                texto(t.toString(), 15, tinta);
            }
        } else {
            texto("\nPróximos Shabat y fiestas", 22, acento);
            for (Calc.Evento e : seccion == ENOC ? Alarmas.listaEnoc(this) : Alarmas.lista(this)) {
                texto("\n" + e.titulo, 18, acento);
                texto(e.fecha.texto() + "\nEmpieza " + HORA.format(e.inicio.atZone(z))
                        + "\nTermina " + HORA.format(e.fin.atZone(z)), 15, tinta);
            }
        }
        setContentView(scroll);
        final ScrollView actual = scroll;
        actual.post(() -> actual.scrollTo(0, posicion));   // no saltar arriba al cambiar algo
        brillo();
    }

    /** Video de portada sin sonido: dunas y reloj de sol de día, telescopio de noche. */
    private void portada(int ancho) {
        VideoView v = new VideoView(this);
        if (Build.VERSION.SDK_INT >= 26) {
            v.setAudioFocusRequest(android.media.AudioManager.AUDIOFOCUS_NONE);   // no corta tu música
        }
        v.setFocusable(false);
        v.setFocusableInTouchMode(false);
        v.setVideoURI(Uri.parse("android.resource://" + getPackageName() + "/"
                + (deDia ? R.raw.portada_dia : R.raw.portada_noche)));
        v.setOnPreparedListener(mp -> {
            mp.setVolume(0, 0);
            mp.setLooping(true);
            v.start();
        });
        v.setOnErrorListener((mp, que, extra) -> {   // si no se puede reproducir, se oculta
            v.setVisibility(android.view.View.GONE);
            return true;
        });
        // se muestra el cuadro completo: día 16:9, noche 9:16
        raiz.addView(v, new LinearLayout.LayoutParams(ancho, deDia ? ancho * 9 / 16 : ancho * 16 / 9));
    }

    private void pestana(String t, int cual) {
        Button b = new Button(this);
        b.setText(seccion == cual ? "● " + t : t);
        b.setOnClickListener(v -> {
            Alarmas.prefs(this).edit().putInt("seccion", cual).apply();
            pintar();
        });
        raiz.addView(b);
    }

    /** Rejilla del mes mostrado; el marco es hoy. */
    private void mes(LocalDate hoy) {
        Calc.Fecha actual = Calc.fecha(hoy);
        if (verMes == 0) { verAnio = actual.anio; verMes = Math.max(actual.mes, 1); }
        LocalDate d = Calc.inicioAnio(verAnio);
        for (int m = 1; m < verMes; m++) d = d.plusDays(Calc.largoMes(m));
        int largo = Calc.largoMes(verMes);

        texto("\nMes " + verMes + " · año iniciado en " + verAnio, 20, acento);
        if (seccion == ENOC) {
            texto("Portal " + PORTAL[verMes - 1] + " del sol. Al terminar el mes: luz " + LUZ[verMes - 1]
                    + " partes, noche " + (18 - LUZ[verMes - 1]) + ".", 15, tinta);
            texto("Segunda cifra: fecha civil. Dorado: Shabat. Azul: fiesta o principio de mes. Verde: día 31.", 12, tenue);
        } else {
            texto("Segunda cifra: fecha civil. Dorado: Shabat. Azul: fiesta.", 12, tenue);
        }
        LinearLayout fila = fila();
        for (String n : new String[]{"1º", "2º", "3º", "4º", "5º", "6º", "7º"}) celda(fila, n, 0);
        fila = fila();
        int col = d.getDayOfWeek().getValue() % 7;   // domingo = primer día
        for (int i = 0; i < col; i++) celda(fila, "", 0);
        for (int n = 1; n <= largo; n++, d = d.plusDays(1), col++) {
            if (col == 7) { fila = fila(); col = 0; }
            int fondo;
            String marcada = seccion == ENOC ? Calc.fiestaTanaj(Calc.fecha(d)) : Calc.fiesta(Calc.fecha(d));
            fondo = Calc.esShabat(d) ? Color.rgb(125, 95, 15)
                    : marcada != null ? Color.rgb(40, 85, 160)
                    : seccion == ENOC && n == 31 ? Color.rgb(35, 110, 70) : 0;
            TextView v = celda(fila, n + "\n" + d.getDayOfMonth() + "/" + d.getMonthValue(), fondo);
            if (d.equals(hoy)) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(fondo);
                g.setStroke(4, tinta);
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
        pintar();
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
        v.setTextColor(fondo == 0 ? tinta : Color.WHITE);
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
        texto(etiqueta, 13, tenue);
        EditText e = new EditText(this);
        e.setText(valor);
        e.setTextColor(tinta);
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
        s.setTextColor(tinta);
        s.setPadding(0, 16, 0, 16);
        s.setChecked(Alarmas.prefs(this).getBoolean(clave, porDefecto));
        s.setOnCheckedChangeListener((v, on) -> {
            Alarmas.prefs(this).edit().putBoolean(clave, on).apply();
            pintar();
        });
        raiz.addView(s);
    }
}
