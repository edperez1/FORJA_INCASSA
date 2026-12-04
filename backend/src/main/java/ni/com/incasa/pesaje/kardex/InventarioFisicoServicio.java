package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.AreaRepositorio;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.catalogo.ProductoRepositorio;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.comun.Texto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConsumoContablePeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConteoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConteoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.LineaConteoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.LineaConteoPeticion;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Inventario físico (N Lev Fis) y consumo contable (columna SISTEMA de CONS).
 *
 * Conteo físico:
 *   BORRADOR  se capturan los kg contados por producto.
 *   CERRADO   se fija el saldo del KARDEX a la MISMA fecha de corte y la diferencia.
 *   AJUSTADO  (opcional, decisión explícita) se generan movimientos AJ por las
 *             diferencias. Nunca se ajusta solo.
 */
@Service
public class InventarioFisicoServicio {

    private final ConteoFisicoRepositorio conteos;
    private final ConteoFisicoDetalleRepositorio lineas;
    private final ConsumoContableRepositorio contable;
    private final AreaRepositorio areas;
    private final ProductoRepositorio productos;
    private final ReporteKardexServicio reportes;
    private final MovimientoServicio movimientos;
    private final PeriodoServicio periodos;
    private final Auditor auditor;

    public InventarioFisicoServicio(ConteoFisicoRepositorio conteos, ConteoFisicoDetalleRepositorio lineas,
                                    ConsumoContableRepositorio contable, AreaRepositorio areas,
                                    ProductoRepositorio productos, ReporteKardexServicio reportes,
                                    MovimientoServicio movimientos, PeriodoServicio periodos, Auditor auditor) {
        this.conteos = conteos;
        this.lineas = lineas;
        this.contable = contable;
        this.areas = areas;
        this.productos = productos;
        this.reportes = reportes;
        this.movimientos = movimientos;
        this.periodos = periodos;
        this.auditor = auditor;
    }

    /* ====================================================================
     *  Conteos
     * ==================================================================*/

    @Transactional(readOnly = true)
    public List<ConteoDto> listar() {
        return conteos.todos().stream().map(c -> dto(c, false)).toList();
    }

    @Transactional(readOnly = true)
    public ConteoDto detalle(Long id) {
        return dto(cargar(id), true);
    }

