package ni.com.incasa.pesaje.kardex;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica los cálculos del KARDEX contra los registros REALES de noviembre
 * de 2026 (docs/kardex-datos/movimientos-noviembre-2026.csv, exportado de la
 * hoja Movimientos de «KARDEX Noviembre 3.xlsx»).
 *
 * Las cifras esperadas son las celdas del Excel indicadas en cada caso. Donde
 * el Excel está mal (filtro por turno, rangos truncados) se espera la cifra
 * correcta y se documenta la diferencia.
 *
 * No necesita base de datos: lee el CSV con {@link LectorKardexCsv}, lo
 * resuelve con {@link ResolutorKardex} y calcula con {@link CalculoKardex}.
 */
class KardexExcelVerificacionTest {

    private static final LocalDate DESDE = LocalDate.of(2026, 11, 1);
    private static final LocalDate HASTA = LocalDate.of(2026, 11, 21);

    /* ------------------------------------------------------------------
     *  Catálogo de prueba: centros del Catalog CC y productos por código
     *  contable (columna Codigo del propio CSV).
     * ----------------------------------------------------------------*/

    private static final String[][] CENTROS = {
            {"ALA", "00", "ORIGEN"}, {"SEM", "01", "BODEGA"}, {"TRE", "02", "PLANTA"}, {"RET", "03", "PLANTA"},
            {"REC", "04", "PLANTA"}, {"GAL", "05", "PLANTA"}, {"REG", "05", "PLANTA"}, {"CLA", "06", "PLANTA"},
            {"GRA", "07", "PLANTA"}, {"ROL", "08", "PLANTA"}, {"ALT", "08", "PLANTA"}, {"ALG", "08", "PLANTA"},
            {"ALR", "08", "PLANTA"}, {"VAR", "09", "PLANTA"}, {"PUA", "10", "PLANTA"}, {"MAL", "11", "PLANTA"},
            {"MES", "12", "PLANTA"}, {"DES", "13", "BODEGA"}, {"PT", "14", "BODEGA"}, {"CAR", "15.0", "DESTINO"},
            {"VTA", "15.10", "DESTINO"}, {"SEG", "15.12", "DESTINO"}, {"IMP", "00", "ORIGEN"}, {"AMA", "19", "DESTINO"},
            {"END", "20", "PLANTA"}
    };

    static final class Cat implements ResolutorKardex.Catalogo {
        final Map<String, Long> abrev = new HashMap<>(), codigo = new HashMap<>(), idKardex = new HashMap<>(),
                alias = new HashMap<>(), productoPorCodigo = new HashMap<>();
        final Map<Long, String> clase = new HashMap<>(), codigoDe = new HashMap<>();
        final Map<Long, Long> padre = new HashMap<>();

        Cat(String csv) {
            long id = 1;
            for (String[] c : CENTROS) {
                abrev.put(c[0], id);
                codigo.putIfAbsent(c[1], id);
                clase.put(id, c[2]);
                id++;
            }
            padre.put(abrev.get("ALR"), abrev.get("REC"));
            padre.put(abrev.get("ALG"), abrev.get("ROL"));
            List<String> lineas = csv.lines().toList();
            List<String> cab = LectorKardexCsv.partir(lineas.get(0), ',');
            int iBase = cab.indexOf("Base"), iCod = cab.indexOf("Codigo");
            long pid = 1000;
            for (int i = 1; i < lineas.size(); i++) {
                List<String> v = LectorKardexCsv.partir(lineas.get(i), ',');
                String base = v.get(iBase).trim().toUpperCase(Locale.ROOT), cod = v.get(iCod).trim();
                if (base.isEmpty()) continue;
                Long p = productoPorCodigo.get(cod);
                if (p == null) { p = pid++; productoPorCodigo.put(cod, p); codigoDe.put(p, cod); }
                if (base.startsWith("SEM")) alias.put(base, p); else idKardex.put(base, p);
            }
        }

