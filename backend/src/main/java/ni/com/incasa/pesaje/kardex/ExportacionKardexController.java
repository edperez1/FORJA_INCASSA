package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * GET /api/kardex/exportar?desde=&hasta= · CSV con el formato exacto de la
 * hoja «Movimientos» del KARDEX (semana, mes, año o cualquier rango).
 */
@RestController
@RequestMapping("/api/kardex")
public class ExportacionKardexController {

    /** Tope de seguridad: un archivo de más de 3 años no se genera de un golpe. */
    private static final long MAX_DIAS = 3 * 366;

    private final MovimientoRepositorio movimientos;

    public ExportacionKardexController(MovimientoRepositorio movimientos) { this.movimientos = movimientos; }

    @GetMapping("/exportar")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportar(SesionActual s,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        s.exigir(Permiso.CONSULTAR);
        if (hasta.isBefore(desde)) throw ApiExcepcion.validacion("hasta", "La fecha final es anterior a la inicial");
        if (ChronoUnit.DAYS.between(desde, hasta) > MAX_DIAS) throw ApiExcepcion.validacion("hasta", "El periodo máximo es de 3 años");

        List<ExportadorKardex.Linea> lineas = movimientos.paraExportar(desde, hasta).stream().map(m -> {
            Area o = m.getOrigen(), d = m.getDestino();
            var p = m.getProducto();
            return new ExportadorKardex.Linea(p.getIdKardex(), p.getCodigoContable(), p.getNombre(), p.getNumeroKardex(),
                    p.getFamilia() == null ? null : p.getFamilia().getCodigoContable(),
                    m.getTipo(), m.getFecha(),
                    o == null ? null : o.getAbreviatura(), o == null ? null : o.getCodigoContable(),
                    d == null ? null : d.getAbreviatura(), d == null ? null : d.getCodigoContable(),
                    m.getMaquina() == null ? null : m.getMaquina().getCodigo(), m.getTurno(), m.getPesoKg(),
                    m.getCertificado() == null ? null : m.getCertificado().getNumero());
        }).toList();

        byte[] csv = ExportadorKardex.csv(lineas).getBytes(StandardCharsets.UTF_8);
        String nombre = "KARDEX_Movimientos_" + desde + "_a_" + hasta + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .header("X-Movimientos", String.valueOf(lineas.size()))
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv);
    }
}
