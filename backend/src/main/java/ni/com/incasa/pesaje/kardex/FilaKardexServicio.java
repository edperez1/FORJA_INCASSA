package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.AreaRepositorio;
import ni.com.incasa.pesaje.catalogo.Maquina;
import ni.com.incasa.pesaje.catalogo.MaquinaRepositorio;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.catalogo.ProductoRepositorio;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Texto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoPeticion;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Captura «como en el Excel»: se teclean las mismas columnas de la hoja
 * Movimientos (Base, Origen, Bodega, Maq, Turn, Trans, Fecha, Peso, Cert.) y el
 * sistema deduce lo que el Excel sacaba con fórmulas (código, descripción,
 * origen y destino), con la MISMA lógica de la importación.
 */
@Service
public class FilaKardexServicio {

    public record Fila(String base, String origen, String bodega, String maq, String turno, String trans,
                       LocalDate fecha, BigDecimal pesoKg, String certificado, String observaciones) { }

    /** Lo que el Excel calcularía para esa fila. */
    public record Vista(boolean valida, List<String> errores, List<String> avisos, String tipo, Long productoId,
                        String codigo, String descripcion, String origen, String origenCodigo, String destino,
                        String destinoCodigo, String maquina, String turno) { }

    private final CatalogoKardexServicio catalogo;
    private final MovimientoServicio movimientos;
    private final AreaRepositorio areas;
    private final ProductoRepositorio productos;
    private final MaquinaRepositorio maquinas;

    public FilaKardexServicio(CatalogoKardexServicio catalogo, MovimientoServicio movimientos, AreaRepositorio areas,
                              ProductoRepositorio productos, MaquinaRepositorio maquinas) {
        this.catalogo = catalogo;
        this.movimientos = movimientos;
        this.areas = areas;
        this.productos = productos;
        this.maquinas = maquinas;
    }

    @Transactional(readOnly = true)
    public Vista probar(SesionActual s, Fila f) {
        s.exigir(Permiso.CONSULTAR);
        return vista(resolver(f));
    }

    @Transactional
    public MovimientoDto guardar(SesionActual s, Fila f) {
        ResolutorKardex.Resuelto r = resolver(f);
        if (!r.valido()) throw ApiExcepcion.validacion("base", String.join(" · ", r.errores()));
        return movimientos.registrar(s, new MovimientoPeticion(r.tipo().name(),
                f.fecha() == null ? LocalDate.now(ni.com.incasa.pesaje.comun.Planta.ZONA) : f.fecha(),
                r.productoId(), r.origenId(), r.destinoId(), r.pesoKg(), null, null, r.certificado(), null, null,
                r.maquinaId(), r.turno(), null, Texto.opcional(f.observaciones())));
    }

    private ResolutorKardex.Resuelto resolver(Fila f) {
        String origen = Texto.opcional(f.origen());
        // En el Excel la columna Origen lleva el código (11); aquí también se acepta la abreviatura (MAL).
        if (origen != null && !origen.matches("[\\d.]+")) {
            origen = areas.findFirstByAbreviaturaIgnoreCase(origen).map(Area::getCodigoContable).orElse(origen);
        }
        LectorKardexCsv.Fila fila = new LectorKardexCsv.Fila(0, Texto.opcional(f.base()), origen, Texto.opcional(f.bodega()),
                Texto.opcional(f.maq()), Texto.opcional(f.turno()), Texto.opcional(f.trans()),
                f.fecha() == null ? LocalDate.now(ni.com.incasa.pesaje.comun.Planta.ZONA) : f.fecha(),
                f.pesoKg(), Texto.opcional(f.certificado()), new ArrayList<>());
        return ResolutorKardex.resolver(fila, catalogo.vista());
    }

    private Vista vista(ResolutorKardex.Resuelto r) {
        Producto p = r.productoId() == null ? null : productos.findById(r.productoId()).orElse(null);
        Area o = r.origenId() == null ? null : areas.findById(r.origenId()).orElse(null);
        Area d = r.destinoId() == null ? null : areas.findById(r.destinoId()).orElse(null);
        Maquina q = r.maquinaId() == null ? null : maquinas.findById(r.maquinaId()).orElse(null);
        return new Vista(r.valido(), r.errores(), r.avisos(), r.tipo() == null ? null : r.tipo().name(),
                p == null ? null : p.getId(), p == null ? null : p.getCodigoContable(), p == null ? null : p.getNombre(),
                o == null ? null : o.getAbreviatura(), o == null ? null : o.getCodigoContable(),
                d == null ? null : d.getAbreviatura(), d == null ? null : d.getCodigoContable(),
                q == null ? null : q.getCodigo(), r.turno());
    }
}
