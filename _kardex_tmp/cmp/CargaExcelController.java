package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.auth.SesionActual;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** POST /api/kardex/carga-excel · carga lo registrado en «KARDEX Noviembre 3.xlsx». */
@RestController
@RequestMapping("/api/kardex")
public class CargaExcelController {

    private final CargaExcelServicio servicio;

    public CargaExcelController(CargaExcelServicio servicio) { this.servicio = servicio; }

    @PostMapping("/carga-excel")
    public CargaExcelServicio.Resultado cargar(SesionActual s) {
        return servicio.cargar(s);
    }
}
