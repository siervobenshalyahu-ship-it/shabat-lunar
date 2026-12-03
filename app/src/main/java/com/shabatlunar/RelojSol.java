package com.shabatlunar;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Vara vista desde arriba (norte arriba) con su sombra y las 12 horas del día. */
public class RelojSol extends View {
    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("h:mm a", new Locale("es", "VE"));
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable refrescar = new Runnable() {
        @Override public void run() { invalidate(); postDelayed(this, 30000); }
    };

    public RelojSol(Context c) { super(c); }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(refrescar); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(refrescar); super.onDetachedFromWindow(); }

    @Override protected void onDraw(Canvas c) {
        double lat = Alarmas.lat(getContext()), lon = Alarmas.lon(getContext());
        ZoneId z = ZoneId.systemDefault();
        Instant ahora = Instant.now();
        LocalDate hoy = ahora.atZone(z).toLocalDate();
        Instant sale = Calc.amanecer(hoy, lat, lon, z), pone = Calc.atardecer(hoy, lat, lon, z);
        long hora = Duration.between(sale, pone).getSeconds() / 12;

        float w = getWidth(), cx = w / 2, cy = getHeight() / 2f, r = Math.min(cx, cy) * 0.82f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(222, 196, 148));
        c.drawCircle(cx, cy, r, p);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(r * 0.09f);
        p.setColor(Color.WHITE);
        c.drawText("N", cx, cy - r * 1.06f, p);
        c.drawText("S", cx, cy + r * 1.14f, p);
        c.drawText("E", cx + r * 1.1f, cy + r * 0.03f, p);
        c.drawText("O", cx - r * 1.1f, cy + r * 0.03f, p);

        // Marcas: hacia dónde apunta la sombra al empezar cada hora
        for (int h = 1; h <= 11; h++) {
            double[] s = Calc.sol(sale.plusSeconds(h * hora), lat, lon);
            double a = Math.toRadians(s[1] + 180);
            p.setColor(Color.rgb(90, 66, 40));
            c.drawText(String.valueOf(h), cx + (float) Math.sin(a) * r * 0.88f,
                    cy - (float) Math.cos(a) * r * 0.88f + r * 0.03f, p);
        }

        double[] s = Calc.sol(ahora, lat, lon);
        boolean deDia = ahora.isAfter(sale) && ahora.isBefore(pone) && s[0] > 0;
        String estado;
        if (deDia) {
            double a = Math.toRadians(s[1] + 180);
            // vara de altura r/4; la sombra se recorta al borde del reloj
            float largo = (float) Math.min(r * 0.25 / Math.tan(Math.toRadians(Math.max(s[0], 0.5))), r * 0.76);
            p.setColor(Color.argb(190, 40, 30, 20));
            p.setStrokeWidth(r * 0.045f);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(cx, cy, cx + (float) Math.sin(a) * largo, cy - (float) Math.cos(a) * largo, p);
            long n = Duration.between(sale, ahora).getSeconds() / hora + 1;
            estado = "Hora " + Math.min(n, 12) + " del día · " + HORA.format(ahora.atZone(z));
        } else {
            estado = "Es de noche: no hay sombra del sol";
        }
        p.setColor(Color.rgb(70, 45, 20));
        c.drawCircle(cx, cy, r * 0.045f, p);
        c.drawText(estado, cx, cy + r * 0.45f, p);
        p.setTextSize(r * 0.075f);
        c.drawText("Amanece " + HORA.format(sale.atZone(z)), cx, cy + r * 0.58f, p);
        c.drawText("Atardece " + HORA.format(pone.atZone(z)), cx, cy + r * 0.69f, p);
    }
}
