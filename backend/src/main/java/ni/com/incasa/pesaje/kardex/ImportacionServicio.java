package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.EntityManager;
import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.Maquina;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.kardex.KardexDtos.ErrorFila;
import ni.com.incasa.pesaje.kardex.KardexDtos.ImportacionDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ResumenImportacion;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Importa la hoja «Movimientos» del KARDEX (CSV) al libro del sistema.
 *
 *  1. Previsualizar: lee, resuelve contra el catálogo y devuelve el resumen
 *     con los errores por fila. No guarda nada.
 *  2. Importar: guarda en una sola transacción las filas válidas (o nada, si
 *     hay errores y no se pidió omitirlos). El mismo archivo no se carga dos
 *     veces (huella SHA-256).
 *
 * Los certificados que no existen se registran con origen IMPORTACION y su
 * ubicación se recalcula al final con todos los movimientos.
 */
@Service
public class ImportacionServicio {

    private static final int MAX_LISTA = 300;
    private static final int MAX_BYTES = 20 * 1024 * 1024;

    private final ImportacionRepositorio importaciones;
    private final CertificadoRepositorio certificados;
    private final CertificadoServicio certificadoServicio;
    private final MovimientoServicio movimientoServicio;
    private final CatalogoKardexServicio catalogo;
    private final KardexConsultas consultas;
    private final PeriodoServicio periodos;
    private final Auditor auditor;
    private final EntityManager em;

    public ImportacionServicio(ImportacionRepositorio importaciones, CertificadoRepositorio certificados,
                               CertificadoServicio certificadoServicio, MovimientoServicio movimientoServicio,
                               CatalogoKardexServicio catalogo, KardexConsultas consultas, PeriodoServicio periodos,
                               Auditor auditor, EntityManager em) {
        this.importaciones = importaciones;
        this.certificados = certificados;
        this.certificadoServicio = certificadoServicio;
        this.movimientoServicio = movimientoServicio;
        this.catalogo = catalogo;
        this.consultas = consultas;
        this.periodos = periodos;
        this.auditor = auditor;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public List<ImportacionDto> listar() {
        return importaciones.findAllByOrderByIdDesc().stream().map(ImportacionDto::de).toList();
    }

    @Transactional(readOnly = true)
    public ResumenImportacion previsualizar(SesionActual s, String archivo, String contenido) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        Analisis a = analizar(archivo, contenido);
        return a.resumen(false, null);
    }

    @Transactional
    public ResumenImportacion importar(SesionActual s, String archivo, String contenido, boolean omitirErrores) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        Analisis a = analizar(archivo, contenido);
        if (importaciones.existsByHuella(a.huella)) {
            throw new ApiExcepcion(HttpStatus.CONFLICT, "IMPORTACION_REPETIDA", "Este archivo ya se importó antes");
        }
        if (!a.errores.isEmpty() && !omitirErrores) {
            throw new ApiExcepcion(HttpStatus.CONFLICT, "IMPORTACION_CON_ERRORES",
                    a.errores.size() + " fila(s) con errores: corrígelas o confirma importar sólo las válidas");
        }
        if (a.validas.isEmpty()) throw ApiExcepcion.validacion("contenido", "No hay filas válidas para importar");

        Importacion imp = importaciones.saveAndFlush(new Importacion(archivo.trim(), a.huella, a.filasConDatos, s.usuario()));
        CatalogoKardexServicio.Vista v = a.vista;

        // Certificados existentes y nuevos
        Map<String, Certificado> certs = new HashMap<>();
        List<String> numeros = a.validas.stream().map(ResolutorKardex.Resuelto::certificado).filter(x -> x != null).distinct().toList();
        for (int i = 0; i < numeros.size(); i += 1000) {
            certificados.conNumeros(numeros.subList(i, Math.min(i + 1000, numeros.size()))).forEach(c -> certs.put(c.getNumero(), c));
        }

