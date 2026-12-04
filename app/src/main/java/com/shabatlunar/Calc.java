package com.shabatlunar;

import java.time.*;
import java.util.*;

/** Calendario de 364 días (Jubileos y Luminarias de Enoc), atardecer y sol. Java puro. */
public final class Calc {
    /** Fecha del calendario. mes 0 = semana de ajuste antes del año nuevo. */
    public static final class Fecha {
        public final int anio, mes, dia;
        Fecha(int a, int m, int d) { anio = a; mes = m; dia = d; }
        public String texto() { return mes == 0 ? "Semana de ajuste, día " + dia : "Día " + dia + " del mes " + mes; }
    }

    /** Shabat o fiesta; empieza al atardecer anterior a su fecha civil. */
    public static final class Evento {
        public final LocalDate civil;
        public final Fecha fecha;
        public final String titulo;
        public final Instant inicio, fin;
        Evento(LocalDate c, String t, double lat, double lon, ZoneId z) {
            civil = c; titulo = t; fecha = fecha(c);
            inicio = atardecer(c.minusDays(1), lat, lon, z);
            fin = atardecer(c, lat, lon, z);
        }
    }

    /** Año nuevo: el cuarto día (miércoles) más cercano al 20 de marzo. */
    public static LocalDate inicioAnio(int anio) {
        LocalDate d = LocalDate.of(anio, 3, 17);
        while (d.getDayOfWeek() != DayOfWeek.WEDNESDAY) d = d.plusDays(1);
        return d;
    }

    public static int largoMes(int mes) { return mes % 3 == 0 ? 31 : 30; }

    public static Fecha fecha(LocalDate d) {
        int anio = d.isBefore(inicioAnio(d.getYear())) ? d.getYear() - 1 : d.getYear();
        int r = (int) (d.toEpochDay() - inicioAnio(anio).toEpochDay());
        if (r >= 364) return new Fecha(anio, 0, r - 363);
        int mes = 1;
        while (r >= largoMes(mes)) r -= largoMes(mes++);
        return new Fecha(anio, mes, r + 1);
    }

    /** Fiestas de Jubileos y de los escritos de Qumrán; null si no hay. */
    public static String fiesta(Fecha f) {
        int m = f.mes, d = f.dia;
        if (m == 1 && d == 1) return "Año nuevo y día de memoria";
        if (m == 1 && d == 14) return "Pésaj (en la tarde del día 14)";
        if (m == 1 && d >= 15 && d <= 21) return "Panes sin levadura";
        if (m == 1 && d == 26) return "Mecida del omer (Qumrán)";
        if (m == 2 && d == 14) return "Segundo Pésaj";
        if (m == 5 && d == 3) return "Fiesta del vino nuevo (Qumrán)";
        if (m == 6 && d == 22) return "Fiesta del aceite nuevo (Qumrán)";
        if (m == 6 && d >= 23 && d <= 29) return "Ofrenda de la leña (Qumrán)";
        if (m == 3 && d == 15) return "Shavuot, fiesta de las semanas";
        if (m == 4 && d == 1) return "Día de memoria";
        if (m == 7 && d == 1) return "Día de memoria (trompetas)";
        if (m == 7 && d == 10) return "Día de expiación";
        if (m == 7 && d >= 15 && d <= 21) return "Sucot, fiesta de las cabañas";
        if (m == 7 && d == 22) return "Día añadido de Sucot";
        if (m == 10 && d == 1) return "Día de memoria";
        return null;
    }

    /** Fiestas que YHWH manda en el Tanaj, con su cita; null si no hay. */
    public static String fiestaTanaj(Fecha f) {
        int m = f.mes, d = f.dia;
        if (m == 1 && d == 14) return "Pésaj (Lv 23:5)";
        if (m == 1 && d >= 15 && d <= 21) return "Panes sin levadura (Lv 23:6-8)";
        if (m == 1 && d == 26) return "Primicias, gavilla mecida (Lv 23:10-11)";
        if (m == 2 && d == 14) return "Segundo Pésaj (Nm 9:10-11)";
        if (m == 3 && d == 15) return "Shavuot, semanas (Lv 23:15-21)";
        if (m == 7 && d == 1) return "Yom Teruá, trompetas (Lv 23:24)";
        if (m == 7 && d == 10) return "Yom Kipur, expiación (Lv 23:27)";
        if (m == 7 && d >= 15 && d <= 21) return "Sucot, cabañas (Lv 23:34)";
        if (m == 7 && d == 22) return "Asamblea del octavo día (Lv 23:36)";
        if (m > 0 && d == 1) return "Principio de mes (Nm 28:11)";
        return null;
    }

    public static boolean esShabat(LocalDate d) { return d.getDayOfWeek() == DayOfWeek.SATURDAY; }

    private static double sin(double g) { return Math.sin(Math.toRadians(g)); }
    private static double cos(double g) { return Math.cos(Math.toRadians(g)); }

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

    /** El día empieza al atardecer: tras la puesta del sol ya es el día siguiente. */
    public static LocalDate diaBiblico(Instant t, double lat, double lon, ZoneId z) {
        LocalDate d = t.atZone(z).toLocalDate();
        return t.isBefore(atardecer(d, lat, lon, z)) ? d : d.plusDays(1);
    }

    /** Próximos Shabat y fiestas que no han terminado. */
    public static List<Evento> proximos(Instant ahora, int cuantos, boolean tanaj,
                                        double lat, double lon, ZoneId z) {
        List<Evento> r = new ArrayList<>();
        for (LocalDate d = ahora.atZone(z).toLocalDate().minusDays(1); r.size() < cuantos; d = d.plusDays(1)) {
            String f = tanaj ? fiestaTanaj(fecha(d)) : fiesta(fecha(d));
            if (esShabat(d)) f = f == null ? "Shabat" : "Shabat · " + f;
            if (f == null) continue;
            Evento e = new Evento(d, f, lat, lon, z);
            if (e.fin.isAfter(ahora)) r.add(e);
        }
        return r;
    }
}
