package ni.com.incasa.pesaje.kardex;

import jakarta.validation.Valid;
import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoDto;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * POST /api/kardex/carga-excel[?primeras=5]  · carga lo registrado en «KARDEX Noviembre 3.xlsx»
 * POST /api/kardex/reiniciar {confirmacion:"BORRAR"} · empezar de cero (administrador)
 * POST /api/kardex/movimientos/fila[?probar=true] · captura como en el Excel
 */
@RestController
@RequestMapping("/api/kardex")
public class CargaExcelController {

    private final CargaExcelServicio servicio;
    private final ReinicioServicio reinicio;
    private final FilaKardexServicio filas;

    public CargaExcelController(CargaExcelServicio servicio, ReinicioServicio reinicio, FilaKardexServicio filas) {
        this.servicio = servicio;
        this.reinicio = reinicio;
        this.filas = filas;
    }

    @PostMapping("/carga-excel")
    public CargaExcelServicio.Resultado cargar(SesionActual s, @RequestParam(required = false) Integer primeras) {
        return primeras == null ? servicio.cargar(s) : servicio.cargarPrimeras(s, primeras);
    }

    @PostMapping("/reiniciar")
    public ReinicioServicio.Resultado reiniciar(SesionActual s, @RequestBody Map<String, String> cuerpo) {
        return reinicio.reiniciar(s, cuerpo == null ? null : cuerpo.get("confirmacion"));
    }

    @PostMapping("/movimientos/fila")
    public Object fila(SesionActual s, @RequestParam(defaultValue = "false") boolean probar,
                       @Valid @RequestBody FilaKardexServicio.Fila f) {
        return probar ? filas.probar(s, f) : filas.guardar(s, f);
    }
}