        List<ResolutorKardex.Resuelto> orden = new ArrayList<>(a.validas);
        orden.sort(Comparator.comparing(ResolutorKardex.Resuelto::fecha)
                .thenComparingInt(r -> r.tipo().ordenDelDia())
                .thenComparingInt(ResolutorKardex.Resuelto::fila));
        Set<Certificado> tocados = new HashSet<>();
        int n = 0;
        for (ResolutorKardex.Resuelto r : orden) {
            Producto prod = v.productos().get(r.productoId());
            Area origen = r.origenId() == null ? null : v.areas().get(r.origenId());
            Area destino = r.destinoId() == null ? null : v.areas().get(r.destinoId());
            BigDecimal peso = r.pesoKg().setScale(2, RoundingMode.HALF_UP);
            Movimiento m = new Movimiento(r.tipo(), r.fecha(), prod, origen, destino, peso, s.usuario());
            m.setTurno(r.turno());
            m.setMaquina(r.maquinaId() == null ? null : em.getReference(Maquina.class, r.maquinaId()));
            m.setRegistro("IMPORTACION");
            m.setImportacionId(imp.getId());
            m.setFilaOrigen(r.fila());
            m.setDocumento(abreviar("KARDEX " + archivo.trim(), 40));
            if (r.certificado() != null) {
                Certificado c = certs.get(r.certificado());
                if (c == null) {
                    Area emisora = r.tipo().creaCertificado() && r.tipo() != TipoMovimiento.D ? origen : null;
                    c = certificadoServicio.crear(r.certificado(), prod, peso, r.fecha(), emisora, null, "IMPORTACION", s.usuario());
                    certs.put(r.certificado(), c);
                }
                m.setCertificado(c);
                tocados.add(c);
            }
            movimientoServicio.guardarDirecto(m);
            if (++n % 500 == 0) em.flush();
        }
        em.flush();
        certificadoServicio.recalcularVarios(tocados, consultas, v);
        imp.setMovimientos(n);
        imp.setObservaciones(a.errores.isEmpty() ? null : a.errores.size() + " fila(s) con errores omitidas");
        auditor.anotar(s.usuario(), "IMPORTACION_KARDEX", "importacion", imp.getId(),
                abreviar(archivo.trim() + " · " + n + " movimientos · " + tocados.size() + " certificados", 500));
        return a.resumen(true, imp.getId());
    }

    /* ---------------------------------------------------------------- */

    private Analisis analizar(String archivo, String contenido) {
        if (contenido == null || contenido.isBlank()) throw ApiExcepcion.validacion("contenido", "El archivo está vacío");
        if (contenido.length() > MAX_BYTES) throw ApiExcepcion.validacion("contenido", "El archivo pasa de 20 MB");
        LectorKardexCsv.Resultado leido = LectorKardexCsv.leer(contenido);
        if (!leido.faltantes().isEmpty()) {
            throw ApiExcepcion.validacion("contenido", "Faltan columnas de la hoja Movimientos: " + String.join(", ", leido.faltantes())
                    + ". Exporta la hoja «Movimientos» con su fila de encabezados.");
        }
        Analisis a = new Analisis();
        a.archivo = archivo;
        a.huella = huella(contenido);
        a.lineas = leido.lineas();
        a.filasConDatos = leido.filas().size();
        a.vista = catalogo.vista();
        for (LectorKardexCsv.Fila f : leido.filas()) {
            ResolutorKardex.Resuelto r = ResolutorKardex.resolver(f, a.vista);
            List<String> errores = new ArrayList<>(r.errores());
            if (r.fecha() != null && periodos.cerrado(r.fecha())) errores.add("La fecha " + r.fecha() + " cae en un periodo cerrado");
            r.avisos().forEach(x -> a.avisos.add(new ErrorFila(f.fila(), x)));
            if (!errores.isEmpty()) {
                errores.forEach(x -> a.errores.add(new ErrorFila(f.fila(), x)));
                continue;
            }
            a.validas.add(r);
            a.porTipo.merge(r.tipo().name(), 1, Integer::sum);
            a.kgPorTipo.merge(r.tipo().name(), r.pesoKg().doubleValue(), Double::sum);
            if (r.certificado() != null) a.numeros.add(r.certificado());
            if (a.desde == null || r.fecha().isBefore(a.desde)) a.desde = r.fecha();
            if (a.hasta == null || r.fecha().isAfter(a.hasta)) a.hasta = r.fecha();
        }
        List<String> nums = new ArrayList<>(a.numeros);
        for (int i = 0; i < nums.size(); i += 1000) {
            a.existentes += certificados.conNumeros(nums.subList(i, Math.min(i + 1000, nums.size()))).size();
        }
        a.repetido = importaciones.existsByHuella(a.huella);
        return a;
    }

    private static final class Analisis {
        String archivo, huella;
        int lineas, filasConDatos, existentes;
        boolean repetido;
        CatalogoKardexServicio.Vista vista;
        LocalDate desde, hasta;
        final List<ResolutorKardex.Resuelto> validas = new ArrayList<>();
        final List<ErrorFila> errores = new ArrayList<>();
        final List<ErrorFila> avisos = new ArrayList<>();
        final Map<String, Integer> porTipo = new TreeMap<>();
        final Map<String, Double> kgPorTipo = new TreeMap<>();
        final Set<String> numeros = new HashSet<>();

        ResumenImportacion resumen(boolean guardado, Long id) {
            Map<String, Double> kg = new LinkedHashMap<>();
            kgPorTipo.forEach((k, v) -> kg.put(k, CalculoKardex.redondear(v)));
            List<String> notas = new ArrayList<>();
            if (repetido && !guardado) notas.add("Este archivo ya se importó: volver a importarlo duplicaría los movimientos.");
            notas.add("Trans «E» con bodega DES se registra como desperdicio (DES).");
            notas.add("En las devoluciones se respeta la planta tecleada en la columna Origen.");
            return new ResumenImportacion(archivo, lineas, filasConDatos, validas.size(), filasConDatos - validas.size(),
                    porTipo, kg, numeros.size() - existentes, existentes, desde, hasta,
                    errores.subList(0, Math.min(MAX_LISTA, errores.size())),
                    avisos.subList(0, Math.min(MAX_LISTA, avisos.size())), guardado, id, notas);
        }
    }

    static String huella(String contenido) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(contenido.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String abreviar(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