        @Override public Long productoPorIdKardex(String id) { return idKardex.get(id.toUpperCase(Locale.ROOT)); }
        @Override public Long productoPorAlias(String a) { return alias.get(a.toUpperCase(Locale.ROOT)); }
        @Override public Long areaDeAlias(String a) { return alias.containsKey(a.toUpperCase(Locale.ROOT)) ? abrev.get("SEM") : null; }
        @Override public Long areaPorAbreviatura(String a) { return abrev.get(a.toUpperCase(Locale.ROOT)); }
        @Override public Long areaPorCodigo(String c) { return codigo.get(c); }
        @Override public boolean esBodega(Long id) { return "BODEGA".equals(clase.get(id)); }
        @Override public Long maquina(Long areaId, String c) { return Long.valueOf(areaId * 100 + Long.parseLong(c)); }

        Set<Long> bodegas() {
            Set<Long> b = new HashSet<>();
            clase.forEach((k, v) -> { if ("BODEGA".equals(v)) b.add(k); });
            return b;
        }
        long a(String abreviatura) { return abrev.get(abreviatura); }
    }

    static String csv() {
        for (Path p : List.of(Path.of("../docs/kardex-datos/movimientos-noviembre-2026.csv"),
                              Path.of("docs/kardex-datos/movimientos-noviembre-2026.csv"))) {
            if (Files.exists(p)) {
                try { return Files.readString(p, StandardCharsets.UTF_8); }
                catch (IOException e) { throw new IllegalStateException(e); }
            }
        }
        throw new IllegalStateException("No se encontró docs/kardex-datos/movimientos-noviembre-2026.csv");
    }

    /** Lo que haría la importación: filas válidas en orden (fecha, fila), certificados por número. */
    private static final class Libro {
        final Cat cat;
        final List<CalculoKardex.Mov> movs = new ArrayList<>();
        final List<ResolutorKardex.Resuelto> errores = new ArrayList<>();
        final Map<String, Long> certs = new HashMap<>();
        int filas;

        Libro() {
            String texto = csv();
            cat = new Cat(texto);
            LectorKardexCsv.Resultado r = LectorKardexCsv.leer(texto);
            filas = r.filas().size();
            List<ResolutorKardex.Resuelto> ok = new ArrayList<>();
            for (LectorKardexCsv.Fila f : r.filas()) {
                ResolutorKardex.Resuelto x = ResolutorKardex.resolver(f, cat);
                if (x.valido()) ok.add(x); else errores.add(x);
            }
            ok.sort(Comparator.comparing(ResolutorKardex.Resuelto::fecha)
                    .thenComparingInt(x -> x.tipo().ordenDelDia())
                    .thenComparingInt(ResolutorKardex.Resuelto::fila));
            long id = 1;
            for (ResolutorKardex.Resuelto x : ok) {
                Long cert = x.certificado() == null ? null : certs.computeIfAbsent(x.certificado(), k -> (long) certs.size() + 1);
                movs.add(new CalculoKardex.Mov(id++, x.tipo(), x.fecha(), x.productoId(), x.origenId(), x.destinoId(),
                        x.pesoKg().doubleValue(), cert, x.turno(), x.maquinaId(), null));
            }
        }

        List<CalculoKardex.Mov> antes(LocalDate d) { return movs.stream().filter(m -> m.fecha().isBefore(d)).toList(); }
        List<CalculoKardex.Mov> entre(LocalDate a, LocalDate b) {
            return movs.stream().filter(m -> !m.fecha().isBefore(a) && !m.fecha().isAfter(b)).toList();
        }
    }

    private static final Libro LIBRO = new Libro();

    /** 03-02-0010 «Galvanizado - Retref.» está en la sección de galvanizado (TRE!142), no en la de retrefilado. */
    private static final Set<String> FUERA_DE_SECCION = Set.of("03-02-0010");

    private static double sum(Map<Long, CalculoKardex.FilaKardex> filas, String prefijoCodigo,
                              Function<CalculoKardex.FilaKardex, Double> campo) {
        double s = 0;
        for (CalculoKardex.FilaKardex f : filas.values()) {
            String c = LIBRO.cat.codigoDe.get(f.productoId);
            if (c.startsWith(prefijoCodigo) && !FUERA_DE_SECCION.contains(c)) s += campo.apply(f);
        }
        return CalculoKardex.redondear(s);
    }

    /* ==================================================================
     *  Lectura e importación
     * ================================================================*/

