package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.EntityManager;
import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * «Empezar de cero»: borra los datos de operación (KARDEX, pesajes y
 * producciones) para quitar las pruebas. Conserva usuarios, permisos,
 * productos, centros, máquinas, unidades, báscula y la auditoría.
 * Sólo el administrador, escribiendo BORRAR.
 */
@Service
public class ReinicioServicio {

    /** En orden: primero lo que apunta a otras tablas. */
    private static final String[] TABLAS = {
            "conteo_fisico_detalle", "conteo_fisico", "consumo_contable", "saldo_periodo", "periodo",
            "movimiento", "certificado", "importacion", "pesaje", "produccion"
    };

    private final EntityManager em;
    private final Auditor auditor;
    private final PeriodoServicio periodos;
    public ReinicioServicio(EntityManager em, Auditor auditor, PeriodoServicio periodos) {
        this.em = em;
        this.auditor = auditor;
        this.periodos = periodos;
    }

    public record Resultado(Map<String, Integer> borrados) { }

    @Transactional
    public Resultado reiniciar(SesionActual s, String confirmacion) {
        s.exigir(Permiso.GESTIONAR_USUARIOS);
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        if (!"BORRAR".equals(confirmacion == null ? null : confirmacion.trim())) {
            throw ApiExcepcion.validacion("confirmacion", "Escribe BORRAR en mayúsculas para confirmar");
        }
        Map<String, Integer> n = new LinkedHashMap<>();
        for (String t : TABLAS) n.put(t, em.createNativeQuery("DELETE FROM " + t).executeUpdate());
        em.flush();
        em.clear();
        // Se borraron los periodos: sin esto, los meses que estaban cerrados
        // seguirían rechazando movimientos hasta reiniciar el programa.
        periodos.olvidar();
        auditor.anotar(s.usuario(), "EMPEZAR_DE_CERO", "sistema", null, n.toString());
        return new Resultado(n);
    }
}
