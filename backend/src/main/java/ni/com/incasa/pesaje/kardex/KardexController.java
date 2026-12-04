package ni.com.incasa.pesaje.kardex;

import jakarta.validation.Valid;
import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.kardex.KardexDtos.Catalogo;
import ni.com.incasa.pesaje.kardex.KardexDtos.CentroDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.CentroPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.CertificadoCorreccion;
import ni.com.incasa.pesaje.kardex.KardexDtos.CertificadoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.CertificadoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.MaquinaDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MaquinaPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoCorreccion;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.Pagina;
import ni.com.incasa.pesaje.kardex.KardexDtos.ProductoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ProductoPeticion;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * KARDEX · catálogo, movimientos y certificados.
 *
 *   GET    /api/kardex/catalogo                     centros, productos, tipos, máquinas, unidades, configuración
 *   POST   /api/kardex/productos · PUT /{id}        producto del KARDEX
 *   POST   /api/kardex/centros   · PUT /{id}        centro de costo
 *   POST   /api/kardex/maquinas  · PUT /{id}        máquina
 *   GET    /api/kardex/movimientos                  libro filtrado y paginado
 *   POST   /api/kardex/movimientos                  registrar (I, E, S, D, T, DES, TR)
 *   PUT    /api/kardex/movimientos/{id}             corregir documento, observaciones, turno o máquina
 *   DELETE /api/kardex/movimientos/{id}?motivo=     anular
 *   GET    /api/kardex/certificados                 búsqueda
 *   GET    /api/kardex/certificados/{id}            trazabilidad
 *   GET    /api/kardex/certificados/numero/{n}      trazabilidad por número
 *   POST   /api/kardex/certificados                 registrar un certificado (sin movimiento)
 *   PUT    /api/kardex/certificados/{id}            relacionar con un pesaje / observaciones
 *   DELETE /api/kardex/certificados/{id}?motivo=    anular (sin movimientos vigentes)
 */
@RestController
@RequestMapping("/api/kardex")
public class KardexController {

    private static final int MAX_POR_PAGINA = 500;

    private final CatalogoKardexServicio catalogo;
    private final MovimientoServicio movimientos;
    private final MovimientoConsulta consulta;
    private final CertificadoServicio certificados;

    public KardexController(CatalogoKardexServicio catalogo, MovimientoServicio movimientos,
                            MovimientoConsulta consulta, CertificadoServicio certificados) {
        this.catalogo = catalogo;
        this.movimientos = movimientos;
        this.consulta = consulta;
        this.certificados = certificados;
    }

    /* ---- catálogo ---- */

    @GetMapping("/catalogo")
    public Catalogo catalogo(SesionActual s) {
        s.exigir(Permiso.CONSULTAR);
        return catalogo.catalogo();
    }

    @PostMapping("/productos")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductoDto crearProducto(SesionActual s, @Valid @RequestBody ProductoPeticion p) {
        return catalogo.crearProducto(s, p);
    }

    @PutMapping("/productos/{id}")
    public ProductoDto editarProducto(SesionActual s, @PathVariable Long id, @Valid @RequestBody ProductoPeticion p) {
        return catalogo.editarProducto(s, id, p);
    }

    @PostMapping("/centros")
    @ResponseStatus(HttpStatus.CREATED)
    public CentroDto crearCentro(SesionActual s, @Valid @RequestBody CentroPeticion p) {
        return catalogo.crearCentro(s, p);
    }

    @PutMapping("/centros/{id}")
    public CentroDto editarCentro(SesionActual s, @PathVariable Long id, @Valid @RequestBody CentroPeticion p) {
        return catalogo.editarCentro(s, id, p);
    }

    @PostMapping("/maquinas")
    @ResponseStatus(HttpStatus.CREATED)
    public MaquinaDto crearMaquina(SesionActual s, @Valid @RequestBody MaquinaPeticion p) {
        return catalogo.guardarMaquina(s, null, p);
    }

    @PutMapping("/maquinas/{id}")
    public MaquinaDto editarMaquina(SesionActual s, @PathVariable Long id, @Valid @RequestBody MaquinaPeticion p) {
        return catalogo.guardarMaquina(s, id, p);
    }

