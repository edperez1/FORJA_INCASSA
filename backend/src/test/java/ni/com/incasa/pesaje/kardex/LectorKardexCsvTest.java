package ni.com.incasa.pesaje.kardex;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lectura del CSV de la hoja Movimientos en las variantes que produce Excel. */
class LectorKardexCsvTest {

    @Test
    void puntoYComaConDecimalComaYFechaDeSerie() {
        String csv = "Base;Bodega;Turn;Trans;Fecha;Peso (kg);Cert.\n"
                + "GALS9;SEM;B;E;46337;45,36;290001.0\n"
                + ";;;;;;\n"
                + "\"TRE14\";SEM;A;E;2026-11-05;1.234,5;290002\n";
        LectorKardexCsv.Resultado r = LectorKardexCsv.leer(csv);
        assertEquals(2, r.filas().size(), "la fila vacía se salta");
        LectorKardexCsv.Fila a = r.filas().get(0);
        assertEquals(LocalDate.of(2026, 11, 11), a.fecha(), "número de serie de Excel");
        assertEquals(new BigDecimal("45.36"), a.pesoKg());
        assertEquals("290001", a.certificado());
        LectorKardexCsv.Fila b = r.filas().get(1);
        assertEquals("TRE14", b.base());
        assertEquals(new BigDecimal("1234.5"), b.pesoKg());
        assertEquals(4, b.fila());
    }

    @Test
    void comaConMilesYFechaDiaMesAnio() {
        String csv = "Base,Bodega,Trans,Fecha,Peso (kg),Cert.\nALA5.5.8,SEM,I,31/10/2026,\"1,948\",264583\n";
        LectorKardexCsv.Fila f = LectorKardexCsv.leer(csv).filas().get(0);
        assertEquals(LocalDate.of(2026, 10, 31), f.fecha());
        assertEquals(new BigDecimal("1948"), f.pesoKg());
    }

    @Test
    void faltanColumnasObligatorias() {
        LectorKardexCsv.Resultado r = LectorKardexCsv.leer("Codigo,Descripción\n02-02-0052,Trefilado\n");
        assertTrue(r.faltantes().contains("Base"));
        assertTrue(r.faltantes().contains("Trans"));
    }

    @Test
    void erroresPorFila() {
        String csv = "Base,Bodega,Trans,Fecha,Peso (kg)\nTRE14,SEM,E,ayer,abc\n";
        List<String> e = new ArrayList<>(LectorKardexCsv.leer(csv).filas().get(0).errores());
        assertEquals(2, e.size());
    }

    @Test
    void codigosDeCentro() {
        assertEquals("05", ResolutorKardex.normalizarCodigo("5"));
        assertEquals("02", ResolutorKardex.normalizarCodigo("2.0"));
        assertEquals("15.1", ResolutorKardex.normalizarCodigo("15.1"));
        assertEquals("217699", CertificadoServicio.normalizar(" 217699.0 "));
    }
}
