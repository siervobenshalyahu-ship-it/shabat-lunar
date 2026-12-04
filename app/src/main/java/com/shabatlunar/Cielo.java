package com.shabatlunar;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.time.Instant;
import java.util.Random;

/** Desierto con el cielo del momento: sol, luna en su fase, estrellas, Pléyades y telescopio. */
public class Cielo extends View {
    // ascensión recta, declinación, brillo
    private static final float[][] ESTRELLAS = {
        {101.29f,-16.72f,4.5f},{95.99f,-52.70f,4},{88.79f,7.41f,3.3f},{78.63f,-8.20f,3.6f},{68.98f,16.51f,3.2f},
        {79.17f,46.00f,3.6f},{279.23f,38.78f,3.7f},{297.70f,8.87f,3.2f},{310.36f,45.28f,3},{344.41f,-29.62f,3},
        {114.83f,5.22f,3.3f},{116.33f,28.03f,3},{152.09f,11.97f,2.8f},{201.30f,-11.16f,3},{213.90f,19.18f,3.7f},
        {247.35f,-26.43f,3},{24.43f,-57.24f,3.2f},{84.05f,-1.20f,2.6f},{83.00f,-0.30f,2.4f},{85.19f,-1.94f,2.5f},
        {37.95f,89.26f,2.4f},{186.65f,-63.10f,3}};
    // Pléyades: Alcíone, Atlas, Electra, Maya, Mérope, Taigete, Pléyone, Celeno, Asterope
    private static final float[][] PLEYADES = {
        {56.87f,24.11f,3.6f},{57.29f,24.05f,3},{56.22f,24.11f,3},{56.46f,24.37f,2.8f},{56.58f,23.95f,2.6f},
        {56.30f,24.47f,2.3f},{57.30f,24.14f,2},{56.20f,24.29f,1.7f},{56.48f,24.55f,1.5f}};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable refrescar = new Runnable() {
        @Override public void run() { invalidate(); postDelayed(this, 700); }
    };