    /* ---- movimientos ---- */

    @GetMapping("/movimientos")
    public Pagina<MovimientoDto> listar(
            SesionActual s,
            @RequestParam(required = false) String buscar,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long areaId,
            @RequestParam(required = false) Long origenId,
            @RequestParam(required = false) Long destinoId,
            @RequestParam(required = false) String certificado,
            @RequestParam(required = false) String turno,
            @RequestParam(required = false) Long maquinaId,
            @RequestParam(required = false) Long produccionId,
            @RequestParam(required = false) Long familiaId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "false") boolean anulados,
            @RequestParam(required = false) String seccion,
            @RequestParam(defaultValue = "1") int pagina,
            @RequestParam(required = false) Integer porPagina) {
        s.exigir(Permiso.CONSULTAR);
        var f = new MovimientoConsulta.Filtro(buscar, tipo, productoId, areaId, origenId, destinoId, certificado, turno,
                maquinaId, produccionId, familiaId, desde, hasta, anulados, seccion);
        Integer tam = porPagina == null ? null : Math.clamp(porPagina, 1, MAX_POR_PAGINA);
        return consulta.buscar(f, Math.max(1, pagina), tam);
    }

    @PostMapping("/movimientos")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoDto registrar(SesionActual s, @Valid @RequestBody MovimientoPeticion p) {
        return movimientos.registrar(s, p);
    }

    @PutMapping("/movimientos/{id}")
    public MovimientoDto corregir(SesionActual s, @PathVariable Long id, @Valid @RequestBody MovimientoCorreccion c) {
        return movimientos.corregir(s, id, c);
    }

    @DeleteMapping("/movimientos/{id}")
    public ResponseEntity<Void> anular(SesionActual s, @PathVariable Long id, @RequestParam(required = false) String motivo) {
        movimientos.anular(s, id, motivo);
        return ResponseEntity.noContent().build();
    }

    /** Eliminar de verdad (como borrar la fila en el Excel). */
    @DeleteMapping("/movimientos/{id}/eliminar")
    public ResponseEntity<Void> eliminar(SesionActual s, @PathVariable Long id) {
        movimientos.eliminar(s, id);
        return ResponseEntity.noContent().build();
    }

    /* ---- certificados ---- */

    @GetMapping("/certificados")
    public Pagina<CertificadoDto> buscarCertificados(
            SesionActual s,
            @RequestParam(required = false) String buscar,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Long productoId,
            @RequestParam(required = false) Long areaId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "1") int pagina,
            @RequestParam(defaultValue = "50") int porPagina) {
        s.exigir(Permiso.CONSULTAR);
        return certificados.buscar(new CertificadoServicio.Filtro(buscar, estado, productoId, areaId, desde, hasta),
                Math.max(1, pagina), Math.clamp(porPagina, 1, MAX_POR_PAGINA));
    }

    @GetMapping("/certificados/{id}")
    public CertificadoDto certificado(SesionActual s, @PathVariable Long id) {
        s.exigir(Permiso.CONSULTAR);
        return certificados.detalle(id);
    }

    @GetMapping("/certificados/numero/{numero}")
    public CertificadoDto certificadoPorNumero(SesionActual s, @PathVariable String numero) {
        s.exigir(Permiso.CONSULTAR);
        return certificados.porNumero(numero);
    }

    @PostMapping("/certificados")
    @ResponseStatus(HttpStatus.CREATED)
    public CertificadoDto registrarCertificado(SesionActual s, @Valid @RequestBody CertificadoPeticion p) {
        return certificados.registrar(s, p);
    }

    @PutMapping("/certificados/{id}")
    public CertificadoDto corregirCertificado(SesionActual s, @PathVariable Long id, @Valid @RequestBody CertificadoCorreccion c) {
        return certificados.corregir(s, id, c);
    }

    @DeleteMapping("/certificados/{id}")
    public ResponseEntity<Void> anularCertificado(SesionActual s, @PathVariable Long id, @RequestParam(required = false) String motivo) {
        certificados.anular(s, id, motivo);
        return ResponseEntity.noContent().build();
    }
}
