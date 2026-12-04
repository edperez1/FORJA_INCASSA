package ni.com.incasa.pesaje.kardex;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Exporta movimientos con el MISMO formato de la hoja «Movimientos» de
 * «KARDEX Noviembre 3.xlsx» (columnas A:T, mismo encabezado), para cualquier
 * periodo: semana, mes, año o rango. El archivo se puede volver a importar.
 *
 * Columna por columna (ver docs/analisis-kardex-incasa.md §4.1):
 *   A Base       Id KARDEX; «SEM»+Id cuando la salida sale de la bodega SEM
 *   B (2)        MID(A,1,3)
 *   C Codigo     código contable
 *   D Origen     código del centro de origen; si no tiene (saldo inicial),
 *                el de la familia del producto, como el VLOOKUP del Excel
 *   E Bodega     abreviatura del destino
 *   F Destino    código del destino
 *   G Descripción, H N. (número del producto, 0 si no tiene)
 *   I Maq, J y K vacías, L Turn
 *   M Trans      I/E/S/D/T; el desperdicio DES se escribe «E» con bodega DES,
 *                como en el Excel
 *   N Fecha dd/mm/aaaa, O Peso (kg), P Cert.
 *   Q Repite     cuántas veces aparece el certificado en el archivo (COUNTIF)
 *   R Dif.       si Repite = 2: Σ S − Σ E − Σ I − Σ D del certificado; si no, 0
 *   S Num        igual que R con la columna N.
 *   T TRE        siempre 0 (lógica obsoleta del Excel, se conserva la columna)
 *
 * Es un cálculo puro: no toca la base de datos.
 */
public final class ExportadorKardex {

    public static final String ENCABEZADO =
            "Base,2,Codigo,Origen,Bodega,Destino,Descripción,N.,Maq,,,Turn,Trans,Fecha,Peso (kg),Cert.,Repite,Dif.,Num,TRE";

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Un movimiento ya resuelto a textos del catálogo. */
    public record Linea(String idKardex, String codigoContable, String descripcion, Integer numero,
                        String familiaCodigo, TipoMovimiento tipo, LocalDate fecha,
                        String origenAbreviatura, String origenCodigo,
                        String destinoAbreviatura, String destinoCodigo,
                        String maquina, String turno, BigDecimal pesoKg, String certificado) { }

    private ExportadorKardex() { }

    public static String trans(TipoMovimiento t) {
        return t == TipoMovimiento.DES ? "E" : t.name();
    }

    public static String base(Linea l) {
        String id = l.idKardex() == null || l.idKardex().isBlank()
                ? (l.codigoContable() == null ? "" : l.codigoContable()) : l.idKardex();
        boolean desdeSem = (l.tipo() == TipoMovimiento.S || l.tipo() == TipoMovimiento.TR)
                && "SEM".equalsIgnoreCase(l.origenAbreviatura());
        return desdeSem ? "SEM" + id : id;
    }

    public static String csv(List<Linea> lineas) {
        // Repite / Dif. / Num se calculan sobre el propio archivo, como el COUNTIF/SUMIFS de la hoja.
        Map<String, Integer> repite = new HashMap<>();
        Map<String, BigDecimal> dif = new HashMap<>();
        Map<String, Long> num = new HashMap<>();
        for (Linea l : lineas) {
            String c = cert(l);
            if (c == null) continue;
            repite.merge(c, 1, Integer::sum);
            int signo = signo(trans(l.tipo()));
            if (signo != 0) {
                dif.merge(c, l.pesoKg().multiply(BigDecimal.valueOf(signo)), BigDecimal::add);
                num.merge(c, (long) signo * (l.numero() == null ? 0 : l.numero()), Long::sum);
            }
        }

        StringBuilder sb = new StringBuilder(lineas.size() * 120 + 200);
        sb.append('﻿').append(ENCABEZADO).append("\r\n");
        for (Linea l : lineas) {
            String b = base(l);
            String c = cert(l);
            int rep = c == null ? 0 : repite.get(c);
            String origen = l.origenCodigo() != null ? l.origenCodigo() : l.familiaCodigo();
            String[] v = {
                    b,
                    b.length() <= 3 ? b : b.substring(0, 3),
                    t(l.codigoContable()),
                    t(origen),
                    t(l.destinoAbreviatura()),
                    t(l.destinoCodigo()),
                    descripcion(l),
                    String.valueOf(l.numero() == null ? 0 : l.numero()),
                    t(l.maquina()),
                    "", "",
                    t(l.turno()),
                    trans(l.tipo()),
                    l.fecha().format(FECHA),
                    numero(l.pesoKg()),
                    c == null ? "" : c,
                    String.valueOf(rep),
                    rep == 2 ? numero(dif.get(c)) : "0",
                    rep == 2 ? String.valueOf(num.get(c)) : "0",
                    "0"
            };
            for (int i = 0; i < v.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(campo(v[i]));
            }
            sb.append("\r\n");
        }
        return sb.toString();
    }

    /** Signo de la columna en la fórmula Dif. del Excel: + S, − E, − I, − D. */
    private static int signo(String trans) {
        return switch (trans) {
            case "S" -> 1;
            case "E", "I", "D" -> -1;
            default -> 0;
        };
    }

    private static String cert(Linea l) {
        return l.certificado() == null || l.certificado().isBlank() ? null : l.certificado();
    }

    /** El catálogo añadió « · código» a las descripciones repetidas: se quita para que sea igual al Excel. */
    private static String descripcion(Linea l) {
        String d = t(l.descripcion());
        String sufijo = " · " + t(l.codigoContable());
        return d.endsWith(sufijo) ? d.substring(0, d.length() - sufijo.length()) : d;
    }

    private static String numero(BigDecimal n) {
        if (n == null) return "0";
        BigDecimal s = n.stripTrailingZeros();
        if (s.signum() == 0) return "0";
        return s.scale() < 0 ? s.setScale(0).toPlainString() : s.toPlainString();
    }

    private static String t(String s) { return s == null ? "" : s; }

    private static String campo(String s) {
        if (s.indexOf(',') < 0 && s.indexOf('"') < 0 && s.indexOf('\n') < 0) return s;
        return '"' + s.replace("\"", "\"\"") + '"';
    }
}
