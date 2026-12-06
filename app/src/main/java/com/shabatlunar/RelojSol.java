package com.shabatlunar;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.graphics.*;
import android.view.View;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Reloj solar polar al estilo del de Jerusalén: plato de piedra inclinado según la latitud,
 * líneas de horas paralelas y una barra con un aro. Al tocarlo cambia entre tu lugar y Jerusalén.
 */
public class RelojSol extends View {
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("H:mm:ss", Locale.US);
    private static final String CLAVE = "relojJerusalen";
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final long DURACION = 20000;   // un día de luz en 20 segundos
    private long animacion;                       // 0 = tiempo real
    private final Runnable refrescar = new Runnable() {
        @Override public void run() { invalidate(); postDelayed(this, 1000); }
    };

    public RelojSol(Context c) { super(c); }

    /** Franja inferior: cambia el lugar. El resto: ▶ día acelerado / ■ volver a la hora real. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP) {
            if (e.getY() > getHeight() * 0.95f) {
                SharedPreferences p = Alarmas.prefs(getContext());
                p.edit().putBoolean(CLAVE, !p.getBoolean(CLAVE, false)).apply();
            } else {
                animacion = animacion == 0 ? SystemClock.uptimeMillis() : 0;
            }
            performClick();
            invalidate();
        }
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(refrescar); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(refrescar); super.onDetachedFromWindow(); }

    @Override protected void onDraw(Canvas c) {
        boolean jerusalen = Alarmas.prefs(getContext()).getBoolean(CLAVE, false);
        double lat = jerusalen ? 31.7767 : Alarmas.lat(getContext());
        double lon = jerusalen ? 35.2253 : Alarmas.lon(getContext());
        ZoneId z = jerusalen ? ZoneId.of("Asia/Jerusalem") : ZoneId.systemDefault();
        Instant ahora = Instant.now();
        if (animacion != 0) {   // recorre de la salida a la puesta del sol, una y otra vez
            LocalDate d = ahora.atZone(z).toLocalDate();
            Instant a = Calc.amanecer(d, lat, lon, z);
            long largo = Duration.between(a, Calc.atardecer(d, lat, lon, z)).getSeconds();
            long paso = (SystemClock.uptimeMillis() - animacion) % DURACION;
            ahora = a.plusSeconds(largo * paso / DURACION);
        }

        float w = getWidth(), alto = getHeight(), cx = w / 2, cy = alto * 0.45f;
        float r = w * 0.47f, ry = r * 0.82f, h = r * 0.24f;

        // Pedestal y canto del plato
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(176, 160, 132));
        c.drawRect(cx - r * 0.5f, cy + ry * 0.55f, cx + r * 0.5f, alto * 0.96f, p);
        p.setColor(Color.rgb(150, 122, 86));
        c.drawOval(cx - r, cy - ry + r * 0.13f, cx + r, cy + ry + r * 0.13f, p);
        RectF plato = new RectF(cx - r, cy - ry, cx + r, cy + ry);
        p.setShader(new LinearGradient(cx - r, cy - ry, cx + r, cy + ry,
                Color.rgb(240, 220, 182), Color.rgb(205, 178, 134), Shader.TileMode.CLAMP));
        c.drawOval(plato, p);
        p.setShader(null);

        // Inscripción en el canto: Eclesiastés 1:4
        Path arco = new Path();
        arco.addArc(cx - r, cy - ry + r * 0.09f, cx + r, cy + ry + r * 0.09f, 160, -140);
        p.setColor(Color.rgb(45, 30, 14));
        p.setTextSize(r * 0.065f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawTextOnPath("דור הלך ודור בא והארץ לעולם עמדת", arco, 0, 0, p);

        c.save();
        Path recorte = new Path();
        recorte.addOval(plato, Path.Direction.CW);
        c.clipPath(recorte);

        // Líneas de las horas solares (7 a 17) y medias horas punteadas
        for (int media = -10; media <= 10; media++) {
            float x = cx + (float) Astro.sombraPolar(media * 7.5, 0, h)[0];
            p.setColor(Color.rgb(105, 86, 62));
            if (media % 2 == 0) {
                p.setStrokeWidth(r * 0.012f);
                c.drawLine(x, cy - ry * 0.52f, x, cy + ry * 0.52f, p);
            } else {
                for (int i = -4; i <= 4; i++) c.drawCircle(x, cy + i * ry * 0.115f, r * 0.008f, p);
            }
        }
        // Recorrido del aro en los solsticios y equinoccios
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * 0.005f);
        p.setColor(Color.argb(130, 105, 86, 62));
        for (double dec : new double[]{-23.44, 0, 23.44}) {
            Path curva = new Path();
            for (int a = -75; a <= 75; a += 5) {
                double[] s = Astro.sombraPolar(a, dec, h);
                float x = cx + (float) s[0], y = cy + (float) s[1];
                if (a == -75) curva.moveTo(x, y); else curva.lineTo(x, y);
            }
            c.drawPath(curva, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(45, 30, 14));
        p.setTextSize(r * 0.07f);
        for (int hora = 7; hora <= 17; hora++) {
            float x = cx + (float) Astro.sombraPolar((hora - 12) * 15, 0, h)[0];
            int n = hora > 12 ? hora - 12 : hora;
            c.drawText(String.valueOf(n), x, cy - ry * (hora % 2 == 0 ? 0.56f : 0.64f), p);
        }

        // Sombra: del sol de día y de la luna de noche
        double[] sol = Calc.sol(ahora, lat, lon);
        boolean deDia = sol[0] > 0;
        double[] astro = deDia ? sol : Astro.luna(ahora, lat, lon);
        double[] hd = Astro.horario(astro[0], astro[1], lat);
        boolean hay = astro[0] > 0 && Math.abs(hd[0]) < 85;
        if (hay) {
            double[] s = Astro.sombraPolar(hd[0], hd[1], h);
            float x = cx + (float) s[0], y = cy + (float) s[1];
            p.setColor(Color.argb(deDia ? 170 : 85, 40, 28, 14));
            p.setStrokeWidth(r * 0.035f);
            c.drawLine(x, cy - ry, x, cy + ry, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * 0.03f);
            c.drawCircle(x, y, r * 0.09f, p);
            p.setStyle(Paint.Style.FILL);
        }
        c.restore();

        // Barra de bronce con aro, elevada sobre el plato
        float arriba = h * 0.55f;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Color.rgb(56, 112, 92));
        p.setStrokeWidth(r * 0.035f);
        c.drawLine(cx, cy - ry * 0.96f, cx, cy - ry * 0.96f - arriba, p);
        c.drawLine(cx, cy + ry * 0.96f, cx, cy + ry * 0.96f - arriba, p);
        c.drawLine(cx, cy - ry * 0.96f - arriba, cx, cy - arriba - r * 0.09f, p);
        c.drawLine(cx, cy - arriba + r * 0.09f, cx, cy + ry * 0.96f - arriba, p);
        p.setStyle(Paint.Style.STROKE);
        c.drawCircle(cx, cy - arriba, r * 0.09f, p);
        p.setStyle(Paint.Style.FILL);

        // Lectura
        LocalDate hoy = ahora.atZone(z).toLocalDate();
        Instant sale = Calc.amanecer(hoy, lat, lon, z), pone = Calc.atardecer(hoy, lat, lon, z);
        boolean luz = !ahora.isBefore(sale) && ahora.isBefore(pone);
        Instant desde = luz ? sale : ahora.isBefore(sale) ? Calc.atardecer(hoy.minusDays(1), lat, lon, z) : pone;
        Instant hasta = luz ? pone : ahora.isBefore(sale) ? sale : Calc.amanecer(hoy.plusDays(1), lat, lon, z);
        long parte = Duration.between(desde, ahora).getSeconds() * 12
                / Duration.between(desde, hasta).getSeconds() + 1;
        int solar = ((int) Math.round(720 + hd[0] * 4)) % 1440;
        String lectura = (luz ? "☀ " : "☾ ") + Math.max(1, Math.min(parte, 12)) + "/12   ◷ "
                + HORA.format(ahora.atZone(z));
        if (deDia && hay) lectura += String.format(Locale.US, "   ▮ %d:%02d", solar / 60, solar % 60);
        if (!hay) lectura += "   ✖";
        p.setTextSize(r * 0.085f);
        p.setColor(Color.WHITE);
        p.setShadowLayer(r * 0.02f, 0, 0, Color.BLACK);
        c.drawText(lectura, cx, alto * 0.93f, p);
        c.drawText(jerusalen ? "ירושלים ⇄ 📍" : "📍 ⇄ ירושלים", cx, alto * 0.995f, p);
        c.drawText(animacion == 0 ? "▶" : "■", w * 0.06f, alto * 0.06f, p);
        p.clearShadowLayer();
        if (animacion != 0) postInvalidateOnAnimation();
    }
}
