package ni.com.incasa.pesaje.bascula;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.net.URI;
import java.net.http.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:arranque;MODE=MSSQLServer;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
class ArranqueSinBasculaTest {
    @LocalServerPort int puertoHttp;
    @MockitoBean PuertoSerie puerto;
    @Autowired ServicioSerie serie;
    @Test void htmlDelPanelNoSeReutilizaPorFechaDeUnJarAnterior() throws Exception {
        try (var cliente = HttpClient.newHttpClient()) {
            var respuesta = cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + puertoHttp + "/app.html"))
                    .header("If-Modified-Since", "Tue, 01 Jan 2030 00:00:00 GMT").GET().build(), HttpResponse.BodyHandlers.ofString());
            assertThat(respuesta.statusCode()).isEqualTo(200);
            assertThat(respuesta.headers().firstValue("Cache-Control")).contains("no-store");
            assertThat(respuesta.headers().firstValue("X-INCASA-UI")).contains("bascula-x10-usb-v3");
            assertThat(respuesta.body()).contains("id=\"estado-bascula\"", "Desconectada");
        }
    }
    @Test void httpFuncionaSinEquipoConPuertoOcupadoYConAccesoDenegado() throws Exception {
        serie.configurar(ConfiguracionSerie.inicial("COM3"));
        var cliente = HttpClient.newHttpClient();
        for (String estado : new String[]{"PUERTO_INEXISTENTE", "PUERTO_OCUPADO", "ACCESO_DENEGADO"}) {
            doThrow(new PuertoSerie.Fallo(estado, "Fallo de prueba controlado")).when(puerto).abrir(any());
            serie.reconectar(); serie.paso();
            assertThat(serie.estado().estado()).isEqualTo(estado);
            var respuesta = cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + puertoHttp + "/api/auth/estado")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(respuesta.statusCode()).isEqualTo(200);
            assertThat(respuesta.body()).contains("requiereConfiguracion");
            var pagina = cliente.send(HttpRequest.newBuilder(URI.create("http://localhost:" + puertoHttp + "/")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(pagina.statusCode()).isEqualTo(200);
            assertThat(pagina.body()).contains("INCASA");
        }
        serie.desconectar();
    }
}
