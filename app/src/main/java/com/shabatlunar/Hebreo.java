package com.shabatlunar;

import java.time.*;
import java.util.*;

/** Calendario judío rabínico (aritmético) y caraíta (estimado por la luna visible). Java puro. */
public final class Hebreo {
    public static final class Dia {
        public final LocalDate civil;       // parte de luz
        public final int mes, dia;          // numeración desde Aviv/Nisán = 1; 13 = Adar II
        public final String nombre;         // null si es un día corriente
        public final String marca;          // ★ Shabat, ▲ fiesta, ● mes nuevo, ▽ ayuno
        Dia(LocalDate c, int m, int d, String n, String s) { civil = c; mes = m; dia = d; nombre = n; marca = s; }
    }

    // ---------------- Rabínico ----------------
    private static long transcurridos(int anio) {
        long meses = (235L * anio - 234) / 19;
        long partes = 12084 + 13753 * meses;
        long dia = meses * 29 + partes / 25920;
        return (3 * (dia + 1)) % 7 < 3 ? dia + 1 : dia;
    }

    private static long anioNuevoDias(int a) {
        long antes = transcurridos(a - 1), este = transcurridos(a), luego = transcurridos(a + 1);
        return este + (luego - este == 356 ? 2 : este - antes == 382 ? 1 : 0);
    }

    /** 1 de Tishrei; calibrado con 5787 = 12 de septiembre de 2026. */
    public static LocalDate roshHashana(int a) {
        return LocalDate.of(2026, 9, 12).plusDays(anioNuevoDias(a) - anioNuevoDias(5787));
    }

    /** {mes (Nisán = 1, Adar II = 13), día, año} de una fecha civil. */
    public static int[] judio(LocalDate f) {
        int a = f.getYear() + 3761;
        if (f.isBefore(roshHashana(a))) a--;
        int largo = (int) (roshHashana(a + 1).toEpochDay() - roshHashana(a).toEpochDay());
        boolean bisiesto = largo > 360;
        int[] orden = bisiesto ? new int[]{7, 8, 9, 10, 11, 12, 13, 1, 2, 3, 4, 5, 6}
                : new int[]{7, 8, 9, 10, 11, 12, 1, 2, 3, 4, 5, 6};
        int r = (int) (f.toEpochDay() - roshHashana(a).toEpochDay());
        for (int m : orden) {
            int n = m == 8 ? (largo % 10 == 5 ? 30 : 29) : m == 9 ? (largo % 10 == 3 ? 29 : 30)
                    : m == 12 ? (bisiesto ? 30 : 29)
                    : (m == 1 || m == 3 || m == 5 || m == 7 || m == 11) ? 30 : 29;
            if (r < n) return new int[]{m, r + 1, a};
            r -= n;
        }
        throw new IllegalStateException("fecha fuera de rango");
    }

    /** Fiestas del calendario judío actual, fuera de Israel (con segundo día festivo). */
    public static Dia diaJudio(LocalDate f) {
        int[] j = judio(f);
        int m = j[0], d = j[1];
        boolean bisiesto = judio(roshHashana(j[2] + 1).minusDays(1))[2] == j[2]
                && roshHashana(j[2] + 1).toEpochDay() - roshHashana(j[2]).toEpochDay() > 360;
        int adar = bisiesto ? 13 : 12;
        DayOfWeek s = f.getDayOfWeek();
        String n = null, marca = "▲";
        if (m == 7 && (d == 1 || d == 2)) n = "Rosh Hashaná";
        else if (m == 7 && d == 10) n = "Yom Kipur";
        else if (m == 7 && d >= 15 && d <= 21) n = "Sucot";
        else if (m == 7 && d == 22) n = "Sheminí Atséret";
        else if (m == 7 && d == 23) n = "Simjat Torá";
        else if (m == 1 && d >= 15 && d <= 22) n = "Pésaj";
        else if (m == 3 && (d == 6 || d == 7)) n = "Shavuot";
        else if (esJanuca(f)) n = "Janucá";
        else if (m == adar && d == 14) n = "Purim";
        else if (m == 11 && d == 15) n = "Tu BiShvat";
        else if (m == 2 && d == 18) n = "Lag BaOmer";
        else {
            marca = "▽";
            // ayunos: si caen en Shabat se mueven
            if (m == 7 && ((d == 3 && s != DayOfWeek.SATURDAY) || (d == 4 && s == DayOfWeek.SUNDAY))) n = "Ayuno de Guedaliá";
            else if (m == 10 && d == 10) n = "Ayuno del 10 de Tevet";
            else if (m == adar && ((d == 13 && s != DayOfWeek.SATURDAY) || (d == 11 && s == DayOfWeek.THURSDAY))) n = "Ayuno de Ester";
            else if (m == 4 && ((d == 17 && s != DayOfWeek.SATURDAY) || (d == 18 && s == DayOfWeek.SUNDAY))) n = "Ayuno del 17 de Tamuz";
            else if (m == 5 && ((d == 9 && s != DayOfWeek.SATURDAY) || (d == 10 && s == DayOfWeek.SUNDAY))) n = "Tishá BeAv";
            else if ((d == 1 && m != 7) || d == 30) { n = "Rosh Jódesh"; marca = "●"; }
        }
        return armar(f, m, d, n, n == null ? "" : marca);
    }

