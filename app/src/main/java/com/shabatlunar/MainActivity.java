package com.shabatlunar;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Interfaz compacta sobre el video: números y símbolos; al tocar se ve el nombre. */
public class MainActivity extends Activity {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("d/M", Locale.US);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("H:mm", Locale.US);
    private static final int LUNISOLAR = 0, ENOC = 1, JUBILEOS = 2, RELOJ = 3, AJUSTES = 4, JUDIO = 5, CARAITA = 6;
    private static final int[] ORDEN = {LUNISOLAR, ENOC, JUBILEOS, JUDIO, CARAITA, RELOJ, AJUSTES};
    private static final String[] ICONOS = {"☾", "☀", "✦", "◷", "⚙", "✡", "🌿"};
    private static final String[] NOMBRES = {"Calendario lunisolar", "Calendario de Enoc",
            "Jubileos y Qumrán", "Reloj solar de Jerusalén", "Ajustes",
            "Calendario judío actual", "Calendario caraíta (estimado)"};
    private static final int[] PORTAL = {4, 5, 6, 6, 5, 4, 3, 2, 1, 1, 2, 3};
    private static final int[] LUZ = {10, 11, 12, 11, 10, 9, 8, 7, 6, 7, 8, 9};

    private LinearLayout raiz;
    private VideoView video;
    private int seccion, verAnio, verMes, m;
    private boolean deDia;
    private int tinta, acento, panel;
    private final Runnable luzDelSol = new Runnable() {
        @Override public void run() {
            if (haySol() != deDia) { recreate(); return; }
            brillo();
            actualizarVideo();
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

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        deDia = haySol();
        setTheme(deDia ? android.R.style.Theme_Material_Light_NoActionBar
                : android.R.style.Theme_Material_NoActionBar);
        super.onCreate(b);
        tinta = deDia ? Color.rgb(40, 24, 8) : Color.WHITE;
        acento = deDia ? Color.rgb(140, 62, 0) : Color.rgb(244, 208, 111);
        panel = deDia ? Color.argb(185, 255, 246, 228) : Color.argb(150, 8, 12, 32);
        m = dp(10);
        armar();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }

    private static boolean inicioMostrado;
    private String clipActual = "";
    private int cuadroMs;

    /** Posición del día real: clip (48 por día y 48 por noche, de 15 min) y cuadro (1 por minuto). */
    private void actualizarVideo() {
        ZoneId z = ZoneId.systemDefault();
        double lat = Alarmas.lat(this), lon = Alarmas.lon(this);
        Instant ahora = Instant.now();
        LocalDate hoy = LocalDate.now(z);
        Instant sale = Calc.amanecer(hoy, lat, lon, z), pone = Calc.atardecer(hoy, lat, lon, z);
        boolean dia = !ahora.isBefore(sale) && ahora.isBefore(pone);
        Instant ini, fin;
        if (dia) { ini = sale; fin = pone; }
        else if (!ahora.isBefore(pone)) { ini = pone; fin = Calc.amanecer(hoy.plusDays(1), lat, lon, z); }
        else { ini = Calc.atardecer(hoy.minusDays(1), lat, lon, z); fin = sale; }
        double total = Math.max(1, fin.getEpochSecond() - ini.getEpochSecond());
        double fr = Math.max(0, Math.min(0.9999, (ahora.getEpochSecond() - ini.getEpochSecond()) / total));
        int clip = (int) (fr * 48);
        int cuadro = Math.min(14, (int) ((fr * 48 - clip) * 15));
        String nombre = String.format(Locale.US, "%s%02d", dia ? "d" : "n", clip);
        cuadroMs = cuadro * 60000;
        if (!nombre.equals(clipActual)) {
            clipActual = nombre;
            int id = getResources().getIdentifier(nombre, "raw", getPackageName());
            if (id != 0) video.setVideoURI(Uri.parse("android.resource://" + getPackageName() + "/" + id));
        } else {
            video.seekTo(cuadroMs);
        }
    }

    /** Fondo a pantalla completa: el video avanza con la hora real, sin repetirse. */
    private void armar() {
        int cielo = deDia ? Color.rgb(95, 115, 135) : Color.rgb(24, 30, 52);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        final FrameLayout marco = new FrameLayout(this);
        marco.setBackgroundColor(cielo);
        marco.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);

        video = new VideoView(this);
        if (Build.VERSION.SDK_INT >= 26) video.setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE);
        video.setFocusable(false);
        video.setOnPreparedListener(mp -> {
            mp.setVolume(0, 0);
            mp.setLooping(false);
            int vw = mp.getVideoWidth(), vh = mp.getVideoHeight();
            if (vw > 0 && vh > 0 && marco.getWidth() > 0) {
                float esc = Math.max(marco.getWidth() / (float) vw, marco.getHeight() / (float) vh);
                video.setLayoutParams(new FrameLayout.LayoutParams(Math.round(vw * esc),
                        Math.round(vh * esc), Gravity.CENTER));
            }
            video.seekTo(cuadroMs);
        });
        video.setOnErrorListener((mp, que, extra) -> { video.setVisibility(View.GONE); return true; });
        marco.addView(video, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        final ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setPadding(m, m, m, m);
        scroll.addView(raiz);
        marco.addView(scroll);
        marco.setOnApplyWindowInsetsListener((v, ins) -> {
            scroll.setPadding(0, ins.getSystemWindowInsetTop(), 0, ins.getSystemWindowInsetBottom());
            return ins;
        });
        setContentView(marco);
        actualizarVideo();
        if (!inicioMostrado) { inicioMostrado = true; inicio(marco); }
    }

