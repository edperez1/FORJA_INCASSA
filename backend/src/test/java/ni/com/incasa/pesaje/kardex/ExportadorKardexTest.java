package ni.com.incasa.pesaje.kardex;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ida y vuelta con los datos REALES de noviembre: hoja Movimientos → lo que
 * guarda el sistema (ResolutorKardex) → exportación → debe salir la misma hoja,
 * columna por columna.
 */
class ExportadorKardexTest {

    /** Columnas comparadas (índice en la hoja, A = 0). La G (descripción) sale del catálogo. */
    private static final int[] COLUMNAS = {0, 1, 2, 3, 4, 5, 7, 8, 11, 12, 13, 14, 15, 16, 17, 18, 19};
    private static final String LETRAS = "ABCDEFGHIJKLMNOPQRST";

    @Test
    void exportarDevuelveLaMismaHojaMovimientos() {
        String texto = KardexExcelVerificacionTest.csv();
        KardexExcelVerificacionTest.Cat cat = new KardexExcelVerificacionTest.Cat(texto);
        List<String> lineas = texto.lines().toList();

        // Catálogo inverso: área → abreviatura/código; producto → Id, código, descripción, N., familia.
        Map<Long, String> abrevDe = new HashMap<>(), codigoArea = new HashMap<>();
        cat.abrev.forEach((a, id) -> abrevDe.put(id, a));
        Map<String, String> codigoPorAbrev = new HashMap<>();
        // Mismo orden que el catálogo: el primer centro de cada código es el del VLOOKUP.
        Object[][] centros = centros();
        for (Object[] c : centros) { codigoArea.put(cat.abrev.get((String) c[0]), (String) c[1]); codigoPorAbrev.put((String) c[0], (String) c[1]); }

        Map<Long, String[]> prod = new HashMap<>();   // id → {idKardex, codigo, descripcion, numero, familiaCodigo}
        List<String> cab = LectorKardexCsv.partir(lineas.get(0), ',');
        for (int i = 1; i < lineas.size(); i++) {
            List<String> v = LectorKardexCsv.partir(lineas.get(i), ',');
            String base = v.get(0).trim().toUpperCase(Locale.ROOT);
            if (base.isEmpty() || base.startsWith("SEM")) continue;
            Long id = cat.productoPorIdKardex(base);
            prod.putIfAbsent(id, new String[]{v.get(0).trim(), v.get(2), v.get(6), v.get(7), codigoPorAbrev.get(v.get(1))});
        }
        // Productos que sólo aparecen como «SEM…»
        for (int i = 1; i < lineas.size(); i++) {
            List<String> v = LectorKardexCsv.partir(lineas.get(i), ',');
            String base = v.get(0).trim().toUpperCase(Locale.ROOT);
            if (!base.startsWith("SEM")) continue;
            Long id = cat.productoPorAlias(base);
            prod.putIfAbsent(id, new String[]{v.get(0).trim().substring(3), v.get(2), v.get(6), v.get(7), null});
        }

        List<ExportadorKardex.Linea> exportadas = new ArrayList<>();
        List<Integer> filas = new ArrayList<>();
        int invalidas = 0;
        for (LectorKardexCsv.Fila f : LectorKardexCsv.leer(texto).filas()) {
            ResolutorKardex.Resuelto x = ResolutorKardex.resolver(f, cat);
            if (!x.valido()) { invalidas++; continue; }
            String[] p = prod.get(x.productoId());
            String maq = x.maquinaId() == null ? null : String.valueOf(x.maquinaId() % 100);
            exportadas.add(new ExportadorKardex.Linea(p[0], p[1], p[2], Integer.valueOf(p[3]), p[4], x.tipo(), x.fecha(),
                    abrevDe.get(x.origenId()), codigoArea.get(x.origenId()),
                    abrevDe.get(x.destinoId()), codigoArea.get(x.destinoId()),
                    maq, x.turno(), x.pesoKg(), x.certificado()));
            filas.add(f.fila());
        }

        List<String> salida = ExportadorKardex.csv(exportadas).lines().toList();
        assertEquals(ExportadorKardex.ENCABEZADO, salida.get(0).substring(1), "encabezado");
        assertEquals(exportadas.size() + 1, salida.size(), "filas exportadas");

        Map<String, Integer> diferencias = new LinkedHashMap<>();
        Map<String, String> ejemplo = new LinkedHashMap<>();
        for (int i = 0; i < exportadas.size(); i++) {
            List<String> o = LectorKardexCsv.partir(lineas.get(filas.get(i) - 1), ',');
            List<String> e = LectorKardexCsv.partir(salida.get(i + 1), ',');
            for (int c : COLUMNAS) {
                String a = norm(o.get(c)), b = norm(e.get(c));
                if (!a.equals(b)) {
                    String k = String.valueOf(LETRAS.charAt(c));
                    diferencias.merge(k, 1, Integer::sum);
                    ejemplo.putIfAbsent(k, "fila " + filas.get(i) + ": Excel «" + a + "» / sistema «" + b + "»");
                }
            }
        }
        System.out.println("    filas exportadas: " + exportadas.size() + " · no importables (peso 0): " + invalidas);
        diferencias.forEach((k, n) -> System.out.println("    columna " + k + ": " + n + " diferencia(s) · p. ej. " + ejemplo.get(k)));
        assertTrue(diferencias.isEmpty(), "la exportación difiere de la hoja Movimientos: " + diferencias);
    }

    private static String norm(String s) {
        String t = s.trim();
        if (t.matches("-?\\d+\\.0+")) t = t.substring(0, t.indexOf('.'));
        return t.toUpperCase(Locale.ROOT);
    }

    private static Object[][] centros() {
        try {
            var f = KardexExcelVerificacionTest.class.getDeclaredField("CENTROS");
            f.setAccessible(true);
            String[][] c = (String[][]) f.get(null);
            Object[][] r = new Object[c.length][];
            for (int i = 0; i < c.length; i++) r[i] = new Object[]{c[i][0], c[i][1]};
            return r;
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
}
