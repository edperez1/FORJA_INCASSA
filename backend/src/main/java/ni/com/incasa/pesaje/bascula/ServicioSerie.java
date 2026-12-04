package ni.com.incasa.pesaje.bascula;

import jakarta.annotation.PreDestroy;
import ni.com.incasa.pesaje.catalogo.CatalogoServicio;
import ni.com.incasa.pesaje.catalogo.Bascula;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Un único hilo de dispositivo. Arranque HTTP independiente de la conexión COM. */
@Service
public class ServicioSerie {
    public record Estado(String tipo, String estado, String puerto, Instant ultimaTrama,
                         Instant ultimaValida, List<String> tramas, String error, List<String> errores,
                         String estadoFisico, boolean capturaFisicaHabilitada,
                         LecturaBascula lecturaFisica, long vigenciaMs, String puertoConfigurado,
                         List<PuertoSerie.Dispositivo> dispositivos, String parserIdentificado) {
        public Estado publico() {
            return new Estado(tipo, estado, puerto, ultimaTrama, ultimaValida, List.of(), null, List.of(),
                    estadoFisico, capturaFisicaHabilitada, lecturaFisica, vigenciaMs, puertoConfigurado, List.of(), null);
        }
    }
    private final PuertoSerie puerto;
    private final CatalogoServicio catalogos;
    private final BasculaWebSocketHandler socket;
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private ConfiguracionSerie configuracion;
    private ParserSerie parser;
    private final ScheduledExecutorService hilo = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "incasa-serie"); t.setDaemon(true); return t;
    });
    private boolean habilitado = true, abierto;
    private String estado = "DESCONECTADA", error;
    private Instant ultimaTrama, ultimaValida, apertura;
    private long proximoIntento;
    private final StringBuilder parcial = new StringBuilder();
    private final Deque<String> tramas = new ArrayDeque<>();
    private final Deque<String> errores = new ArrayDeque<>();
    private final LinkedHashMap<String, LecturaBascula> lecturas = new LinkedHashMap<>();
    private record Reserva(LecturaBascula lectura, Long usuario, Instant venceEn) { }
    public record Captura(LecturaBascula lectura, Instant venceEn) { }
    private final LinkedHashMap<String, Reserva> reservas = new LinkedHashMap<>();
    private LecturaBascula actual;
    java.time.Clock reloj = java.time.Clock.systemUTC();
    private final boolean simulacion;
    private boolean descartarTrama;
    private List<PuertoSerie.Dispositivo> detectados = List.of();
    private long proximaEnumeracion;
    private String puertoElegido, puertoAnunciado, parserIdentificado;

    public ServicioSerie(PuertoSerie puerto, CatalogoServicio catalogos, BasculaWebSocketHandler socket,
                         JdbcTemplate db, ObjectMapper json,
                         @Value("${incasa.bascula.puerto-serie:AUTO}") String nombre,
                         @Value("${incasa.bascula.simular:false}") boolean simulacion) {
        this.puerto = puerto; this.catalogos = catalogos; this.socket = socket; this.db = db; this.json = json;
        configuracion = ConfiguracionSerie.inicial(nombre);
        parser = ParserSerie.seleccionado(configuracion);
        this.simulacion = simulacion;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        // Los errores SQL siguen siendo errores del sistema, fuera del aislamiento serial.
        var guardada = db.queryForList("SELECT configuracion FROM bascula_conexion WHERE id = 1", String.class);
        try {
            configurarInterno((guardada.isEmpty() ? configuracion
                    : json.readValue(guardada.getFirst(), ConfiguracionSerie.class)).validar());
        } catch (RuntimeException ex) {
            habilitado = false;
            registrar(ex);
            cambiar("ERROR", "Configuración serial inválida. Corríjala en Administración → Báscula.");
        }
        hilo.scheduleWithFixedDelay(this::paso, 0, 100, TimeUnit.MILLISECONDS);
    }

    public synchronized ConfiguracionSerie configuracion() { return configuracion; }
    public synchronized Estado estado() {
        boolean reciente = actual != null && reloj.millis() - actual.ts().toEpochMilli() <= configuracion.esperaMs();
        boolean comunicando = reciente && ("CONECTADA".equals(estado) || "INESTABLE".equals(estado));
        String fisico = comunicando ? "CONECTADA" : switch (estado) {
            case "CONECTANDO", "RECONECTANDO" -> estado;
            case "PROTOCOLO", "ERROR", "ACCESO_DENEGADO", "PUERTO_OCUPADO" -> "ERROR";
            default -> "DESCONECTADA";
        };
        // El estado público es conservador aun antes del siguiente ciclo de detección de silencio.
        String diagnostico = !reciente && ("CONECTADA".equals(estado) || "INESTABLE".equals(estado))
                ? "INTERRUMPIDA" : estado;
        return new Estado("estado", diagnostico, puertoElegido == null ? configuracion.puerto() : puertoElegido, ultimaTrama, ultimaValida,
                List.copyOf(tramas), error, List.copyOf(errores), fisico,
                comunicando && actual.estable() && actual.bruto() > 0 && actual.tara() < actual.bruto(),
                comunicando ? actual : null, configuracion.esperaMs(), configuracion.puerto(), detectados, parserIdentificado);
    }
    public synchronized List<String> puertos() { return detectados.stream().map(PuertoSerie.Dispositivo::nombre).toList(); }
    public synchronized List<PuertoSerie.Dispositivo> dispositivos() { return List.copyOf(detectados); }
    public synchronized void configurar(ConfiguracionSerie c) {
        c.validar();
        for (var d : detectados) if (d.nombre().equals(c.puerto()) && d.identificador() != null) c = c.conAdaptador(d.identificador());
        guardarConfiguracion(c);
        configurarInterno(c);
    }
    private void guardarConfiguracion(ConfiguracionSerie c) {
        String texto = json.writeValueAsString(c);
        if (db.update("UPDATE bascula_conexion SET configuracion = ? WHERE id = 1", texto) == 0)
            db.update("INSERT INTO bascula_conexion(id, configuracion) VALUES (1, ?)", texto);
    }
    private void configurarInterno(ConfiguracionSerie c) {
        cerrarPuerto(); configuracion = c; parser = ParserSerie.seleccionado(c); habilitado = true;
        puertoElegido = null; puertoAnunciado = null; parserIdentificado = null; proximaEnumeracion = 0;
        tramas.clear(); ultimaTrama = null; ultimaValida = null; proximoIntento = 0;
        cambiar("CONECTANDO", null);
    }
    public synchronized void reconectar() {
        cerrarPuerto(); habilitado = true; proximoIntento = 0; proximaEnumeracion = 0; puertoAnunciado = null; cambiar("RECONECTANDO", null);
    }
    public synchronized void desconectar() {
        habilitado = false; cerrarPuerto(); cambiar("DESCONECTADA", null);
    }
    private void cerrarPuerto() {
        try { puerto.cerrar(); } catch (RuntimeException ex) { registrar(ex); }
        abierto = false; parcial.setLength(0); descartarTrama = false; lecturas.clear(); reservas.clear(); actual = null;
    }

    synchronized void paso() {
        try {
            Instant ahora = reloj.instant();
            if (reloj.millis() >= proximaEnumeracion) {
                detectados = List.copyOf(puerto.dispositivos());
                proximaEnumeracion = reloj.millis() + 2000;
                if (abierto && detectados.stream().noneMatch(d -> d.nombre().equals(puertoElegido)))
                    throw new PuertoSerie.Fallo("INTERRUMPIDA", "El adaptador dejó de estar disponible");
            }
            if (!habilitado) { socket.difundirEstado(estado()); return; }
            if (simulacion) { cambiar("SIMULACION", null); return; }
            if (!abierto) {
                if (reloj.millis() < proximoIntento) return;
                puertoElegido = elegirPuerto(configuracion, detectados);
                boolean usb = detectados.stream().anyMatch(d -> d.nombre().equals(puertoElegido) && d.usb());
                if (usb && !puertoElegido.equals(puertoAnunciado)) {
                    puertoAnunciado = puertoElegido; cambiar("ADAPTADOR_DETECTADO", null);
                    proximoIntento = reloj.millis() + 100; return;
                }
                cambiar(ultimaValida == null ? "CONECTANDO" : "RECONECTANDO", null);
                puerto.abrir(configuracion.conPuerto(puertoElegido)); abierto = true; apertura = ahora;
                ultimaTrama = null; cambiar("SIN_RESPUESTA", null);
            }
            byte[] bytes = puerto.leer();
            if (bytes.length > 0) recibir(bytes);
            boolean sinLecturaEnConexion = ultimaValida == null || ultimaValida.isBefore(apertura);
            Instant referencia = sinLecturaEnConexion ? apertura : ultimaValida;
            if (reloj.millis() - referencia.toEpochMilli() > configuracion.esperaMs()) {
                if (parcial.length() > 0) guardarTrama("PARCIAL: " + parcial);
                if (!"PROTOCOLO".equals(estado)) cambiar(sinLecturaEnConexion
                        ? (ultimaTrama == null ? "SIN_RESPUESTA" : "PROTOCOLO") : "INTERRUMPIDA", null);
                cerrarPuerto(); proximoIntento = reloj.millis() + configuracion.reconexionMs();
            }
            socket.difundirEstado(estado());
        } catch (PuertoSerie.Fallo ex) {
            registrar(ex); cerrarPuerto(); cambiar(ex.estado, ex.getMessage());
            proximoIntento = reloj.millis() + configuracion.reconexionMs();
        } catch (RuntimeException | LinkageError ex) {
            registrar(ex); cerrarPuerto(); cambiar("ERROR", "Error de comunicación; consulte el registro del servidor");
            proximoIntento = reloj.millis() + configuracion.reconexionMs();
        }
    }

    synchronized void recibir(byte[] bytes) {
        ultimaTrama = reloj.instant();
        for (byte valor : bytes) {
            if ((valor & 255) > 127 || (valor < 32 && valor != 13 && valor != 10)) {
                guardarTrama("HEX: " + HexFormat.of().formatHex(Arrays.copyOf(bytes, Math.min(64, bytes.length))));
                break;
            }
        }
        for (byte b : bytes) {
            if ((b & 255) > 127 || (b < 32 && b != 13 && b != 10)) {
                descartarTrama = true; invalidar();
            }
            parcial.append(new String(new byte[]{b}, StandardCharsets.US_ASCII));
            if (parcial.length() > 512) { parcial.delete(0, parcial.length() - 2); descartarTrama = true; invalidar(); }
            String sep = configuracion.separador();
            if ("AUTO".equals(configuracion.terminador()) && (b == 13 || b == 10)) sep = b == 13 ? "\r" : "\n";
            else if ("AUTO".equals(configuracion.terminador())) continue;
            if (parcial.toString().endsWith(sep)) {
                String trama = parcial.substring(0, parcial.length() - sep.length()); parcial.setLength(0);
                if (descartarTrama) { descartarTrama = false; invalidar(); continue; }
                if (trama.isEmpty()) continue; // Segunda mitad de CRLF en detección automática.
                guardarTrama(trama);
                var peso = parser.leer(trama);
                if (peso.isEmpty()) { invalidar(); continue; }
                Bascula bsc = catalogos.basculaActiva();
                var p = peso.get();
                if (!valoresValidos(p, bsc.getCapacidadKg(), bsc.getDivisionKg())) { invalidar(); continue; }
                boolean cambioDePeso = actual != null && (Double.compare(actual.bruto(), p.bruto().doubleValue()) != 0
                        || Double.compare(actual.tara(), p.tara().doubleValue()) != 0);
                if (!p.estable() || cambioDePeso) { lecturas.clear(); reservas.clear(); }
                ultimaValida = reloj.instant();
                parserIdentificado = p.parser();
                if (configuracion.adaptadorId() == null) {
                    for (var d : detectados) if (d.nombre().equals(puertoElegido) && d.identificador() != null) {
                        configuracion = configuracion.conAdaptador(d.identificador());
                        guardarConfiguracion(configuracion); break;
                    }
                }
                actual = new LecturaBascula(bsc.getCodigo(), bsc.modeloCompleto(), p.bruto().subtract(p.tara()).doubleValue(),
                        p.bruto().doubleValue(), p.tara().doubleValue(), p.unidad(), p.estable(), "NETO", false,
                        bsc.getCapacidadKg().doubleValue(), bsc.getDivisionKg().doubleValue(), ultimaValida,
                        "conectada", UUID.randomUUID().toString());
                // Solo se conservan capturas mientras la carga permanezca estable y sin cambios.
                lecturas.entrySet().removeIf(e -> reloj.millis() - e.getValue().ts().toEpochMilli() > configuracion.esperaMs());
                if (lecturas.size() >= 300) lecturas.remove(lecturas.keySet().iterator().next());
                lecturas.put(actual.lecturaId(), actual);
                cambiar(p.estable() ? "CONECTADA" : "INESTABLE", null);
                socket.difundir(actual);
            }
        }
    }
    static boolean valoresValidos(ParserSerie.Peso p, BigDecimal capacidad, BigDecimal division) {
        return "kg".equals(p.unidad()) && p.bruto().signum() >= 0 && p.bruto().compareTo(capacidad) <= 0
                && p.tara().signum() >= 0 && p.tara().compareTo(p.bruto()) <= 0 && division.signum() > 0
                && p.bruto().remainder(division).signum() == 0 && p.tara().remainder(division).signum() == 0
                // El almacenamiento histórico resuelve décimas de kg: no redondear una lectura física.
                && p.bruto().stripTrailingZeros().scale() <= 1 && p.tara().stripTrailingZeros().scale() <= 1;
    }
    static String elegirPuerto(ConfiguracionSerie c, List<PuertoSerie.Dispositivo> dispositivos) {
        List<PuertoSerie.Dispositivo> candidatos;
        if (c.adaptadorId() != null && !c.adaptadorId().isBlank()) {
            candidatos = dispositivos.stream().filter(d -> c.adaptadorId().equals(d.identificador())).toList();
        } else if (!"AUTO".equals(c.puerto())) {
            return c.puerto();
        } else candidatos = dispositivos.stream().filter(PuertoSerie.Dispositivo::usb).toList();
        if (candidatos.isEmpty()) throw new PuertoSerie.Fallo("PUERTO_INEXISTENTE", "No se detectó el adaptador configurado");
        if (candidatos.size() != 1) throw new PuertoSerie.Fallo("SELECCIONAR_PUERTO", "Hay varios adaptadores; elija uno en Administración");
        return candidatos.getFirst().nombre();
    }
    /** Botón Capturar: fija una muestra reciente para el usuario, sin aceptar pesos del navegador. */
    public synchronized Captura reservar(String id, Long usuario) {
        LecturaBascula lectura = consumir(id, catalogos.basculaActiva());
        if (lectura.bruto() <= 0 || lectura.tara() >= lectura.bruto())
            throw ApiExcepcion.validacion("lecturaId", "Coloque la carga y espere un peso estable.");
        reservas.entrySet().removeIf(e -> !e.getValue().venceEn().isAfter(reloj.instant()) || e.getValue().usuario().equals(usuario));
        if (reservas.size() >= 100) reservas.remove(reservas.keySet().iterator().next());
        Instant venceEn = reloj.instant().plusSeconds(120);
        reservas.put(id, new Reserva(lectura, usuario, venceEn));
        return new Captura(lectura, venceEn);
    }

    /** Guardar: reserva del mismo usuario, una sola vez, con comunicación aún válida. */
    public synchronized LecturaBascula consumir(String id, Bascula b, Long usuario) {
        Reserva reserva = id == null ? null : reservas.get(id);
        if (reserva == null || !reserva.usuario().equals(usuario))
            throw ApiExcepcion.validacion("lecturaId", "Capture el peso nuevamente antes de guardar.");
        reservas.remove(id);
        LecturaBascula lectura = reserva.lectura();
        if (!reserva.venceEn().isAfter(reloj.instant()) || !estado().capturaFisicaHabilitada()
                || !b.getCodigo().equals(lectura.bascula())
                || Double.compare(b.getCapacidadKg().doubleValue(), lectura.capacidad()) != 0
                || Double.compare(b.getDivisionKg().doubleValue(), lectura.division()) != 0) {
            throw ApiExcepcion.validacion("lecturaId", "El peso ya no está disponible. Revise la báscula y capture nuevamente.");
        }
        return lectura;
    }

    synchronized LecturaBascula consumir(String id, Bascula b) {
        LecturaBascula lectura = id == null ? null : lecturas.remove(id);
        if (!"CONECTADA".equals(estado) || actual == null || !actual.estable() || lectura == null
                || !lectura.estable() || !b.getCodigo().equals(lectura.bascula())
                || reloj.millis() - lectura.ts().toEpochMilli() > configuracion.esperaMs()
                || Double.compare(b.getCapacidadKg().doubleValue(), lectura.capacidad()) != 0
                || Double.compare(b.getDivisionKg().doubleValue(), lectura.division()) != 0) {
            throw ApiExcepcion.validacion("lecturaId", "Captura física no válida, vencida o ya utilizada. Revise la conexión y capture nuevamente.");
        }
        // Una muestra del mismo estado no puede capturarse desde dos terminales.
        lecturas.clear();
        return lectura;
    }
    private void invalidar() { lecturas.clear(); reservas.clear(); actual = null; cambiar("PROTOCOLO", null); }
    private void guardarTrama(String trama) {
        if (tramas.size() == 20) tramas.removeFirst(); tramas.addLast(trama);
    }
    private void cambiar(String nuevo, String detalle) {
        if (!nuevo.equals(estado) && Set.of("PUERTO_INEXISTENTE", "PUERTO_OCUPADO", "ACCESO_DENEGADO", "PROTOCOLO", "INTERRUMPIDA", "ERROR").contains(nuevo)) {
            if (errores.size() == 20) errores.removeFirst();
            errores.addLast(reloj.instant() + " · " + nuevo + (detalle == null ? "" : " · " + detalle));
        }
        estado = nuevo; error = detalle;
        if (!"CONECTADA".equals(nuevo) && !"INESTABLE".equals(nuevo)) { lecturas.clear(); reservas.clear(); actual = null; }
        socket.difundirEstado(estado());
    }
    private void registrar(Throwable ex) { LoggerFactory.getLogger(getClass()).warn("Fallo serial {}: {}", configuracion.puerto(), ex.toString()); }
    @PreDestroy public synchronized void terminar() { habilitado = false; hilo.shutdownNow(); cerrarPuerto(); }
}