    private static boolean esJanuca(LocalDate f) {
        for (int i = 0; i < 8; i++) {
            int[] j = judio(f.minusDays(i));
            if (j[0] == 9 && j[1] == 25) return true;
        }
        return false;
    }

    private static Dia armar(LocalDate f, int m, int d, String n, String marca) {
        if (f.getDayOfWeek() == DayOfWeek.SATURDAY) {
            n = n == null ? "Shabat" : "Shabat · " + n;
            marca = "★" + marca;
        }
        return new Dia(f, m, d, n, marca);
    }

    // ---------------- Caraíta (estimado) ----------------
    private static final double JLAT = 31.778, JLON = 35.235;
    private static final ZoneId JERUSALEN = ZoneId.of("Asia/Jerusalem");
    private static final Map<Integer, List<LocalDate>> MESES = new HashMap<>();

    /** ¿Se vería el creciente desde Jerusalén al atardecer de esa fecha? Criterio aproximado. */
    private static boolean visible(LocalDate f) {
        Instant t = Calc.atardecer(f, JLAT, JLON, JERUSALEN).plusSeconds(1500);
        double[] l = Astro.luna(t, JLAT, JLON);
        double elong = Math.toDegrees(Math.acos(1 - 2 * l[2]));
        return l[3] > 0 && elong > 10 && l[0] > 3 && l[0] - Calc.sol(t, JLAT, JLON)[0] > 8;
    }

    /** Primer día (parte de luz) de cada mes desde enero del año anterior. */
    private static synchronized List<LocalDate> meses(int anio) {
        List<LocalDate> r = MESES.get(anio);
        if (r != null) return r;
        r = new ArrayList<>();
        for (LocalDate f = LocalDate.of(anio - 1, 1, 1); f.getYear() <= anio + 1; f = f.plusDays(1)) {
            if (visible(f) && (r.isEmpty() || f.toEpochDay() + 1 - r.get(r.size() - 1).toEpochDay() >= 29)) {
                r.add(f.plusDays(1));
                f = f.plusDays(27);
            } else if (!r.isEmpty() && f.toEpochDay() + 1 - r.get(r.size() - 1).toEpochDay() >= 30) {
                r.add(f.plusDays(1));       // un mes no pasa de 30 días
                f = f.plusDays(27);
            }
        }
        MESES.put(anio, r);
        return r;
    }

    /** Mes de Aviv estimado: el primero que empieza desde el 11 de marzo, más el ajuste. */
    private static int aviv(List<LocalDate> l, int anio, int ajuste) {
        for (int i = 0; i < l.size(); i++) {
            if (!l.get(i).isBefore(LocalDate.of(anio, 3, 11))) return i + ajuste;
        }
        throw new IllegalStateException("sin mes de Aviv");
    }

    /** ajuste: -1, 0 o +1 meses, según lo que declare la búsqueda de la cebada. */
    public static Dia diaCaraita(LocalDate f, int ajuste) {
        List<LocalDate> l = meses(f.getYear());
        int i = l.size() - 1;
        while (l.get(i).isAfter(f)) i--;
        int anio = f.getYear();
        int inicio = aviv(l, anio, ajuste);
        if (i < inicio) { anio--; inicio = aviv(l, anio, ajuste); }
        int m = i - inicio + 1;
        int d = (int) (f.toEpochDay() - l.get(i).toEpochDay()) + 1;
        // Domingo posterior al Shabat que cae dentro de los panes sin levadura
        LocalDate omer = l.get(inicio).plusDays(14);
        while (omer.getDayOfWeek() != DayOfWeek.SATURDAY) omer = omer.plusDays(1);
        omer = omer.plusDays(1);
        String n = null, marca = "▲";
        if (m == 1 && d == 14) n = "Pésaj (al atardecer final del 14)";
        else if (m == 1 && d >= 15 && d <= 21) n = "Panes sin levadura";
        else if (m == 7 && d == 1) n = "Yom Teruá";
        else if (m == 7 && d == 10) n = "Yom Kipur";
        else if (m == 7 && d >= 15 && d <= 21) n = "Sucot";
        else if (m == 7 && d == 22) n = "Atséret";
        else if (f.equals(omer.plusDays(49))) n = "Shavuot";
        if (f.equals(omer)) n = n == null ? "Primicias, inicio del ómer" : n + " · inicio del ómer";
        if (n == null && d == 1) { n = "Mes nuevo"; marca = "●"; }
        return armar(f, m, d, n, n == null ? "" : marca);
    }

