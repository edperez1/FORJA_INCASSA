package ni.com.incasa.pesaje;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import javax.imageio.ImageIO;
import java.awt.*;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;

/**
 * Modo escritorio del instalador de demostración.
 *
 * Se activa con -Dincasa.escritorio=true (lo pone el lanzador INCASA.exe) y
 * resuelve lo que una persona sin conocimientos técnicos necesita:
 *   · un icono junto al reloj de Windows con «Abrir» y «Cerrar INCASA»;
 *   · el navegador se abre solo cuando el sistema está listo;
 *   · si ya estaba abierto, un segundo doble clic sólo abre el navegador.
 */
final class Escritorio {

    // Puerto propio (8765), distinto del servidor de planta (8080): así la demo
    // nunca choca con un INCASA real abierto en la misma computadora.
    static final int PUERTO_ESCRITORIO = 8765;
    private static final int PUERTO = Integer.getInteger("server.port", puertoDeEntorno());

    private static int puertoDeEntorno() {
        try {
            String v = System.getenv("INCASA_PUERTO");
            return v == null || v.isBlank() ? PUERTO_ESCRITORIO : Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return PUERTO_ESCRITORIO;
        }
    }
    private static final String URL = "http://localhost:" + PUERTO;
    private static TrayIcon icono;

    private Escritorio() {}

    static boolean activo() {
        return Boolean.getBoolean("incasa.escritorio");
    }

    /** true si el puerto ya responde: otra instancia está corriendo. */
    static boolean yaEstaAbierto() {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("localhost", PUERTO), 500);
        } catch (Exception e) {
            return false;
        }
        abrirNavegador();
        return true;
    }

    static void mostrarIcono() {
        try {
            if (!SystemTray.isSupported()) return;
            Image imagen;
            try (InputStream in = Escritorio.class.getResourceAsStream("/static/icono-forja-256.png")) {
                imagen = in != null ? ImageIO.read(in)
                                    : Toolkit.getDefaultToolkit().createImage(new byte[0]);
            }
            PopupMenu menu = new PopupMenu();
            MenuItem abrir = new MenuItem("Abrir INCASA");
            abrir.addActionListener(e -> abrirNavegador());
            MenuItem cerrar = new MenuItem("Cerrar INCASA");
            cerrar.addActionListener(e -> cerrar());
            menu.add(abrir);
            menu.addSeparator();
            menu.add(cerrar);

            icono = new TrayIcon(imagen, "INCASA · Iniciando…", menu);
            icono.setImageAutoSize(true);
            icono.addActionListener(e -> abrirNavegador());   // doble clic en el icono
            SystemTray.getSystemTray().add(icono);
            icono.displayMessage("INCASA · Sistema de Pesaje",
                    "Iniciando… el navegador se abrirá en unos segundos.", TrayIcon.MessageType.INFO);
        } catch (Exception e) {
            icono = null;   // sin bandeja el sistema funciona igual
        }
    }

    static void listo(ConfigurableApplicationContext ctx) {
        contexto = ctx;
        if (icono != null) {
            icono.setToolTip("INCASA · Sistema de Pesaje (abierto)");
            icono.displayMessage("INCASA está listo",
                    "Para cerrarlo: clic derecho en este icono → Cerrar INCASA.", TrayIcon.MessageType.INFO);
        }
        abrirNavegador();
    }

    private static ConfigurableApplicationContext contexto;

    private static void cerrar() {
        if (icono != null) SystemTray.getSystemTray().remove(icono);
        int codigo = contexto != null ? SpringApplication.exit(contexto) : 0;
        System.exit(codigo);
    }

    static void abrirNavegador() {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(URL));
            } else {
                new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", URL).start();
            }
        } catch (Exception ignorado) {
            // sin navegador no hay nada más que hacer; el icono sigue ofreciendo «Abrir»
        }
    }
}