    @Test
    void leeYResuelveTodaLaHojaMovimientos() {
        assertEquals(5321, LIBRO.filas, "filas con datos de Movimientos (2 a 5322)");
        // Las 5 únicas filas rechazadas son desperdicios con peso 0 (TREDREC, RETDRE, MALDVI).
        assertEquals(5, LIBRO.errores.size());
        LIBRO.errores.forEach(e -> assertTrue(e.errores().get(0).contains("cero"), e.errores().toString()));

        Map<TipoMovimiento, Integer> n = new HashMap<>();
        LIBRO.movs.forEach(m -> n.merge(m.tipo(), 1, Integer::sum));
        assertEquals(468, n.get(TipoMovimiento.I).intValue());
        assertEquals(2290, n.get(TipoMovimiento.E).intValue());
        assertEquals(2356, n.get(TipoMovimiento.S).intValue());
        assertEquals(139, n.get(TipoMovimiento.D).intValue());
        assertEquals(24, n.get(TipoMovimiento.T).intValue());
        assertEquals(39, n.get(TipoMovimiento.DES).intValue(), "44 E con bodega DES menos 5 en cero");
        assertEquals(2882, LIBRO.certs.size(), "certificados distintos");
    }

    /* ==================================================================
     *  Kardex de la bodega SEM por familia (hojas TRE, GAL, ALA)
     * ================================================================*/

    private static Map<Long, CalculoKardex.FilaKardex> kardexSem() {
        return CalculoKardex.kardexBodega(LIBRO.antes(DESDE), LIBRO.entre(DESDE, HASTA), LIBRO.cat.a("SEM"));
    }

    @Test
    void trefiladoCoincideConTRE62() {
        var k = kardexSem();
        assertEquals(234717, sum(k, "02-", f -> f.saldoInicial), 0.01, "TRE!D62");
        assertEquals(579912, sum(k, "02-", f -> f.produccion.getOrDefault("A", 0.0)), 0.01, "TRE!E62");
        assertEquals(553543, sum(k, "02-", f -> f.produccion.getOrDefault("B", 0.0)), 0.01, "TRE!F62");
        assertEquals(39482, sum(k, "02-", CalculoKardex.FilaKardex::totalDevoluciones), 0.01, "TRE!P62");
        assertEquals(1161376, sum(k, "02-", CalculoKardex.FilaKardex::totalSalidas), 0.01, "TRE!AI62");
        assertEquals(246278, sum(k, "02-", CalculoKardex.FilaKardex::saldoFinal), 0.01, "TRE!AJ62");
    }

    @Test
    void retrefiladoYRolloCoincidenConTRE121yTRE129() {
        var k = kardexSem();
        assertEquals(32171, sum(k, "03-", f -> f.saldoInicial), 0.01, "TRE!D121");
        assertEquals(98238, sum(k, "03-", CalculoKardex.FilaKardex::totalProduccion), 0.01, "TRE!G121");
        assertEquals(29379, sum(k, "03-", CalculoKardex.FilaKardex::saldoFinal), 0.01, "TRE!AJ121");
        assertEquals(22497, sum(k, "08-", f -> f.saldoInicial), 0.01, "TRE!D129");
        assertEquals(71211, sum(k, "08-", CalculoKardex.FilaKardex::totalProduccion), 0.01, "TRE!G129");
        assertEquals(27578, sum(k, "08-", CalculoKardex.FilaKardex::saldoFinal), 0.01, "TRE!AJ129");
    }

    @Test
    void alambronCoincideConALA31() {
        var k = kardexSem();
        assertEquals(105548, sum(k, "00-", f -> f.saldoInicial), 0.01, "ALA!E31");
        assertEquals(1165419, sum(k, "00-", CalculoKardex.FilaKardex::totalProduccion), 0.01, "ALA!F31");
        assertEquals(4650, sum(k, "00-", CalculoKardex.FilaKardex::totalDevoluciones), 0.01, "ALA!G31");
        assertEquals(1164344, sum(k, "00-", CalculoKardex.FilaKardex::totalSalidas), 0.01, "ALA!H31");
        assertEquals(111273, sum(k, "00-", CalculoKardex.FilaKardex::saldoFinal), 0.01, "ALA!J31");
    }

