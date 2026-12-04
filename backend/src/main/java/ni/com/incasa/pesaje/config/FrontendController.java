package ni.com.incasa.pesaje.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** El HTML elige los bundles con hash. No reutilizar un manifiesto de otra compilación.
 * Los JAR reproducibles pueden conservar la misma fecha interna entre versiones.
 */
@RestController
public class FrontendController {
    @GetMapping(value = {"/", "/index.html", "/app.html"}, produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> pagina(HttpServletRequest peticion) {
        String archivo = peticion.getRequestURI().endsWith("/app.html") ? "app.html" : "index.html";
        Resource recurso = new ClassPathResource("static/" + archivo);
        if (!recurso.exists()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-INCASA-UI", "bascula-x10-usb-v3")
                .contentType(MediaType.parseMediaType("text/html;charset=UTF-8")).body(recurso);
    }
}
