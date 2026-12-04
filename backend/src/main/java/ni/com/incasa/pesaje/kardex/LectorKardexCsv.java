package ni.com.incasa.pesaje.kardex;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lee la hoja «Movimientos» del KARDEX exportada a CSV desde Excel
 * («Guardar como → CSV»), con coma, punto y coma o tabulador.
 *
 * Columnas por NOMBRE de encabezado (el orden no importa; el resto se ignora):
 *   Base · Origen · Bodega · Maq · Turn · Trans · Fecha · Peso (kg) · Cert.
 *
 * Sólo interpreta texto: la resolución contra el catálogo la hace
 * {@link ResolutorKardex}. Las filas vacías (fórmulas arrastradas) se saltan.
 */
public final class LectorKardexCsv {

    private LectorKardexCsv() { }

    /** Una fila con datos de la hoja Movimientos. `fila` es la fila del archivo (1 = encabezado). */
    public record Fila(int fila, String base, String origen, String bodega, String maquina, String turno,
                       String trans, LocalDate fecha, BigDecimal pesoKg, String certificado, List<String> errores) { }

    public record Resultado(List<Fila> filas, int lineas, List<String> faltantes) { }

    private static final String[][] COLUMNAS = {
            {"base", "base", "id"},
            {"origen", "origen"},
            {"bodega", "bodega"},
            {"maquina", "maq", "maquina"},
            {"turno", "turn", "turno"},
            {"trans", "trans", "transaccion", "tipo"},
            {"fecha", "fecha"},
            {"peso", "peso (kg)", "peso", "peso kg"},
            {"cert", "cert.", "cert", "certificado"}
    };

    public static Resultado leer(String texto) {
        if (texto == null) texto = "";
        if (texto.startsWith("﻿")) texto = texto.substring(1);
        List<String> lineas = texto.lines().toList();
        if (lineas.isEmpty()) return new Resultado(List.of(), 0, List.of("Base", "Trans", "Fecha", "Peso (kg)"));

        char sep = separador(lineas.get(0));
        List<String> cab = partir(lineas.get(0), sep);
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < cab.size(); i++) {
            String n = normalizar(cab.get(i));
            for (String[] col : COLUMNAS) {
                for (int j = 1; j < col.length; j++) {
                    if (n.equals(col[j]) && !idx.containsKey(col[0])) idx.put(col[0], i);
                }
            }
        }
        List<String> faltan = new ArrayList<>();
        if (!idx.containsKey("base")) faltan.add("Base");
        if (!idx.containsKey("trans")) faltan.add("Trans");
        if (!idx.containsKey("fecha")) faltan.add("Fecha");
        if (!idx.containsKey("peso")) faltan.add("Peso (kg)");
        if (!idx.containsKey("bodega")) faltan.add("Bodega");
        if (!faltan.isEmpty()) return new Resultado(List.of(), lineas.size(), faltan);

        List<Fila> filas = new ArrayList<>();
        for (int n = 1; n < lineas.size(); n++) {
            List<String> v = partir(lineas.get(n), sep);
            String base = celda(v, idx.get("base"));
            String trans = celda(v, idx.get("trans"));
            if (base == null && trans == null) continue;          // fila vacía o sólo fórmulas
            List<String> errores = new ArrayList<>();
            LocalDate fecha = fecha(celda(v, idx.get("fecha")), errores);
            BigDecimal peso = numero(celda(v, idx.get("peso")), errores);
            filas.add(new Fila(n + 1, base, entero(celda(v, idx.get("origen"))), celda(v, idx.get("bodega")),
                    entero(celda(v, idx.get("maquina"))), celda(v, idx.get("turno")),
                    trans, fecha, peso, entero(celda(v, idx.get("cert"))), errores));
        }
        return new Resultado(filas, lineas.size(), List.of());
    }

    /* ---------------------------------------------------------------- */

    static char separador(String cabecera) {
        int coma = cuenta(cabecera, ','), pc = cuenta(cabecera, ';'), tab = cuenta(cabecera, '\t');
        if (tab >= coma && tab >= pc && tab > 0) return '\t';
        return pc > coma ? ';' : ',';
    }

    private static int cuenta(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    /** Parte una línea CSV respetando comillas dobles. */
    static List<String> partir(String linea, char sep) {
        List<String> r = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        boolean comillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char c = linea.charAt(i);
            if (comillas) {
                if (c == '"' && i + 1 < linea.length() && linea.charAt(i + 1) == '"') { b.append('"'); i++; }
                else if (c == '"') comillas = false;
                else b.append(c);
            } else if (c == '"') {
                comillas = true;
            } else if (c == sep) {
                r.add(b.toString());
                b.setLength(0);
            } else {
                b.append(c);
            }
        }
        r.add(b.toString());
        return r;
    }

    private static String celda(List<String> v, Integer i) {
        if (i == null || i >= v.size()) return null;
        String s = v.get(i).trim();
        return s.isEmpty() || s.startsWith("#") ? null : s;
    }

    /** «217699.0» → «217699»; «05» se conserva. */
    static String entero(String s) {
        if (s == null) return null;
        if (s.matches("\\d+[.,]0+")) return s.substring(0, s.indexOf(s.contains(".") ? '.' : ','));
        return s;
    }

    static String normalizar(String s) {
        String t = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return t.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static final DateTimeFormatter[] FECHAS = {
            DateTimeFormatter.ofPattern("d/M/uuuu"), DateTimeFormatter.ofPattern("d/M/uu"),
            DateTimeFormatter.ofPattern("d-M-uuuu"), DateTimeFormatter.ofPattern("d.M.uuuu")
    };

    static LocalDate fecha(String s, List<String> errores) {
        if (s == null) { errores.add("Sin fecha"); return null; }
        String t = s.length() >= 10 && s.charAt(4) == '-' ? s.substring(0, 10) : s.split("\\s+")[0];
        try { return LocalDate.parse(t); } catch (DateTimeParseException ignorada) { /* sigue */ }
        for (DateTimeFormatter f : FECHAS) {
            try { return LocalDate.parse(t, f); } catch (DateTimeParseException ignorada) { /* sigue */ }
        }
        if (t.matches("\\d{5}(\\.\\d+)?")) {                       // número de serie de Excel
            return LocalDate.of(1899, 12, 30).plusDays((long) Double.parseDouble(t));
        }
        errores.add("Fecha no reconocida: «" + s + "»");
        return null;
    }

    static BigDecimal numero(String s, List<String> errores) {
        if (s == null) { errores.add("Sin peso"); return null; }
        String t = s.replace(" ", "").replace(" ", "");
        int coma = t.lastIndexOf(','), punto = t.lastIndexOf('.');
        if (coma >= 0 && punto >= 0) {
            t = coma > punto ? t.replace(".", "").replace(',', '.') : t.replace(",", "");
        } else if (coma >= 0) {
            // «1,234» con tres decimales exactos es separador de miles en el KARDEX (pesos enteros)
            t = t.matches("\\d{1,3}(,\\d{3})+") ? t.replace(",", "") : t.replace(',', '.');
        }
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException e) {
            errores.add("Peso no numérico: «" + s + "»");
            return null;
        }
    }
}