    @Test
    void galvanizadoCorrigeElFiltroPorTurnoDeGAL52() {
        var k = kardexSem();
        // GAL!E52+F52 = 443 274 sólo suma turnos A y B; las 78 entradas importadas (IMP) no tienen turno.
        assertEquals(443274, sum(k, "05-02-", f -> f.produccion.getOrDefault("A", 0.0) + f.produccion.getOrDefault("B", 0.0)), 0.01, "GAL!G52");
        assertEquals(106492, sum(k, "05-02-", f -> f.produccion.getOrDefault(CalculoKardex.SIN_TURNO, 0.0)), 0.01,
                "galvanizado importado sin turno, omitido por el Excel");
        assertEquals(81086, sum(k, "05-02-", f -> f.saldoInicial), 0.01, "GAL!D52");
        assertEquals(558511, sum(k, "05-02-", CalculoKardex.FilaKardex::totalSalidas), 0.01, "GAL!AO52");
        // GAL!AP52 = 15 514 con dos productos en negativo; el saldo correcto suma lo importado.
        assertEquals(15514 + 106492, sum(k, "05-02-", CalculoKardex.FilaKardex::saldoFinal), 0.01);
        k.values().forEach(f -> assertTrue(f.saldoFinal() > -0.005, "ningún producto queda en negativo"));
    }

    /* ==================================================================
     *  Existencias y certificados
     * ================================================================*/

    @Test
    void existenciaSemCuadraConCertificadosAbiertos() {
        var ex = CalculoKardex.existencias(LIBRO.entre(LocalDate.of(1900, 1, 1), HASTA), LIBRO.cat.bodegas());
        long sem = LIBRO.cat.a("SEM");
        double total = ex.entrySet().stream().filter(e -> e.getKey().areaId() == sem).mapToDouble(Map.Entry::getValue).sum();
        assertEquals(546667.12, CalculoKardex.redondear(total), 0.01);

        Map<Long, List<CalculoKardex.Mov>> porCert = new HashMap<>();
        LIBRO.movs.forEach(m -> { if (m.certificadoId() != null) porCert.computeIfAbsent(m.certificadoId(), x -> new ArrayList<>()).add(m); });
        int abiertos = 0;
        double kg = 0;
        for (var l : porCert.values()) {
            CalculoKardex.Mov u = CalculoKardex.ultimo(l);
            if (u.destinoId() != null && u.destinoId() == sem) { abiertos++; kg += u.kg(); }
        }
        // 526 bobinas en SEM, como en el Excel, más las 5 cuya salida tiene fecha ANTERIOR a su entrada:
        // por fecha la bobina vuelve a quedar en SEM. El control de certificados las señala para corregir.
        assertEquals(531, abiertos);
        // kg por certificado = existencia − 1 578 kg sin certificado (15 entradas de GAL) + 10 567 kg de esas 5 bobinas.
        assertEquals(546667.12 - 1578 + 10567, CalculoKardex.redondear(kg), 0.01);
    }

    @Test
    void controlDeParesRepiteDifNum() {
        var control = CalculoKardex.controlCertificados(LIBRO.movs);
        assertEquals(2882, control.size());
        long pares = control.stream().filter(c -> c.kgEntrada() > 0 && c.kgSalida() > 0).count();
        assertEquals(2356, pares, "Movimientos!Q = 2");
        assertEquals(0, control.stream().filter(c -> Math.abs(c.diferenciaKg()) > 0.005).count(), "Movimientos!R = 0");
        assertEquals(0, control.stream().filter(CalculoKardex.ControlCertificado::productoDistinto).count(), "Movimientos!S = 0");
        assertEquals(5, control.stream().filter(CalculoKardex.ControlCertificado::salidaAntesDeEntrada).count(),
                "certificados 290733, 290788, 290871, 291892, 291893");
    }

    /* ==================================================================
     *  Diferencias por planta (DIF SEM, DIF PT)
     * ================================================================*/

    private static CalculoKardex.DiferenciaPlanta dif(String planta) {
        return CalculoKardex.diferenciaPlanta(LIBRO.entre(DESDE, HASTA), LIBRO.cat.a(planta),
                id -> LIBRO.cat.padre.getOrDefault(id, id));
    }

