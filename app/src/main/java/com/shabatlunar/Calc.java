package com.shabatlunar;

import java.time.*;
import java.util.*;

/** Luna llena (Meeus, cap. 49), atardecer y conteo del Shabat. Java puro. */
public final class Calc {
    public static final class Shabat {
        public final Instant lunaLlena;
        public final LocalDate dia4, dia7;     // fecha de la parte diurna de cada día
        public final Instant inicio, fin;      // atardecer a atardecer
        public final boolean semanal;          // repetición, no el primero tras la luna
        Shabat(Instant luna, LocalDate d4, LocalDate d7, double lat, double lon, ZoneId z, boolean s) {
            lunaLlena = luna; dia4 = d4; dia7 = d7; semanal = s;
            inicio = atardecer(d7.minusDays(1), lat, lon, z);
            fin = atardecer(d7, lat, lon, z);
        }
    }

    private static double sin(double g) { return Math.sin(Math.toRadians(g)); }
    private static double cos(double g) { return Math.cos(Math.toRadians(g)); }

    /** Instante de la luna llena número n contada desde enero de 2000. */
    public static Instant lunaLlena(int n) {
        double k = n + 0.5, T = k / 1236.85;
        double jde = 2451550.09766 + 29.530588861 * k + 0.00015437 * T * T
                - 0.000000150 * T * T * T + 0.00000000073 * T * T * T * T;
        double E = 1 - 0.002516 * T - 0.0000074 * T * T;
        double M = 2.5534 + 29.10535670 * k - 0.0000014 * T * T;
        double P = 201.5643 + 385.81693528 * k + 0.0107582 * T * T;
        double F = 160.7108 + 390.67050284 * k - 0.0016118 * T * T;
        double O = 124.7746 - 1.56375588 * k + 0.0020672 * T * T;
        jde += -0.40614 * sin(P) + 0.17302 * E * sin(M) + 0.01614 * sin(2 * P)
             + 0.01043 * sin(2 * F) + 0.00734 * E * sin(P - M) - 0.00515 * E * sin(P + M)
             + 0.00209 * E * E * sin(2 * M) - 0.00111 * sin(P - 2 * F) - 0.00057 * sin(P + 2 * F)
             + 0.00056 * E * sin(2 * P + M) - 0.00042 * sin(3 * P) + 0.00042 * E * sin(M + 2 * F)
             + 0.00038 * E * sin(M - 2 * F) - 0.00024 * E * sin(2 * P - M) - 0.00017 * sin(O);
        double deltaT = 70; // segundos, válido para estos años
        return Instant.ofEpochSecond(Math.round((jde - 2440587.5) * 86400 - deltaT));
    }

    public static Instant atardecer(LocalDate fecha, double lat, double lon, ZoneId z) {
        return solEnHorizonte(fecha, lat, lon, z, 1);
    }

    public static Instant amanecer(LocalDate fecha, double lat, double lon, ZoneId z) {
        return solEnHorizonte(fecha, lat, lon, z, -1);
    }

    /** {altura sobre el horizonte, rumbo desde el norte hacia el este}, en grados. */
    public static double[] sol(Instant t, double lat, double lon) {
        double d = t.getEpochSecond() / 86400.0 + 2440587.5 - 2451545;
        double g = 357.529 + 0.98560028 * d;
        double L = 280.459 + 0.98564736 * d + 1.915 * sin(g) + 0.020 * sin(2 * g);
        double ar = Math.toDegrees(Math.atan2(cos(23.439) * sin(L), cos(L)));
        double dec = Math.asin(sin(23.439) * sin(L));
        double H = 280.46061837 + 360.98564736629 * d + lon - ar;
        double alt = Math.asin(sin(lat) * Math.sin(dec) + cos(lat) * Math.cos(dec) * cos(H));
        double az = Math.atan2(sin(H), cos(H) * sin(lat) - Math.tan(dec) * cos(lat));
        return new double[]{Math.toDegrees(alt), (Math.toDegrees(az) + 540) % 360};
    }

    /** Salida (-1) o puesta (+1) del sol de una fecha local. */
    private static Instant solEnHorizonte(LocalDate fecha, double lat, double lon, ZoneId z, int signo) {
        double n = fecha.toEpochDay() + 2440588 - 2451545;
        double Js = n - lon / 360.0;
        double M = (357.5291 + 0.98560028 * Js) % 360;
        double C = 1.9148 * sin(M) + 0.02 * sin(2 * M) + 0.0003 * sin(3 * M);
        double L = (M + C + 282.9372) % 360;
        double transito = 2451545 + Js + 0.0053 * sin(M) - 0.0069 * sin(2 * L);
        double dec = Math.asin(sin(L) * sin(23.4397));
        double cosW = (sin(-0.833) - sin(lat) * Math.sin(dec)) / (cos(lat) * Math.cos(dec));
        // En latitudes polares sin puesta de sol se usan las 18:00
        if (cosW < -1 || cosW > 1) return fecha.atTime(signo > 0 ? 18 : 6, 0).atZone(z).toInstant();
        double jd = transito + signo * Math.toDegrees(Math.acos(cosW)) / 360.0;
        return Instant.ofEpochSecond(Math.round((jd - 2440587.5) * 86400));
    }

    /** El día bíblico empieza al atardecer: tras la puesta del sol ya es el día siguiente. */
    public static LocalDate diaBiblico(Instant t, double lat, double lon, ZoneId z) {
        LocalDate d = t.atZone(z).toLocalDate();
        return t.isBefore(atardecer(d, lat, lon, z)) ? d : d.plusDays(1);
    }

    /** Próximos Shabat que no han terminado todavía. */
    public static List<Shabat> proximos(Instant ahora, int cuantos, boolean semanal,
                                        double lat, double lon, ZoneId z) {
        List<Shabat> r = new ArrayList<>();
        double dias = ahora.getEpochSecond() / 86400.0 + 2440587.5 - 2451550.1;
        for (int n = (int) Math.floor(dias / 29.530588861) - 2; r.size() < cuantos; n++) {
            Instant luna = lunaLlena(n);
            LocalDate d4 = diaBiblico(luna, lat, lon, z);
            LocalDate sig4 = diaBiblico(lunaLlena(n + 1), lat, lon, z);
            for (LocalDate d7 = d4.plusDays(3); d7.isBefore(sig4.plusDays(3)); d7 = d7.plusDays(7)) {
                Shabat s = new Shabat(luna, d4, d7, lat, lon, z, !d7.equals(d4.plusDays(3)));
                if (s.fin.isAfter(ahora) && r.size() < cuantos) r.add(s);
                if (!semanal) break;
            }
        }
        return r;
    }
}