    public Cielo(Context c) { super(c); }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(refrescar); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(refrescar); super.onDetachedFromWindow(); }

    private static int mezcla(int a, int b, double f) {
        float t = (float) Math.max(0, Math.min(1, f));
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    @Override protected void onDraw(Canvas c) {
        double lat = Alarmas.lat(getContext()), lon = Alarmas.lon(getContext());
        Instant t = Instant.now();
        double[] sol = Calc.sol(t, lat, lon), luna = Astro.luna(t, lat, lon);
        float w = getWidth(), h = getHeight(), suelo = h * 0.68f, u = w / 100f;
        double dia = (sol[0] + 12) / 24;              // 0 noche cerrada, 1 pleno día
        double ocaso = Math.max(0, 1 - Math.abs(sol[0]) / 12);

        int arriba = mezcla(Color.rgb(5, 8, 30), Color.rgb(50, 135, 220), dia);
        int abajo = mezcla(mezcla(Color.rgb(28, 32, 70), Color.rgb(180, 220, 245), dia),
                Color.rgb(250, 135, 70), ocaso);
        p.setShader(new LinearGradient(0, 0, 0, suelo, arriba, abajo, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        double noche = Math.max(0, Math.min(1, (-sol[0] - 2) / 8));
        if (noche > 0) {
            Random r = new Random(7);
            long paso = System.currentTimeMillis() / 700;
            for (int i = 0; i < 170; i++) {           // polvo de estrellas decorativo
                int a = (int) (noche * (60 + r.nextInt(120) + ((paso + i) % 5 == 0 ? 60 : 0)));
                p.setColor(Color.argb(a, 255, 255, 255));
                c.drawCircle(r.nextFloat() * w, r.nextFloat() * suelo, u * 0.22f, p);
            }
            for (float[] e : ESTRELLAS) estrella(c, t, e, lat, lon, w, suelo, u * e[2] * 0.17f, noche);
            for (float[] e : PLEYADES) estrella(c, t, e, lat, lon, w, suelo, u * e[2] * 0.1f, noche);
        }

        double[] ple = Astro.horizontal(t, 56.87, 24.11, lat, lon);
        p.setTextSize(u * 3.2f);
        p.setTextAlign(Paint.Align.CENTER);
        if (noche > 0.3 && ple[0] > 0) {
            p.setColor(Color.rgb(170, 205, 255));
            c.drawText("Pléyades", x(ple[1], w), y(ple[0], suelo) - u * 3, p);
        }

        if (sol[0] > -1) {
            float sx = x(sol[1], w), sy = y(sol[0], suelo);
            p.setShader(new RadialGradient(sx, sy, u * 16, Color.argb(190, 255, 225, 130),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP));
            c.drawCircle(sx, sy, u * 16, p);
            p.setShader(null);
            p.setColor(Color.rgb(255, 222, 80));
            c.drawCircle(sx, sy, u * 5.5f, p);
        }
        if (luna[0] > 0) {
            // el borde iluminado apunta hacia el sol
            double da = Math.toRadians(sol[1] - luna[1]), hs = Math.toRadians(sol[0]), hm = Math.toRadians(luna[0]);
            double giro = Math.toDegrees(Math.atan2(Math.sin(da) * Math.cos(hs),
                    Math.cos(hm) * Math.sin(hs) - Math.sin(hm) * Math.cos(hs) * Math.cos(da)));
            luna(c, x(luna[1], w), y(luna[0], suelo), u * 5, luna[2], giro - 90, dia < 0.6);
        }

        // Dunas
        duna(c, w, h, suelo - u * 3, u * 6, 0.3f, mezcla(Color.rgb(45, 36, 52), Color.rgb(224, 170, 100), dia));
        duna(c, w, h, suelo + u * 7, u * 7, 2.4f, mezcla(Color.rgb(32, 26, 38), Color.rgb(205, 145, 75), dia));
        duna(c, w, h, suelo + u * 18, u * 4, 4.6f, mezcla(Color.rgb(20, 17, 26), Color.rgb(180, 118, 56), dia));

        // Telescopio: mira a las Pléyades, si no a la luna, si no a lo alto
        float tx = w * 0.18f, ty = suelo + u * 8;
        double[] meta = ple[0] > 5 ? ple : luna[0] > 5 ? luna : new double[]{60, 90};
        double ang = Math.atan2(ty - y(meta[0], suelo), x(meta[1], w) - tx);
        ang = Math.max(Math.toRadians(25), Math.min(Math.toRadians(155), ang));
        float dx = (float) Math.cos(ang), dy = -(float) Math.sin(ang);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Color.rgb(35, 25, 20));
        p.setStrokeWidth(u * 1.1f);
        c.drawLine(tx, ty, tx - u * 7, ty + u * 13, p);
        c.drawLine(tx, ty, tx + u * 7, ty + u * 13, p);
        c.drawLine(tx, ty, tx, ty + u * 14, p);
        p.setColor(Color.rgb(190, 135, 55));
        p.setStrokeWidth(u * 4);
        c.drawLine(tx - dx * u * 6, ty - dy * u * 6, tx + dx * u * 11, ty + dy * u * 11, p);
        p.setColor(Color.rgb(235, 195, 110));
        p.setStrokeWidth(u * 5.4f);
        c.drawLine(tx + dx * u * 9, ty + dy * u * 9, tx + dx * u * 11, ty + dy * u * 11, p);

        // Visor ampliado de las Pléyades durante la noche
        if (noche > 0.3) {
            float vx = w * 0.82f, vy = suelo + u * 11, vr = u * 12;
            p.setColor(Color.rgb(8, 12, 36));
            c.drawCircle(vx, vy, vr, p);
            for (float[] e : PLEYADES) {
                float px = vx - (e[0] - 56.75f) * 0.913f * vr * 1.35f, py = vy - (e[1] - 24.2f) * vr * 1.35f;
                p.setColor(Color.argb(60, 140, 190, 255));
                c.drawCircle(px, py, u * e[2] * 0.7f, p);
                p.setColor(Color.WHITE);
                c.drawCircle(px, py, u * e[2] * 0.25f, p);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(u * 0.8f);
            p.setColor(Color.rgb(235, 195, 110));
            c.drawCircle(vx, vy, vr, p);
            p.setStyle(Paint.Style.FILL);
            c.drawText(ple[0] > 0 ? "Pléyades" : "Pléyades (bajo el horizonte)",
                    ple[0] > 0 ? vx : w * 0.72f, vy + vr + u * 4, p);
        }

        p.setColor(Color.WHITE);
        p.setShadowLayer(u, 0, 0, Color.BLACK);
        String[] rumbos = {"N", "E", "S", "O"};
        for (int i = 0; i < 4; i++) c.drawText(rumbos[i], w * (0.02f + i * 0.25f), suelo - u * 1, p);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText(Astro.fase(luna[2], luna[3] > 0) + " · " + Math.round(luna[2] * 100) + "% iluminada"
                + (luna[0] > 0 ? "" : " · bajo el horizonte"), u * 3, u * 5, p);
        p.clearShadowLayer();
    }

    // Panorama completo: norte a la izquierda, este, sur al centro, oeste
    private static float x(double az, float w) { return (float) (az / 360 * w); }
    private static float y(double alt, float suelo) {
        return (float) (suelo - Math.max(alt, -1) / 90 * (suelo * 0.88));
    }

    private void estrella(Canvas c, Instant t, float[] e, double lat, double lon,
                          float w, float suelo, float radio, double noche) {
        double[] h = Astro.horizontal(t, e[0], e[1], lat, lon);
        if (h[0] <= 0) return;
        p.setColor(Color.argb((int) (255 * noche), 255, 250, 235));
        c.drawCircle(x(h[1], w), y(h[0], suelo), radio, p);
    }

    private void luna(Canvas c, float x, float y, float r, double k, double giro, boolean noche) {
        c.save();
        c.translate(x, y);
        c.rotate((float) giro);
        p.setColor(noche ? Color.rgb(48, 54, 78) : Color.argb(50, 255, 255, 255));
        c.drawCircle(0, 0, r, p);
        Path luz = new Path();
        luz.arcTo(new RectF(-r, -r, r, r), -90, 180, true);
        float a = (float) (r * Math.abs(1 - 2 * k));
        if (a < 0.5f) a = 0.5f;
        luz.arcTo(new RectF(-a, -r, a, r), 90, k < 0.5 ? -180 : 180);
        luz.close();
        p.setColor(Color.rgb(244, 240, 218));
        c.drawPath(luz, p);
        c.restore();
    }

    private void duna(Canvas c, float w, float h, float base, float alto, float fase, int color) {
        Path d = new Path();
        d.moveTo(0, h);
        for (int i = 0; i <= 40; i++) {
            d.lineTo(w * i / 40, base + (float) Math.sin(i / 40.0 * 5.5 + fase) * alto);
        }
        d.lineTo(w, h);
        d.close();
        p.setColor(color);
        c.drawPath(d, p);
    }
}
