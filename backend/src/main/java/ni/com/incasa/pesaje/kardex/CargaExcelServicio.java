package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.AreaRepositorio;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.catalogo.ProductoRepositorio;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConsumoContablePeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConteoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConteoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.LineaConteoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.ResumenImportacion;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Carga en el sistema todo lo que está REGISTRADO (tecleado) en
 * «KARDEX Noviembre 3.xlsx»; lo demás del Excel son fórmulas que el sistema
 * ya calcula a partir de estos datos:
 *
 *   1. Movimientos!A2:T5322  → libro de movimientos (5 321 filas; las 5 con
 *      peso 0 no se cargan). Pasa por la misma importación validada.
 *   2. N Lev Fis (columnas Físico C, J, Q, X) → un inventario físico de SEM
 *      con corte 21-11-2026, en BORRADOR: no ajusta ningún saldo hasta que
 *      alguien lo cierre y lo aplique.
 *   3. CONS (columnas «SISTEMA» H y S) → consumo aplicado en contabilidad de
 *      noviembre 2026 por planta y producto.
 *
 * Cada paso se salta si ya está cargado: pulsarlo dos veces no duplica nada.
 */
@Service
public class CargaExcelServicio {

    static final String CARPETA = "kardex/excel/";
    static final String MOVIMIENTOS = "movimientos-noviembre-2026.csv";
    static final String FISICO = "levantamiento-fisico-2026-11-21.csv";
    static final String CONSUMO = "consumo-aplicado-2026-11.csv";
    static final LocalDate CORTE_FISICO = LocalDate.of(2026, 11, 21);
    static final String NOTA_FISICO = "Levantamiento físico del Excel (hoja N Lev Fis, KARDEX Noviembre 3)";
    static final String DOC_CONSUMO = "EXCEL-CONS";

    public record Paso(String nombre, String estado, String detalle) { }
    public record Resultado(List<Paso> pasos) { }

    private final ImportacionServicio importacion;
    private final ImportacionRepositorio importaciones;
    private final InventarioFisicoServicio inventario;
    private final ConteoFisicoRepositorio conteos;
    private final ProductoRepositorio productos;
    private final AreaRepositorio areas;

    public CargaExcelServicio(ImportacionServicio importacion, ImportacionRepositorio importaciones,
                              InventarioFisicoServicio inventario,
                              ConteoFisicoRepositorio conteos, ProductoRepositorio productos, AreaRepositorio areas) {
        this.importacion = importacion;
        this.importaciones = importaciones;
        this.inventario = inventario;
        this.conteos = conteos;
        this.productos = productos;
        this.areas = areas;
    }

    /**
     * Una sola carga a la vez. La de noviembre tarda minutos; si alguien recarga
     * la página y vuelve a pulsar, la segunda chocaba con la primera en la base
     * y salía «Ocurrió un error en el servidor». Ahora recibe un aviso claro.
     */
    private final java.util.concurrent.atomic.AtomicBoolean enCurso = new java.util.concurrent.atomic.AtomicBoolean();

    private void exigirLibre() {
        if (!enCurso.compareAndSet(false, true)) {
            throw new ApiExcepcion(org.springframework.http.HttpStatus.CONFLICT, "CARGA_EN_CURSO",
                    "Ya hay una carga de los datos del Excel en curso: espera a que termine (puede tardar unos minutos)");
        }
    }