    @Transactional
    public ConteoDto crear(SesionActual s, ConteoPeticion p) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        Area a = areas.findById(p.areaId()).orElseThrow(() -> ApiExcepcion.validacion("areaId", "La bodega no existe"));
        if (!a.esBodega()) throw ApiExcepcion.validacion("areaId", "El inventario físico se hace en una bodega (SEM, DES, PT)");
        if (p.fechaCorte().isAfter(ReporteKardexServicio.hoy())) throw ApiExcepcion.validacion("fechaCorte", "La fecha de corte no puede ser futura");
        ConteoFisico c = conteos.saveAndFlush(new ConteoFisico(p.fechaCorte(), a, Texto.opcional(p.observaciones()), s.usuario()));
        auditor.anotar(s.usuario(), "ALTA_CONTEO", "conteo_fisico", c.getId(), a.etiqueta() + " · corte " + p.fechaCorte());
        return dto(c, true);
    }

    /** Agrega o reemplaza los kg contados de un producto. */
    @Transactional
    public ConteoDto capturar(SesionActual s, Long id, List<LineaConteoPeticion> ls) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        ConteoFisico c = borrador(id);
        for (LineaConteoPeticion l : ls) {
            Producto p = productos.findById(l.productoId()).orElseThrow(() -> ApiExcepcion.validacion("productoId", "Producto inexistente"));
            BigDecimal kg = l.kgFisico().setScale(2, RoundingMode.HALF_UP);
            ConteoFisicoDetalle d = lineas.findByConteoIdAndProductoId(id, p.getId()).orElse(null);
            if (d == null) lineas.save(new ConteoFisicoDetalle(id, p, kg, Texto.opcional(l.observaciones())));
            else { d.setKgFisico(kg); d.setObservaciones(Texto.opcional(l.observaciones())); }
        }
        auditor.anotar(s.usuario(), "CAPTURA_CONTEO", "conteo_fisico", id, ls.size() + " línea(s)");
        lineas.flush();
        return dto(c, true);
    }

    @Transactional
    public ConteoDto quitarLinea(SesionActual s, Long id, Long lineaId) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        ConteoFisico c = borrador(id);
        ConteoFisicoDetalle d = lineas.findById(lineaId).filter(x -> x.getConteoId().equals(id))
                .orElseThrow(() -> ApiExcepcion.noEncontrado("La línea"));
        // Un borrador es captura en curso: quitar una línea mal tecleada no altera ningún saldo.
        lineas.delete(d);
        lineas.flush();
        return dto(c, true);
    }

    /** Fija el saldo del KARDEX a la fecha de corte (también para productos con existencia no contados). */
    @Transactional
    public ConteoDto cerrar(SesionActual s, Long id) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        ConteoFisico c = borrador(id);
        KardexDtos.Existencias ex = reportes.existencias(c.getFechaCorte(), c.getArea().getId(), null, null);
        Map<Long, Double> kardex = new java.util.HashMap<>();
        ex.filas().forEach(f -> kardex.put(f.productoId(), f.kg()));
        List<ConteoFisicoDetalle> actuales = lineas.deConteo(id);
        for (ConteoFisicoDetalle d : actuales) {
            d.setKgKardex(BigDecimal.valueOf(kardex.getOrDefault(d.getProducto().getId(), 0.0)).setScale(2, RoundingMode.HALF_UP));
            kardex.remove(d.getProducto().getId());
        }
        // Lo que el KARDEX dice que hay y no se contó, se registra con físico 0.
        for (var e : kardex.entrySet()) {
            if (Math.abs(e.getValue()) < 0.005) continue;
            Producto p = productos.findById(e.getKey()).orElseThrow();
            ConteoFisicoDetalle d = new ConteoFisicoDetalle(id, p, BigDecimal.ZERO.setScale(2), "No contado: se asume 0");
            d.setKgKardex(BigDecimal.valueOf(e.getValue()).setScale(2, RoundingMode.HALF_UP));
            lineas.save(d);
        }
        c.cambiarEstado(ConteoFisico.CERRADO, s.usuario());
        auditor.anotar(s.usuario(), "CIERRE_CONTEO", "conteo_fisico", id, c.getArea().etiqueta() + " · corte " + c.getFechaCorte());
        lineas.flush();
        return dto(c, true);
    }

    /** Genera movimientos AJ por cada diferencia. Decisión explícita de quien gestiona inventario. */
    @Transactional
    public ConteoDto ajustar(SesionActual s, Long id, String motivo) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        ConteoFisico c = cargar(id);
        if (!ConteoFisico.CERRADO.equals(c.getEstado())) {
            throw new ApiExcepcion(HttpStatus.CONFLICT, "CONTEO_NO_CERRADO", "Cierra primero el conteo para fijar el saldo del KARDEX");
        }
        String m = Texto.obligatorio("motivo", motivo, "Explica por qué se ajusta el KARDEX al físico");
        periodos.exigirAbierto(c.getFechaCorte());
        int n = 0;
        for (ConteoFisicoDetalle d : lineas.deConteo(id)) {
            if (d.getKgKardex() == null) continue;
            BigDecimal dif = d.getKgFisico().subtract(d.getKgKardex());
            if (dif.abs().compareTo(new BigDecimal("0.01")) < 0) continue;
            boolean sube = dif.signum() > 0;
            Movimiento mv = new Movimiento(TipoMovimiento.AJ, c.getFechaCorte(), d.getProducto(),
                    sube ? null : c.getArea(), sube ? c.getArea() : null, dif.abs(), s.usuario());
            mv.setRegistro("AJUSTE");
            mv.setDocumento("CONTEO-" + id);
            mv.setObservaciones("Ajuste por inventario físico del " + c.getFechaCorte() + ": " + m);
            movimientos.guardarDirecto(mv);
            n++;
        }
        c.cambiarEstado(ConteoFisico.AJUSTADO, s.usuario());
        auditor.anotar(s.usuario(), "AJUSTE_CONTEO", "conteo_fisico", id, n + " ajuste(s) · " + m);
        return dto(c, true);
    }

    @Transactional
    public void anular(SesionActual s, Long id) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        ConteoFisico c = cargar(id);
        if (ConteoFisico.AJUSTADO.equals(c.getEstado())) {
            throw new ApiExcepcion(HttpStatus.CONFLICT, "CONTEO_AJUSTADO", "El conteo ya generó ajustes: anula los movimientos AJ si hace falta");
        }
        c.cambiarEstado(ConteoFisico.ANULADO, s.usuario());
        auditor.anotar(s.usuario(), "ANULACION_CONTEO", "conteo_fisico", id, c.getArea().etiqueta());
    }

    private ConteoFisico cargar(Long id) {
        return conteos.findById(id).orElseThrow(() -> ApiExcepcion.noEncontrado("El inventario físico"));
    }

    private ConteoFisico borrador(Long id) {
        ConteoFisico c = cargar(id);
        if (!ConteoFisico.BORRADOR.equals(c.getEstado())) {
            throw new ApiExcepcion(HttpStatus.CONFLICT, "CONTEO_CERRADO", "El inventario físico ya no está en borrador");
        }
        return c;
    }

    private ConteoDto dto(ConteoFisico c, boolean conLineas) {
        List<LineaConteoDto> ls = new ArrayList<>();
        double tf = 0, tk = 0;
        for (ConteoFisicoDetalle d : lineas.deConteo(c.getId())) {
            double f = d.getKgFisico().doubleValue();
            Double k = d.getKgKardex() == null ? null : d.getKgKardex().doubleValue();
            tf += f;
            tk += k == null ? 0 : k;
            if (conLineas) {
                ls.add(new LineaConteoDto(d.getId(), d.getProducto().getId(), d.getProducto().getNombre(),
                        d.getProducto().getCodigoContable(), f, k, k == null ? null : CalculoKardex.redondear(f - k), d.getObservaciones()));
            }
        }
        return new ConteoDto(c.getId(), c.getFechaCorte(), c.getArea().getId(), c.getArea().etiqueta(), c.getEstado(),
                c.getObservaciones(), c.getCreadoPor(), c.getCreadoEn(), c.getCerradoPor(), c.getCerradoEn(), ls,
                CalculoKardex.redondear(tf), CalculoKardex.redondear(tk), CalculoKardex.redondear(tf - tk));
    }

    /* ====================================================================
     *  Consumo contable (lo aplicado en el sistema contable)
     * ==================================================================*/

    @Transactional
    public void fijarConsumo(SesionActual s, ConsumoContablePeticion p) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        if (p.mes() < 1 || p.mes() > 12) throw ApiExcepcion.validacion("mes", "Mes inválido");
        Area a = areas.findById(p.areaId()).orElseThrow(() -> ApiExcepcion.validacion("areaId", "La planta no existe"));
        Producto pr = productos.findById(p.productoId()).orElseThrow(() -> ApiExcepcion.validacion("productoId", "El producto no existe"));
        ConsumoContable c = contable.findByAnioAndMesAndAreaIdAndProductoId(p.anio(), p.mes(), a.getId(), pr.getId())
                .orElseGet(() -> new ConsumoContable(p.anio(), p.mes(), a, pr));
        c.fijar(p.kgAplicado().setScale(2, RoundingMode.HALF_UP), Texto.opcional(p.documento()), Texto.opcional(p.observaciones()), s.usuario());
        contable.save(c);
        auditor.anotar(s.usuario(), "CONSUMO_CONTABLE", "consumo_contable", c.getId(),
                p.anio() + "-" + p.mes() + " · " + a.getAbreviatura() + " · " + pr.etiqueta() + " · " + c.getKgAplicado().toPlainString() + " kg");
    }
}
