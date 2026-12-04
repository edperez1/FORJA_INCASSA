package ni.com.incasa.pesaje.bascula;

import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@org.springframework.transaction.annotation.Transactional
@RequestMapping("/api/bascula/serie")
public class SerieController {
    private final ServicioSerie serie;
    private final Auditor auditor;
    public SerieController(ServicioSerie serie, Auditor auditor) { this.serie = serie; this.auditor = auditor; }
    @GetMapping("/estado") public ServicioSerie.Estado estado(SesionActual s) {
        s.exigir(Permiso.PESAR);
        return serie.estado().publico();
    }
    @GetMapping public Map<String, Object> diagnostico(SesionActual s) {
        s.exigir(Permiso.GESTIONAR_CATALOGOS);
        return Map.of("configuracion", serie.configuracion(), "estado", serie.estado(), "puertos", serie.puertos(), "dispositivos", serie.dispositivos());
    }
    public record PeticionCaptura(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 36) String lecturaId) { }
    @PostMapping("/capturar") public ServicioSerie.Captura capturar(SesionActual s,
            @jakarta.validation.Valid @RequestBody PeticionCaptura p) {
        s.exigir(Permiso.PESAR);
        return serie.reservar(p.lecturaId(), s.usuario().getId());
    }
    @PutMapping public Map<String, Object> configurar(SesionActual s, @RequestBody ConfiguracionSerie c) {
        s.exigir(Permiso.GESTIONAR_CATALOGOS); serie.configurar(c);
        auditor.anotar(s.usuario(), "CONFIGURAR_SERIE", "bascula", null, "Puerto " + c.puerto());
        return diagnostico(s);
    }
    @PostMapping("/{accion}") public ServicioSerie.Estado accion(SesionActual s, @PathVariable String accion) {
        s.exigir(Permiso.GESTIONAR_CATALOGOS);
        switch (accion) {
            case "reconectar" -> serie.reconectar();
            case "desconectar" -> serie.desconectar();
            default -> throw ni.com.incasa.pesaje.comun.ApiExcepcion.validacion("accion", "Acción desconocida");
        }
        auditor.anotar(s.usuario(), "CONEXION_SERIE", "bascula", null, accion);
        return serie.estado();
    }
}