    @Test
    void diferenciasDePlantasDeSemielaborado() {
        var tre = dif("TRE");
        assertEquals(1164344, tre.recepcion(), 0.01, "DIF SEM!B8");
        assertEquals(4650, tre.devolucion(), 0.01, "DIF SEM!C8");
        assertEquals(13882, tre.desperdicio(), 0.01, "DIF SEM!D8");
        assertEquals(1133455, tre.informada(), 0.01, "DIF SEM!F8");
        assertEquals(-12357, tre.diferencia(), 0.01, "DIF SEM!G8");

        var ret = dif("RET");
        assertEquals(103807, ret.recepcion(), 0.01, "DIF SEM!B9");
        assertEquals(1147, ret.devolucion(), 0.01, "DIF SEM!C9");
        assertEquals(470, ret.desperdicio(), 0.01, "DIF SEM!D9");
        assertEquals(-3952, ret.diferencia(), 0.01, "DIF SEM!G9");

        // DIF SEM!F11 resta GAL!G43 (1 578 kg) para informarlo en otra fila: por planta va completo.
        var gal = dif("GAL");
        assertEquals(474267, gal.recepcion(), 0.01, "DIF SEM!B11");
        assertEquals(16232, gal.devolucion(), 0.01, "DIF SEM!C11");
        assertEquals(748, gal.desperdicio(), 0.01, "DIF SEM!D11");
        assertEquals(445179.12 + 1578, gal.informada(), 0.01);

        // Planta ROL = «ROLLO QQ» (DIF SEM fila 10) + «Rollos Galvanizados» (DIF PT fila 13, familia ALG).
        var rol = dif("ROL");
        assertEquals(72724 + 39374, rol.recepcion(), 0.01);
        assertEquals(1233 + 2734, rol.devolucion(), 0.01);
        assertEquals(71211 + 25774, rol.informada(), 0.01);
        assertEquals(-14 - 10866, rol.diferencia(), 0.01, "DIF SEM!G10 + DIF PT!G13");
    }

    @Test
    void diferenciasDePlantasDeTerminado() {
        assertEquals(-49109, dif("CLA").diferencia(), 0.01, "DIF PT!G8");
        assertEquals(-116414, dif("VAR").diferencia(), 0.01, "DIF PT!G9");
        var rec = dif("REC");                                   // familia ALR agrupada en REC
        assertEquals(80058, rec.recepcion(), 0.01, "DIF PT!B11");
        assertEquals(43137, rec.informada(), 0.01, "DIF PT!F11");
        assertEquals(-24131, rec.diferencia(), 0.01, "DIF PT!G11");
        assertEquals(-115132.96, dif("PUA").diferencia(), 0.01, "DIF PT!G14");
        assertEquals(-17322, dif("MAL").diferencia(), 0.01, "DIF PT!G18");
        assertEquals(-20538, dif("GRA").diferencia(), 0.01, "DIF PT!G19");
        // La producción terminada sólo está informada hasta el 14-nov: la diferencia no es definitiva.
        assertTrue(dif("CLA").informePendiente());
    }

    /* ==================================================================
     *  Rangos truncados del Excel (PUA-MAL, CLA-GRA, ROL-REC)
     * ================================================================*/

    @Test
    void salidasCompletasQueElExcelTruncaba() {
        var periodo = LIBRO.entre(DESDE, HASTA);
        assertEquals(393357, CalculoKardex.consumoPlanta(periodo, LIBRO.cat.a("PUA")).values().stream()
                .mapToDouble(CalculoKardex.Consumo::salidas).sum(), 0.01, "PUA-MAL sólo veía 86 858 kg (rango hasta fila 1 652)");
        assertEquals(172262, CalculoKardex.consumoPlanta(periodo, LIBRO.cat.a("CLA")).values().stream()
                .mapToDouble(CalculoKardex.Consumo::salidas).sum(), 0.01);
        assertEquals(80058, CalculoKardex.consumoPlanta(periodo, LIBRO.cat.a("REC")).values().stream()
                .mapToDouble(CalculoKardex.Consumo::salidas).sum(), 0.01);
    }
}
