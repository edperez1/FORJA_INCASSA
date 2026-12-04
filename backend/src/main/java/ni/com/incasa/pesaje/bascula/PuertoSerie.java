package ni.com.incasa.pesaje.bascula;

import com.fazecast.jSerialComm.SerialPort;
import org.springframework.stereotype.Component;
import java.util.Arrays;
import java.util.List;

/** Adaptador reemplazable en pruebas: ningún comando se transmite al indicador. */
public interface PuertoSerie {
    record Dispositivo(String nombre, String descripcion, boolean usb, String identificador) {
        public Dispositivo(String nombre, String descripcion, boolean usb) { this(nombre, descripcion, usb, null); }
    }
    List<String> puertos();
    default List<Dispositivo> dispositivos() {
        return puertos().stream().map(n -> new Dispositivo(n, n, false)).toList();
    }
    void abrir(ConfiguracionSerie c);
    byte[] leer();
    void cerrar();

    class Fallo extends RuntimeException {
        final String estado;
        Fallo(String estado, String detalle) { super(detalle); this.estado = estado; }
    }

    @Component
    class Real implements PuertoSerie {
        private SerialPort puerto;
        public List<String> puertos() {
            return dispositivos().stream().map(Dispositivo::nombre).toList();
        }
        public List<Dispositivo> dispositivos() {
            return Arrays.stream(SerialPort.getCommPorts()).map(p -> {
                String descripcion = p.getDescriptivePortName();
                if (descripcion == null || descripcion.isBlank()) descripcion = p.getSystemPortName();
                String texto = descripcion.toUpperCase(java.util.Locale.ROOT);
                boolean usb = p.getVendorID() > 0 || texto.contains("USB") || texto.contains("FTDI")
                        || texto.contains("CH340") || texto.contains("CP210") || texto.contains("PL2303");
                String serie = p.getSerialNumber();
                String ubicacion = p.getPortLocation();
                String identificador = null;
                if (usb && p.getVendorID() > 0 && p.getProductID() >= 0) {
                    String prefijo = String.format("USB:%04X:%04X:", p.getVendorID(), p.getProductID());
                    if (serie != null && !serie.isBlank() && !serie.equalsIgnoreCase("Unknown") && !serie.equals("0"))
                        identificador = prefijo + "SN:" + serie;
                    else if (ubicacion != null && !ubicacion.isBlank()) identificador = prefijo + "LOC:" + ubicacion;
                }
                if (identificador != null && identificador.length() > 250) identificador = null;
                return new Dispositivo(p.getSystemPortName(), descripcion, usb, identificador);
            }).toList();
        }
        public void abrir(ConfiguracionSerie c) {
            if (!puertos().contains(c.puerto())) throw new Fallo("PUERTO_INEXISTENTE", c.puerto());
            puerto = SerialPort.getCommPort(c.puerto());
            if (!puerto.setComPortParameters(c.baudios(), c.bits(), c.parada(), c.paridad())
                    || !puerto.setFlowControl(c.flujo())
                    || !puerto.setComPortTimeouts(SerialPort.TIMEOUT_NONBLOCKING, 0, 0))
                throw new Fallo("ERROR", "No se pudieron aplicar los parámetros seriales");
            if (!puerto.openPort()) {
                int codigo = puerto.getLastErrorCode();
                // ERROR_ACCESS_DENIED también puede significar puerto ocupado en Windows.
                throw new Fallo(codigo == 32 ? "PUERTO_OCUPADO" : codigo == 5 ? "ACCESO_DENEGADO" : "ERROR",
                        "Apertura " + c.puerto() + ": código nativo " + codigo);
            }
        }
        public byte[] leer() {
            if (puerto == null || !puerto.isOpen()) throw new Fallo("INTERRUMPIDA", "Puerto cerrado");
            int n = puerto.bytesAvailable();
            if (n < 0) throw new Fallo("INTERRUMPIDA", "Dispositivo desconectado");
            byte[] datos = new byte[Math.min(n, 2048)];
            int leidos = puerto.readBytes(datos, datos.length);
            if (leidos < 0) throw new Fallo("INTERRUMPIDA", "Error de lectura");
            return Arrays.copyOf(datos, leidos);
        }
        public void cerrar() {
            if (puerto != null) { puerto.closePort(); puerto = null; }
        }
    }
}
