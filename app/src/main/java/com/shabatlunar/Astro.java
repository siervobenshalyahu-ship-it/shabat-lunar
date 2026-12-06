package com.shabatlunar;

import java.time.Instant;

/** Posiciones aproximadas de la luna y las estrellas. Java puro. */
public final class Astro {
    private static double sin(double g) { return Math.sin(Math.toRadians(g)); }
    private static double cos(double g) { return Math.cos(Math.toRadians(g)); }
    private static double dias(Instant t) { return t.getEpochSecond() / 86400.0 + 2440587.5 - 2451545; }

    /** {altura, rumbo} de un punto del cielo dado por ascensión recta y declinación en grados. */
    public static double[] horizontal(Instant t, double ra, double dec, double lat, double lon) {
        double H = 280.46061837 + 360.98564736629 * dias(t) + lon - ra;
        double alt = Math.asin(sin(lat) * sin(dec) + cos(lat) * cos(dec) * cos(H));
        double az = Math.atan2(sin(H), cos(H) * sin(lat) - Math.tan(Math.toRadians(dec)) * cos(lat));
        return new double[]{Math.toDegrees(alt), (Math.toDegrees(az) + 540) % 360};
    }

    /** {altura, rumbo, fracción iluminada, 1 si crece o 0 si mengua} de la luna. */
    public static double[] luna(Instant t, double lat, double lon) {
        double d = dias(t);
        double M = 134.963 + 13.064993 * d, F = 93.272 + 13.229350 * d;
        double D = 297.850 + 12.190749 * d, Ms = 357.529 + 0.98560028 * d;
        double l = 218.316 + 13.176396 * d + 6.289 * sin(M) + 1.274 * sin(2 * D - M)
                + 0.658 * sin(2 * D) + 0.214 * sin(2 * M) - 0.186 * sin(Ms);
        double b = 5.128 * sin(F);
        double sol = 280.459 + 0.98564736 * d + 1.915 * sin(Ms) + 0.020 * sin(2 * Ms);
        double e = 23.439;
        double ra = Math.toDegrees(Math.atan2(sin(l) * cos(e) - Math.tan(Math.toRadians(b)) * sin(e), cos(l)));
        double dec = Math.toDegrees(Math.asin(sin(b) * cos(e) + cos(b) * sin(e) * sin(l)));
        double[] h = horizontal(t, ra, dec, lat, lon);
        double elong = ((l - sol) % 360 + 360) % 360;
        // paralaje: desde el suelo la luna se ve algo más baja
        return new double[]{h[0] - 0.95 * cos(h[0]), h[1], (1 - cos(elong) * cos(b)) / 2, elong < 180 ? 1 : 0};
    }

    /** {ángulo horario (mañana negativo), declinación} a partir de altura y rumbo, en grados. */
    public static double[] horario(double alt, double az, double lat) {
        double dec = Math.asin(sin(lat) * sin(alt) + cos(lat) * cos(alt) * cos(az));
        double H = Math.atan2(-sin(az) * cos(alt), cos(lat) * sin(alt) - sin(lat) * cos(alt) * cos(az));
        return new double[]{Math.toDegrees(H), Math.toDegrees(dec)};
    }

    /** Sombra del aro en un reloj polar: {este, sur} sobre el plato, con la barra a altura h. */
    public static double[] sombraPolar(double H, double dec, double h) {
        return new double[]{h * Math.tan(Math.toRadians(H)),
                h * Math.tan(Math.toRadians(dec)) / cos(H)};
    }

    public static String fase(double k, boolean crece) {
        if (k < 0.02) return "Luna nueva";
        if (k > 0.98) return "Luna llena";
        if (k > 0.45 && k < 0.55) return crece ? "Cuarto creciente" : "Cuarto menguante";
        if (k < 0.5) return crece ? "Luna creciente" : "Luna menguante";
        return crece ? "Gibosa creciente" : "Gibosa menguante";
    }
}