    /* Sin @Transactional: cada paso usa la transacción de su servicio. */
    public Resultado cargar(SesionActual s) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        exigirLibre();
        try {
            List<Paso> pasos = new ArrayList<>();
            pasos.add(movimientos(s));
            pasos.add(fisico(s));
            pasos.add(consumo(s));
            return new Resultado(pasos);
        } finally {
            enCurso.set(false);
        }
    }

    /**
     * Prueba: sólo las primeras N filas de la hoja Movimientos (filas 2 a N+1),
     * para comprobar a mano que el sistema las registra igual que el Excel.
     */
    public Resultado cargarPrimeras(SesionActual s, int n) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        if (n < 1 || n > 500) throw ApiExcepcion.validacion("primeras", "Entre 1 y 500 filas");
        exigirLibre();
        try {
            return cargarPrimerasLibre(s, n);
        } finally {
            enCurso.set(false);
        }
    }

    private Resultado cargarPrimerasLibre(SesionActual s, int n) {
        String[] lineas = leer(MOVIMIENTOS).split("\\R");
        StringBuilder sb = new StringBuilder(lineas[0]).append('\n');
        for (int i = 1; i <= n && i < lineas.length; i++) sb.append(lineas[i]).append('\n');
        String archivo = "movimientos-noviembre-2026-primeras-" + n + ".csv";
        try {
            ResumenImportacion r = importacion.importar(s, archivo, sb.toString(), true);
            return new Resultado(List.of(new Paso("Primeras " + n + " filas de Movimientos", "CARGADO",
                    r.validas() + " movimiento(s) de las filas 2 a " + (n + 1) + " de la hoja Movimientos"
                    + (r.conError() > 0 ? " · " + r.conError() + " con error" : ""))));
        } catch (ApiExcepcion e) {
            if ("IMPORTACION_REPETIDA".equals(e.codigo())) {
                return new Resultado(List.of(new Paso("Primeras " + n + " filas", "YA_CARGADO", "Ya estaban cargadas")));
            }
            throw e;
        }
    }

    private Paso movimientos(SesionActual s) {
        String nombre = "Movimientos (hoja Movimientos)";
        // Si ya se importó a mano el mismo archivo (aunque lo guardara otro programa), no se repite.
        var previa = importaciones.findAllByOrderByIdDesc().stream()
                .filter(i -> i.getArchivo() != null && i.getArchivo().toLowerCase().startsWith("movimientos-noviembre-2026")).findFirst();
        if (previa.isPresent()) {
            return new Paso(nombre, "YA_CARGADO", "Ya se importó «" + previa.get().getArchivo() + "» ("
                    + previa.get().getMovimientos() + " movimientos, por " + previa.get().getCreadoPor() + ")");
        }
        try {
            ResumenImportacion r = importacion.importar(s, MOVIMIENTOS, leer(MOVIMIENTOS), true);
            return new Paso(nombre, "CARGADO", r.validas() + " movimientos del " + r.desde() + " al " + r.hasta()
                    + (r.conError() > 0 ? " · " + r.conError() + " fila(s) sin cargar (peso 0 u otro error del Excel)" : ""));
        } catch (ApiExcepcion e) {
            if ("IMPORTACION_REPETIDA".equals(e.codigo())) return new Paso(nombre, "YA_CARGADO", "El archivo ya estaba importado");
            throw e;
        }
    }

    private Paso fisico(SesionActual s) {
        String nombre = "Inventario físico (hoja N Lev Fis)";
        Area sem = bodega("SEM");
        boolean existe = conteos.todos().stream().anyMatch(c -> CORTE_FISICO.equals(c.getFechaCorte())
                && c.getArea().getId().equals(sem.getId()) && NOTA_FISICO.equals(c.getObservaciones())
                && !ConteoFisico.ANULADO.equals(c.getEstado()));
        if (existe) return new Paso(nombre, "YA_CARGADO", "Ya existe el conteo de SEM al " + CORTE_FISICO);

        Map<String, Producto> porCodigo = porCodigo();
        List<LineaConteoPeticion> lineas = new ArrayList<>();
        List<String> faltan = new ArrayList<>();
        for (String[] f : filas(FISICO)) {
            Producto p = porCodigo.get(f[0]);
            if (p == null) { faltan.add(f[0]); continue; }
            lineas.add(new LineaConteoPeticion(p.getId(), new BigDecimal(f[1]), "Excel N Lev Fis!" + f[2]));
        }
        ConteoDto c = inventario.crear(s, new ConteoPeticion(CORTE_FISICO, sem.getId(), NOTA_FISICO));
        c = inventario.capturar(s, c.id(), lineas);
        return new Paso(nombre, "CARGADO", lineas.size() + " productos contados en SEM al " + CORTE_FISICO
                + " (borrador: revísalo y ciérralo para ver diferencias y ajustar)"
                + (faltan.isEmpty() ? "" : " · sin producto en el catálogo: " + String.join(", ", faltan)));
    }

    private Paso consumo(SesionActual s) {
        String nombre = "Consumo aplicado (hoja CONS)";
        Map<String, Producto> porCodigo = porCodigo();
        int n = 0;
        List<String> faltan = new ArrayList<>();
        for (String[] f : filas(CONSUMO)) {
            Area planta = areas.findFirstByAbreviaturaIgnoreCase(f[0]).orElse(null);
            Producto p = porCodigo.get(f[1]);
            if (planta == null || p == null) { faltan.add(f[0] + " " + f[1]); continue; }
            inventario.fijarConsumo(s, new ConsumoContablePeticion(2026, 11, planta.getId(), p.getId(), new BigDecimal(f[2]),
                    DOC_CONSUMO, "Excel CONS!" + f[3] + " (periodo del Excel: 16 al 21-11-2026)"));
            n++;
        }
        return new Paso(nombre, "CARGADO", n + " consumos aplicados de noviembre 2026"
                + (faltan.isEmpty() ? "" : " · no encontrados: " + String.join(", ", faltan)));
    }

    /* ---------------------------------------------------------------- */

    private Area bodega(String abreviatura) {
        return areas.findFirstByAbreviaturaIgnoreCase(abreviatura)
                .orElseThrow(() -> ApiExcepcion.validacion("areaId", "No existe la bodega " + abreviatura));
    }

    private Map<String, Producto> porCodigo() {
        Map<String, Producto> m = new HashMap<>();
        for (Producto p : productos.findAll()) {
            if (p.getCodigoContable() == null) continue;
            Producto antes = m.get(p.getCodigoContable());
            if (antes == null || (!antes.isActivo() && p.isActivo())) m.put(p.getCodigoContable(), p);
        }
        return m;
    }

    private static List<String[]> filas(String archivo) {
        List<String[]> r = new ArrayList<>();
        String[] lineas = leer(archivo).split("\\R");
        for (int i = 1; i < lineas.length; i++) {
            if (!lineas[i].isBlank()) r.add(lineas[i].trim().split(";"));
        }
        return r;
    }

    static String leer(String archivo) {
        try (InputStream in = new ClassPathResource(CARPETA + archivo).getInputStream()) {
            String t = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return t.startsWith("﻿") ? t.substring(1) : t;
        } catch (IOException e) {
            throw new IllegalStateException("No se encontró " + archivo + " dentro del sistema", e);
        }
    }
}
