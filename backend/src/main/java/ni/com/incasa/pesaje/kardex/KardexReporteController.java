package ni.com.incasa.pesaje.kardex;

import jakarta.validation.Valid;
import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.kardex.KardexDtos.Balance;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConsumoContablePeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.Consumos;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConteoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConteoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.ControlCertificados;
import ni.com.incasa.pesaje.kardex.KardexDtos.Diferencias;
import ni.com.incasa.pesaje.kardex.KardexDtos.Existencias;
import ni.com.incasa.pesaje.kardex.KardexDtos.ImportacionDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ImportacionPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.KardexBodega;
import ni.com.incasa.pesaje.kardex.KardexDtos.KardexProducto;
import ni.com.incasa.pesaje.kardex.KardexDtos.LineaConteoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.PeriodoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.PeriodoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.ProduccionMes;
import ni.com.incasa.pesaje.kardex.KardexDtos.ResumenImportacion;
import ni.com.incasa.pesaje.kardex.KardexDtos.Zinc;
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
import java.util.List;
import java.util.Map;

/**
 * KARDEX · reportes y control de inventario.
 *
 *   GET  /api/kardex/existencias               ?fecha&bodegaId&familiaId&tipoProducto
 *   GET  /api/kardex/kardex                    ?bodegaId&desde&hasta&familiaId&todos   (hojas TRE, GAL, ALA…)
 *   GET  /api/kardex/kardex/producto/{id}      ?bodegaId&desde&hasta
 *   GET  /api/kardex/diferencias               ?desde&hasta                             (DIF SEM, DIF PT)
 *   GET  /api/kardex/consumos                  ?anio&mes&plantaId                       (CONS)
 *   POST /api/kardex/consumos/aplicado         consumo aplicado en contabilidad
 *   GET  /api/kardex/produccion                ?desde&hasta                             (Prod. Mes)
 *   GET  /api/kardex/zinc                      ?desde&hasta&plantaId                    (CP ZN)
 *   GET  /api/kardex/balance                   ?desde&hasta                             (Bal. Mat.)
 *   GET  /api/kardex/control-certificados      ?desde&hasta                             (Repite, Dif., Num)
 *   GET  /api/kardex/periodos · POST /periodos/cerrar · POST /periodos/reabrir
 *   GET  /api/kardex/conteos · GET /{id} · POST · PUT /{id}/lineas · DELETE /{id}/lineas/{lineaId}
 *        POST /{id}/cerrar · POST /{id}/ajustar · POST /{id}/anular                    (N Lev Fis)
 *   GET  /api/kardex/importaciones · POST /importaciones/previsualizar · POST /importaciones
 */
@RestController
@RequestMapping("/api/kardex")
public class KardexReporteController {

    private final ReporteKardexServicio reportes;
    private final PeriodoServicio periodos;
    private final InventarioFisicoServicio inventario;
    private final ImportacionServicio importacion;

    public KardexReporteController(ReporteKardexServicio reportes, PeriodoServicio periodos,
                                   InventarioFisicoServicio inventario, ImportacionServicio importacion) {
        this.reportes = reportes;
        this.periodos = periodos;
        this.inventario = inventario;
        this.importacion = importacion;
    }