    /**
     * Cuenta desde la creación según la tradición: {año AM, años cumplidos, meses, días}.
     * El número de año cambia el día 1 del mes séptimo en ambos calendarios.
     */
    public static int[] edad(LocalDate hoy, boolean caraita, int ajuste) {
        int meses = 0, dias = -1;
        for (LocalDate f = hoy; ; f = f.minusDays(1)) {
            int m, d;
            if (caraita) {
                Dia x = diaCaraita(f, ajuste);
                m = x.mes;
                d = x.dia;
            } else {
                int[] x = judio(f);
                m = x[0];
                d = x[1];
            }
            if (d != 1) continue;
            // el primer día 1 hallado marca los días corridos del mes actual
            if (dias < 0) dias = (int) (hoy.toEpochDay() - f.toEpochDay());
            if (m == 7) {
                int am = f.getYear() + 3761;
                return new int[]{am, am - 1, meses, dias};
            }
            meses++;
        }
    }

    /** Días transcurridos desde la época judía (1 de Tishrei del año 1). */
    public static long diasDesdeCreacion(LocalDate f) {
        return f.toEpochDay() + 2440588 - 347998;
    }

    /** Año caraíta: el número cambia el 1 de Aviv. {año, meses cumplidos, días cumplidos}. */
    public static int[] edadCaraita(LocalDate f, int ajuste, int sumar) {
        List<LocalDate> l = meses(f.getYear());
        int i = l.size() - 1;
        while (l.get(i).isAfter(f)) i--;
        int anio = f.getYear();
        int inicio = aviv(l, anio, ajuste);
        if (i < inicio) { anio--; inicio = aviv(meses(anio), anio, ajuste); l = meses(anio); i = l.size() - 1; while (l.get(i).isAfter(f)) i--; }
        int am = anio + 3760 + sumar;
        return new int[]{am, i - inicio, (int) (f.toEpochDay() - l.get(i).toEpochDay())};
    }

    private static final String[] HEB = {"", "ניסן", "אייר", "סיוון", "תמוז", "אב", "אלול",
            "תשרי", "חשוון", "כסלו", "טבת", "שבט", "אדר", "אדר ב׳"};
    private static final String[] ESP = {"", "Nisán", "Iyar", "Siván", "Tamuz", "Av", "Elul",
            "Tishrei", "Jeshván", "Kislev", "Tevet", "Shevat", "Adar", "Adar II"};

    public static boolean esBisiesto(int a) {
        return roshHashana(a + 1).toEpochDay() - roshHashana(a).toEpochDay() > 360;
    }

    /** Nombre del mes en hebreo y español; el primer mes caraíta se llama también Aviv. */
    public static String nombreMes(int m, LocalDate f, boolean caraita) {
        boolean bis = esBisiesto(judio(f)[2]);
        String h = HEB[m], e = ESP[m];
        if (m == 12 && bis) { h = "אדר א׳"; e = "Adar I"; }
        if (m == 1 && caraita) { h = "אביב"; e = "Aviv (Nisán)"; }
        if (m == 13 && !bis && !caraita) { h = HEB[12]; e = ESP[12]; }
        return h + " " + e;
    }

    /** Próximos días señalados cuyo atardecer final no ha pasado. */
    public static List<Dia> proximos(Instant ahora, int cuantos, boolean caraita, int ajuste,
                                     double lat, double lon, ZoneId z) {
        List<Dia> r = new ArrayList<>();
        for (LocalDate f = ahora.atZone(z).toLocalDate().minusDays(1); r.size() < cuantos; f = f.plusDays(1)) {
            Dia d = caraita ? diaCaraita(f, ajuste) : diaJudio(f);
            if (d.nombre != null && Calc.atardecer(f, lat, lon, z).isAfter(ahora)) r.add(d);
        }
        return r;
    }
}