    @Override protected void onPause() {
        raiz.removeCallbacks(luzDelSol);
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (haySol() != deDia) { recreate(); return; }
        actualizarVideo();
        pintar();
        raiz.removeCallbacks(luzDelSol);
        raiz.postDelayed(luzDelSol, 60000);
    }

    private void pintar() {
        Alarmas.programar(this);
        brillo();
        raiz.removeAllViews();
        seccion = Alarmas.prefs(this).getInt("seccion", LUNISOLAR);

        LinearLayout pestanas = fila();
        for (int i : ORDEN) {
            final int cual = i;
            celda(pestanas, ICONOS[i], 20, seccion == i ? acento : panel,
                    seccion == i ? (deDia ? Color.WHITE : Color.BLACK) : tinta, () -> {
                Alarmas.prefs(this).edit().putInt("seccion", cual).apply();
                aviso(NOMBRES[cual]);
                pintar();
            });
        }

        ZoneId z = ZoneId.systemDefault();
        double lat = Alarmas.lat(this), lon = Alarmas.lon(this);
        LocalDate hoy = Calc.diaBiblico(Instant.now(), lat, lon, z);
        Calc.Fecha f = Calc.fecha(hoy);
        double[] luna = Astro.luna(Instant.now(), lat, lon);
        texto(f.mes + "·" + f.dia + (Calc.esShabat(hoy) ? " ★" : "")
                + "   " + faseIcono(luna[2], luna[3] > 0) + Math.round(luna[2] * 100) + "%"
                + "   ▼" + HORA.format(Calc.atardecer(hoy, lat, lon, z).atZone(z)), 22, acento);

        if (!Alarmas.puedeExactas(this)) {
            boton("🔔 ⚠", () -> startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + getPackageName()))));
        }

        if (seccion == LUNISOLAR) {
            interruptor("🔔 ☾", "activasLuna", true);
            interruptor("↻ 7", "semanal", false);
            int n = 0;
            for (Luna.Shabat s : Alarmas.listaLuna(this)) {
                if (n++ == 4) break;
                linea("★ " + momento(s.inicio, z) + " → " + momento(s.fin, z)
                                + "\n○ " + FECHA.format(s.lunaLlena.atZone(z)),
                        "Shabat lunisolar. ○ es la luna llena.");
            }
        } else if (seccion == ENOC || seccion == JUBILEOS) {
            mes(hoy);
            if (seccion == ENOC) interruptor("🔔 ☀", "activasEnoc", true);
            else interruptor("🔔 ✦", "activas", true);
            int n = 0;
            for (Calc.Evento e : seccion == ENOC ? Alarmas.listaEnoc(this) : Alarmas.lista(this)) {
                if (n++ == 4) break;
                linea(icono(e.civil) + " " + e.fecha.mes + "·" + e.fecha.dia + "   " + momento(e.inicio, z),
                        e.titulo);
            }
        } else if (seccion == JUDIO || seccion == CARAITA) {
            hebreo(seccion == CARAITA, hoy);
        } else if (seccion == RELOJ) {
            int lado = getResources().getDisplayMetrics().widthPixels - 2 * m;
            raiz.addView(new RelojSol(this), new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, (int) (lado * 1.15f)));
        } else {
            ajustes();
        }
    }

    /** Pantalla de inicio: el sello aparece, se mantiene y a los 5 s se desvanece hacia el calendario. */
    private void inicio(FrameLayout marco) {
        final LinearLayout capa = new LinearLayout(this);
        capa.setOrientation(LinearLayout.VERTICAL);
        capa.setGravity(Gravity.CENTER);
        capa.setBackgroundColor(Color.rgb(8, 12, 32));
        capa.setClickable(true);
        ImageView img = new ImageView(this);
        img.setImageResource(R.drawable.sello_benshalyahu);
        capa.addView(img, new LinearLayout.LayoutParams(dp(230), dp(230)));
        ImageView esp = new ImageView(this);
        esp.setImageResource(R.drawable.ic_espiral);
        LinearLayout.LayoutParams le = new LinearLayout.LayoutParams(dp(96), dp(96));
        le.topMargin = dp(22);
        capa.addView(esp, le);
        TextView t = new TextView(this);
        t.setText("Calendario múltiple");
        t.setTextColor(Color.rgb(244, 208, 111));
        t.setTextSize(24);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(14), 0, 0);
        capa.addView(t);
        TextView f = new TextView(this);
        f.setText("BENSHALYAHU · El hebreo de Venezuela");
        f.setTextColor(Color.WHITE);
        f.setTextSize(13);
        f.setGravity(Gravity.CENTER);
        f.setPadding(0, dp(8), 0, 0);
        capa.addView(f);
        marco.addView(capa, new FrameLayout.LayoutParams(-1, -1));
        capa.setAlpha(0f);
        capa.animate().alpha(1f).setDuration(900).withEndAction(() ->
                capa.postDelayed(() -> capa.animate().alpha(0f).setDuration(900)
                        .withEndAction(() -> marco.removeView(capa)).start(), 3200)).start();
    }

    private void hebreo(boolean caraita, LocalDate hoy) {
        SharedPreferences p = Alarmas.prefs(this);
        int ajuste = p.getInt("aviv", 0);
        Hebreo.Dia h = caraita ? Hebreo.diaCaraita(hoy, ajuste) : Hebreo.diaJudio(hoy);
        linea((caraita ? "≈ " : "") + h.dia + "  " + Hebreo.nombreMes(h.mes, hoy, caraita) + "   " + h.marca,
                (h.nombre == null ? "Hoy" : h.nombre) + " · mes " + h.mes + ", día " + h.dia);
        if (caraita) {
            int sumar = p.getInt("sumaCaraita", 210);
            int[] e = Hebreo.edadCaraita(hoy, ajuste, sumar);
            linea("🌍 ≈ " + (e[0] - 1) + " a · " + e[1] + " m · " + e[2] + " d\n#" + e[0] + "   ⟳ 1 Aviv",
                    "Cuenta caraíta desde la creación: el año cambia el 1 de Aviv y suma " + sumar
                            + " años a la cuenta rabínica. Cambia la suma con el botón ⚙ de abajo.");
            boton("Σ +" + sumar, () -> {
                p.edit().putInt("sumaCaraita", sumar == 210 ? 200 : sumar == 200 ? 0 : 210).apply();
                aviso("Años que se suman a la cuenta rabínica: 210 / 200 / 0");
                pintar();
            });
        } else {
            int[] e = Hebreo.edad(hoy, false, 0);
            linea("🌍 " + e[1] + " a · " + e[2] + " m · " + e[3] + " d\n#" + e[0]
                            + "   Σ " + Hebreo.diasDesdeCreacion(hoy) + " d   ⟳ 1 Tishrei",
                    "Cuenta rabínica desde la creación: el año cambia el 1 de Tishrei. # año actual, Σ días.");
        }
        interruptor(caraita ? "🔔 🌿" : "🔔 ✡", caraita ? "activasCaraita" : "activasJudio", false);
        if (caraita) {
            boton("🌾 Aviv " + (ajuste > 0 ? "+" : "") + ajuste, () -> {
                p.edit().putInt("aviv", ajuste == 1 ? -1 : ajuste + 1).apply();
                aviso("Mes de Aviv: ajuste según la cebada");
                pintar();
            });
        }
        ZoneId z = ZoneId.systemDefault();
        int n = 0;
        for (Hebreo.Dia d : Alarmas.listaHebrea(this, caraita)) {
            if (n++ == 10) break;
            Instant inicio = Calc.atardecer(d.civil.minusDays(1), Alarmas.lat(this), Alarmas.lon(this), z);
            linea((caraita ? "≈ " : "") + d.marca + "  " + d.dia + " " + Hebreo.nombreMes(d.mes, d.civil, caraita)
                    + "\n" + momento(inicio, z), d.nombre);
        }
    }

    private void ajustes() {
        SharedPreferences p = Alarmas.prefs(this);
        interruptor("☼ ↓", "brillo", true);
        EditText antes = campo("◔ min", String.valueOf(p.getInt("antes", 30)));
        EditText lat = campo("↕ lat", String.valueOf((float) Alarmas.lat(this)));
        EditText lon = campo("↔ lon", String.valueOf((float) Alarmas.lon(this)));
        boton("💾", () -> {
            try {
                int a = Integer.parseInt(antes.getText().toString().trim());
                float la = Float.parseFloat(lat.getText().toString().trim());
                float lo = Float.parseFloat(lon.getText().toString().trim());
                if (a < 0 || a > 1440 || Math.abs(la) > 66 || Math.abs(lo) > 180) throw new NumberFormatException();
                p.edit().putInt("antes", a).putFloat("lat", la).putFloat("lon", lo).apply();
                aviso("✔");
                pintar();
            } catch (NumberFormatException e) {
                aviso("✖  min 0–1440 · lat ±66 · lon ±180");
            }
        });
        boton("🔔 ▶", () -> AlarmaReceiver.avisar(this, "Así sonará tu alarma."));
        texto("☾ lunisolar · ☀ Enoc · ✦ Jubileos\n✡ judío · 🌿 caraíta (≈ estimado)\n★ Shabat · ▲ fiesta · ● mes nuevo · ▽ ayuno\n🌍 desde la creación (cuenta tradicional)\n▼ atardecer · ○ luna llena\n"
                + "↻7 repetir semanal · ☼↓ brillo", 15, tinta);
    }

    /** ★ Shabat, ▲ fiesta, ● principio de mes. */
    private String icono(LocalDate d) {
        String f = seccion == ENOC ? Calc.fiestaTanaj(Calc.fecha(d)) : Calc.fiesta(Calc.fecha(d));
        String fiesta = f == null ? "" : f.startsWith("Principio") ? "●" : "▲";
        return (Calc.esShabat(d) ? "★" : "") + fiesta;
    }

    private static String faseIcono(double k, boolean crece) {
        if (k < 0.03) return "🌑";
        if (k > 0.97) return "🌕";
        if (k < 0.35) return crece ? "🌒" : "🌘";
        if (k < 0.65) return crece ? "🌓" : "🌗";
        return crece ? "🌔" : "🌖";
    }

    private static String momento(Instant t, ZoneId z) {
        return FECHA.format(t.atZone(z)) + " ▼" + HORA.format(t.atZone(z));
    }

    private void mes(LocalDate hoy) {
        Calc.Fecha actual = Calc.fecha(hoy);
        if (verMes == 0) { verAnio = actual.anio; verMes = Math.max(actual.mes, 1); }
        LocalDate d = Calc.inicioAnio(verAnio);
        for (int i = 1; i < verMes; i++) d = d.plusDays(Calc.largoMes(i));
        int largo = Calc.largoMes(verMes);

        LinearLayout nav = fila();
        celda(nav, "◀", 18, panel, tinta, () -> mover(-1));
        celda(nav, verMes + " / " + verAnio, 18, panel, acento, null);
        celda(nav, "▶", 18, panel, tinta, () -> mover(1));
        if (seccion == ENOC) {
            texto("⛩" + PORTAL[verMes - 1] + "   ☀" + LUZ[verMes - 1] + "   ☾" + (18 - LUZ[verMes - 1]), 16, tinta);
        }
        LinearLayout fila = fila();
        for (int i = 1; i <= 7; i++) celda(fila, String.valueOf(i), 11, panel, acento, null);
        fila = fila();
        int col = d.getDayOfWeek().getValue() % 7;   // domingo = primer día
        for (int i = 0; i < col; i++) celda(fila, "\n", 13, panel, tinta, null);
        for (int n = 1; n <= largo; n++, d = d.plusDays(1), col++) {
            if (col == 7) { fila = fila(); col = 0; }
            String marca = icono(d);
            int fondo = marca.startsWith("★") ? Color.argb(220, 125, 95, 15)
                    : marca.startsWith("▲") ? Color.argb(220, 40, 85, 160) : panel;
            final String detalle = "Día " + n + " · " + FECHA.format(d.minusDays(1)) + " ▼ → " + FECHA.format(d) + " ▼"
                    + (Calc.esShabat(d) ? "\nShabat" : "") + nombre(d);
            TextView v = celda(fila, n + "\n" + marca, 13, fondo, fondo == panel ? tinta : Color.WHITE,
                    () -> aviso(detalle));
            if (d.equals(hoy)) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(fondo);
                g.setStroke(dp(2), tinta);
                v.setBackground(g);
            }
        }
        while (col++ < 7) celda(fila, "\n", 13, panel, tinta, null);
    }

    private String nombre(LocalDate d) {
        String f = seccion == ENOC ? Calc.fiestaTanaj(Calc.fecha(d)) : Calc.fiesta(Calc.fecha(d));
        return f == null ? "" : "\n" + f;
    }

    private void mover(int paso) {
        verMes += paso;
        if (verMes > 12) { verMes = 1; verAnio++; }
        if (verMes < 1) { verMes = 12; verAnio--; }
        pintar();
    }

    private void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }

    private LinearLayout fila() {
        LinearLayout f = new LinearLayout(this);
        raiz.addView(f);
        return f;
    }

    private TextView celda(LinearLayout fila, String t, int sp, int fondo, int color, Runnable accion) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, dp(4), 0, dp(4));
        v.setBackgroundColor(fondo);
        if (accion != null) v.setOnClickListener(x -> accion.run());
        fila.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        return v;
    }

    private TextView texto(String t, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setBackgroundColor(panel);
        v.setPadding(dp(8), dp(4), dp(8), dp(4));
        raiz.addView(v, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return v;
    }

    private void linea(String t, String detalle) {
        texto(t, 16, tinta).setOnClickListener(v -> aviso(detalle));
    }

    private EditText campo(String etiqueta, String valor) {
        texto(etiqueta, 13, acento);
        EditText e = new EditText(this);
        e.setText(valor);
        e.setTextColor(tinta);
        e.setBackgroundColor(panel);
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
        s.setTextSize(18);
        s.setTextColor(tinta);
        s.setBackgroundColor(panel);
        s.setPadding(dp(8), dp(4), dp(8), dp(4));
        s.setChecked(Alarmas.prefs(this).getBoolean(clave, porDefecto));
        s.setOnCheckedChangeListener((v, on) -> {
            Alarmas.prefs(this).edit().putBoolean(clave, on).apply();
            pintar();
        });
        raiz.addView(s);
    }
}