    @GetMapping("/existencias")
    public Existencias existencias(SesionActual s,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                                   @RequestParam(required = false) Long bodegaId,
                                   @RequestParam(required = false) Long familiaId,
                                   @RequestParam(required = false) String tipoProducto) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.existencias(fecha, bodegaId, familiaId, tipoProducto);
    }

    @GetMapping("/kardex")
    public KardexBodega kardex(SesionActual s,
                               @RequestParam(required = false) Long bodegaId,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                               @RequestParam(required = false) Long familiaId,
                               @RequestParam(defaultValue = "false") boolean todos,
                               @RequestParam(required = false) String seccion) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.kardexBodega(bodegaId, desde, hasta, familiaId, todos, seccion);
    }

    /** Hoja DES: desperdicio por producto y planta de origen. */
    @GetMapping("/desperdicio")
    public ReporteKardexServicio.Desperdicio desperdicio(SesionActual s,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.desperdicio(desde, hasta);
    }

    @GetMapping("/kardex/producto/{id}")
    public KardexProducto kardexProducto(SesionActual s, @PathVariable Long id,
                                         @RequestParam(required = false) Long bodegaId,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.kardexProducto(id, bodegaId, desde, hasta);
    }

    @GetMapping("/diferencias")
    public Diferencias diferencias(SesionActual s,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.diferencias(desde, hasta);
    }

    @GetMapping("/consumos")
    public Consumos consumos(SesionActual s, @RequestParam int anio, @RequestParam int mes,
                             @RequestParam(required = false) Long plantaId) {
        s.exigir(Permiso.CONSULTAR);
        if (mes < 1 || mes > 12) throw ApiExcepcion.validacion("mes", "Mes inválido");
        return reportes.consumos(anio, mes, plantaId);
    }

    @PostMapping("/consumos/aplicado")
    public Consumos fijarAplicado(SesionActual s, @Valid @RequestBody ConsumoContablePeticion p) {
        inventario.fijarConsumo(s, p);
        return reportes.consumos(p.anio(), p.mes(), null);
    }

    @GetMapping("/produccion")
    public ProduccionMes produccion(SesionActual s,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.produccion(desde, hasta);
    }

    @GetMapping("/zinc")
    public Zinc zinc(SesionActual s,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                     @RequestParam(required = false) Long plantaId) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.zinc(desde, hasta, plantaId);
    }

    @GetMapping("/balance")
    public Balance balance(SesionActual s,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.balance(desde, hasta);
    }

    @GetMapping("/control-certificados")
    public ControlCertificados controlCertificados(SesionActual s,
                                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        s.exigir(Permiso.CONSULTAR);
        return reportes.controlCertificados(desde, hasta);
    }

    /* ---- periodos ---- */

    @GetMapping("/periodos")
    public List<PeriodoDto> periodos(SesionActual s) {
        s.exigir(Permiso.CONSULTAR);
        return periodos.listar();
    }

    @PostMapping("/periodos/cerrar")
    public PeriodoDto cerrar(SesionActual s, @Valid @RequestBody PeriodoPeticion p) {
        return periodos.cerrar(s, p.anio(), p.mes(), p.observaciones());
    }

    @PostMapping("/periodos/reabrir")
    public PeriodoDto reabrir(SesionActual s, @Valid @RequestBody PeriodoPeticion p) {
        return periodos.reabrir(s, p.anio(), p.mes(), p.observaciones());
    }

    /* ---- inventario físico ---- */

    @GetMapping("/conteos")
    public List<ConteoDto> conteos(SesionActual s) {
        s.exigir(Permiso.CONSULTAR);
        return inventario.listar();
    }

    @GetMapping("/conteos/{id}")
    public ConteoDto conteo(SesionActual s, @PathVariable Long id) {
        s.exigir(Permiso.CONSULTAR);
        return inventario.detalle(id);
    }

    @PostMapping("/conteos")
    @ResponseStatus(HttpStatus.CREATED)
    public ConteoDto crearConteo(SesionActual s, @Valid @RequestBody ConteoPeticion p) {
        return inventario.crear(s, p);
    }

    @PutMapping("/conteos/{id}/lineas")
    public ConteoDto capturar(SesionActual s, @PathVariable Long id, @Valid @RequestBody List<@Valid LineaConteoPeticion> lineas) {
        return inventario.capturar(s, id, lineas);
    }

    @DeleteMapping("/conteos/{id}/lineas/{lineaId}")
    public ConteoDto quitarLinea(SesionActual s, @PathVariable Long id, @PathVariable Long lineaId) {
        return inventario.quitarLinea(s, id, lineaId);
    }

    @PostMapping("/conteos/{id}/cerrar")
    public ConteoDto cerrarConteo(SesionActual s, @PathVariable Long id) {
        return inventario.cerrar(s, id);
    }

    @PostMapping("/conteos/{id}/ajustar")
    public ConteoDto ajustar(SesionActual s, @PathVariable Long id, @RequestBody Map<String, String> cuerpo) {
        return inventario.ajustar(s, id, cuerpo == null ? null : cuerpo.get("motivo"));
    }

    @PostMapping("/conteos/{id}/anular")
    public ResponseEntity<Void> anularConteo(SesionActual s, @PathVariable Long id) {
        inventario.anular(s, id);
        return ResponseEntity.noContent().build();
    }

    /* ---- importación ---- */

    @GetMapping("/importaciones")
    public List<ImportacionDto> importaciones(SesionActual s) {
        s.exigir(Permiso.CONSULTAR);
        return importacion.listar();
    }

    @PostMapping("/importaciones/previsualizar")
    public ResumenImportacion previsualizar(SesionActual s, @Valid @RequestBody ImportacionPeticion p) {
        return importacion.previsualizar(s, p.archivo(), p.contenido());
    }

    @PostMapping("/importaciones")
    public ResumenImportacion importar(SesionActual s, @Valid @RequestBody ImportacionPeticion p,
                                       @RequestParam(defaultValue = "false") boolean omitirErrores) {
        return importacion.importar(s, p.archivo(), p.contenido(), omitirErrores);
    }
}
