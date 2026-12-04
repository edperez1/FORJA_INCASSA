package ni.com.incasa.pesaje.bascula;

import ni.com.incasa.pesaje.catalogo.*;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServicioSerieTest {
    ServicioSerie servicio;
    PuertoSerie puerto;
    Bascula b;
    BasculaWebSocketHandler socket;
    Instant ahora = Instant.parse("2026-10-29T12:00:00Z");
    @BeforeEach void preparar() {
        puerto = mock(PuertoSerie.class); socket = mock(BasculaWebSocketHandler.class);
        var catalogos = mock(CatalogoServicio.class); b = mock(Bascula.class);
        when(b.getCodigo()).thenReturn("BASC-01"); when(b.modeloCompleto()).thenReturn("Equipo de prueba");
        when(b.getCapacidadKg()).thenReturn(new BigDecimal("4600"));
        when(b.getDivisionKg()).thenReturn(new BigDecimal("0.5"));
        when(catalogos.basculaActiva()).thenReturn(b);
        when(puerto.leer()).thenReturn(new byte[0]);
        when(puerto.dispositivos()).thenReturn(List.of(new PuertoSerie.Dispositivo("COM3", "Puerto de prueba", false)));
        servicio = new ServicioSerie(puerto, catalogos, socket, mock(JdbcTemplate.class), new ObjectMapper(), "COM3", false);
        tiempo(0);
    }
    @AfterEach void cerrar() { servicio.terminar(); }
    void tiempo(long ms) { servicio.reloj = Clock.fixed(ahora.plusMillis(ms), ZoneOffset.UTC); }
    void trama(String s) { servicio.recibir(s.getBytes(StandardCharsets.US_ASCII)); }
    LecturaBascula ultima() {
        var captor = org.mockito.ArgumentCaptor.forClass(LecturaBascula.class);
        verify(socket, atLeastOnce()).difundir(captor.capture());
        return captor.getValue();
    }
    @Test void arrancaSinEquipoYSeReconecta() {
        doThrow(new PuertoSerie.Fallo("PUERTO_INEXISTENTE", "COM3")).doNothing().when(puerto).abrir(any());
        servicio.paso(); assertThat(servicio.estado().estado()).isEqualTo("PUERTO_INEXISTENTE");
        tiempo(5001); servicio.paso(); assertThat(servicio.estado().estado()).isEqualTo("SIN_RESPUESTA");
        trama("ST,+1200.0,10.0,kg\r\n"); assertThat(servicio.estado().estado()).isEqualTo("CONECTADA");
    }
    @Test void ocupadoYAccesoDenegadoNoDetienenServidor() {
        for (String estado : List.of("PUERTO_OCUPADO", "ACCESO_DENEGADO", "ERROR")) {
            doThrow(new PuertoSerie.Fallo(estado, "fallo controlado")).when(puerto).abrir(any());
            servicio.reconectar(); assertThatCode(servicio::paso).doesNotThrowAnyException();
            assertThat(servicio.estado().estado()).isEqualTo(estado);
        }
    }
    @Test void fragmentosYVariasTramas() {
        trama("ST,+12"); assertThat(servicio.estado().ultimaValida()).isNull();
        trama("00.0,10.0,kg"); assertThat(servicio.estado().ultimaValida()).isNull();
        trama("\r\nST,+1300.0,0.0,kg\r\n"); assertThat(ultima().bruto()).isEqualTo(1300.0);
        assertThat(ultima().origen()).isEqualTo("conectada");
    }
    @Test void formatosNumerosSueltosYUnidadesNoSonPesos() {
        for (String s : List.of("1234", "ST,1200,0,lb", "ruido ST,+1200.0,0,kg", "ST,-1.0,0,kg",
                "ST,4600.5,0,kg", "ST,1000.1,0,kg", "ST,1000,1001,kg")) {
            trama(s + "\r\n"); assertThat(servicio.estado().estado()).isEqualTo("PROTOCOLO");
        }
        verify(socket, never()).difundir(any());
    }
    @Test void limiteDeMemoriaYRecuperacionDeTramaCorrupta() {
        trama("x".repeat(900) + "ST,1000,0,kg\r\n"); verify(socket, never()).difundir(any());
        servicio.recibir(new byte[]{(byte)255}); trama("ST,1000,0,kg\r\n"); verify(socket, never()).difundir(any());
        for (int i = 0; i < 400; i++) trama("ST,1000,0,kg\r\n");
        assertThat(servicio.estado().tramas()).hasSize(20);
        assertThat(ultima().bruto()).isEqualTo(1000);
    }
    @Test void silencioDesconexionYRecuperacion() {
        servicio.paso(); tiempo(3001); servicio.paso();
        assertThat(servicio.estado().estado()).isEqualTo("SIN_RESPUESTA");
        servicio.reconectar(); servicio.paso(); trama("ST,1000,0,kg\r\n");
        tiempo(6002); servicio.paso(); assertThat(servicio.estado().estado()).isEqualTo("INTERRUMPIDA");
        servicio.reconectar(); servicio.paso();
        doThrow(new PuertoSerie.Fallo("INTERRUMPIDA", "cable retirado")).when(puerto).leer();
        servicio.paso(); assertThat(servicio.estado().estado()).isEqualTo("INTERRUMPIDA");
    }
    @Test void capturaUnicaAntiguedadEstabilidadYDispositivo() {
        trama("ST,1000,0,kg\r\n"); String id = ultima().lecturaId();
        assertThat(servicio.consumir(id, b).bruto()).isEqualTo(1000);
        assertThatThrownBy(() -> servicio.consumir(id, b)).isInstanceOf(ApiExcepcion.class);
        trama("US,1000,0,kg\r\n"); String inestable = ultima().lecturaId();
        assertThatThrownBy(() -> servicio.consumir(inestable, b)).isInstanceOf(ApiExcepcion.class);
        trama("ST,1000,0,kg\r\n"); String antigua = ultima().lecturaId(); tiempo(3001);
        assertThatThrownBy(() -> servicio.consumir(antigua, b)).isInstanceOf(ApiExcepcion.class);
        trama("ST,1000,0,kg\r\n"); String otro = ultima().lecturaId(); when(b.getCodigo()).thenReturn("OTRA");
        assertThatThrownBy(() -> servicio.consumir(otro, b)).isInstanceOf(ApiExcepcion.class);
    }
    @Test void perdidaDeConexionInvalidaUnaCaptura() {
        servicio.paso(); trama("ST,1000,0,kg\r\n"); String id = ultima().lecturaId();
        servicio.desconectar();
        assertThatThrownBy(() -> servicio.consumir(id, b)).isInstanceOf(ApiExcepcion.class);
        verify(puerto, atLeastOnce()).cerrar();
    }
    @Test void datosSinTerminadorSeDiagnosticanComoProtocoloIncompatible() {
        servicio.paso(); trama("ST,1000,0,kg"); tiempo(3001); servicio.paso();
        assertThat(servicio.estado().estado()).isEqualTo("PROTOCOLO");
        assertThat(servicio.estado().tramas()).anyMatch(t -> t.startsWith("PARCIAL:"));
    }
    @Test void simulacionBackendNoAbreHardwareNiEmiteLecturaFisica() {
        var sim = new ServicioSerie(puerto, mock(CatalogoServicio.class), socket,
                mock(JdbcTemplate.class), new ObjectMapper(), "COM3", true);
        try {
            sim.paso(); assertThat(sim.estado().estado()).isEqualTo("SIMULACION");
            verify(puerto, never()).abrir(any()); verify(socket, never()).difundir(any());
        } finally { sim.terminar(); }
    }
    @Test void parametrosSerialesIncorrectosNoImpidenElArranque() {
        var mal = new ServicioSerie(puerto, mock(CatalogoServicio.class), socket,
                mock(JdbcTemplate.class), new ObjectMapper(), "NO_ES_UN_COM", false);
        try {
            assertThatCode(mal::iniciar).doesNotThrowAnyException();
            assertThat(mal.estado().estado()).isEqualTo("ERROR");
            verify(puerto, never()).abrir(any());
        } finally { mal.terminar(); }
    }
    @Test void noCapturaAnteriorTrasMovimientoOProtocoloErroneo() {
        trama("ST,1000,0,kg\r\n"); String id = ultima().lecturaId();
        trama("US,1001,0,kg\r\n"); trama("ST,1000,0,kg\r\n");
        assertThatThrownBy(() -> servicio.consumir(id, b)).isInstanceOf(ApiExcepcion.class);
        String nueva = ultima().lecturaId(); trama("123\r\n");
        assertThatThrownBy(() -> servicio.consumir(nueva, b)).isInstanceOf(ApiExcepcion.class);
    }
    @Test void configuracionYParserConTerminadorAlternativo() {
        var base = ConfiguracionSerie.inicial("COM3");
        var c = new ConfiguracionSerie("COM4", 19200, 7, 2, 3, 0, "LF", "ASCII", base.formato(), "kg", "ST", 2000, 4000);
        assertThat(c.validar().separador()).isEqualTo("\n");
        assertThat(ParserSerie.ascii(c).leer("ST,+1000.0,0,kg")).isPresent();
        assertThat(ParserSerie.ascii(c).leer("US,+1000.0,0,kg").orElseThrow().estable()).isFalse();
        assertThatThrownBy(() -> ConfiguracionSerie.inicial("COM0").validar()).isInstanceOf(ApiExcepcion.class);
    }
    @Test void estadoPublicoDistinguePuertoAbiertoDeComunicacionFisica() {
        servicio.paso();
        assertThat(servicio.estado().estado()).isEqualTo("SIN_RESPUESTA");
        assertThat(servicio.estado().estadoFisico()).isEqualTo("DESCONECTADA");
        assertThat(servicio.estado().capturaFisicaHabilitada()).isFalse();
        trama("ST,1000,0,kg\r\n");
        assertThat(servicio.estado().estadoFisico()).isEqualTo("CONECTADA");
        assertThat(servicio.estado().capturaFisicaHabilitada()).isTrue();
        assertThat(servicio.estado().publico().tramas()).isEmpty();
        assertThat(servicio.estado().lecturaFisica().origen()).isEqualTo("conectada");
        trama("US,1000,0,kg\r\n");
        assertThat(servicio.estado().estadoFisico()).isEqualTo("CONECTADA");
        assertThat(servicio.estado().capturaFisicaHabilitada()).isFalse();
        tiempo(3001);
        assertThat(servicio.estado().estadoFisico()).isEqualTo("DESCONECTADA");
        assertThat(servicio.estado().lecturaFisica()).isNull();
        assertThat(servicio.estado().capturaFisicaHabilitada()).isFalse();
    }
    @Test void capturaFijaUnPesoRealMientrasSeCompletaElFormulario() {
        trama("ST,1000,0,kg\r\n");
        var captura = servicio.reservar(ultima().lecturaId(), 10L);
        tiempo(30000); trama("ST,1000,0,kg\r\n");
        var guardada = servicio.consumir(captura.lectura().lecturaId(), b, 10L);
        assertThat(guardada.bruto()).isEqualTo(1000);
        assertThat(guardada.ts()).isEqualTo(ahora);
        assertThatThrownBy(() -> servicio.consumir(guardada.lecturaId(), b, 10L)).isInstanceOf(ApiExcepcion.class);
    }
    @Test void unaCapturaNoPuedeGuardarlaOtroUsuario() {
        trama("ST,1000,0,kg\r\n"); String id = ultima().lecturaId();
        servicio.reservar(id, 10L);
        assertThatThrownBy(() -> servicio.consumir(id, b, 11L)).isInstanceOf(ApiExcepcion.class);
        assertThat(servicio.consumir(id, b, 10L).lecturaId()).isEqualTo(id);
    }
    @Test void capturaCaducadaSeRechazaAunqueHayaLecturasNuevas() {
        trama("ST,1000,0,kg\r\n"); String id = ultima().lecturaId(); servicio.reservar(id, 10L);
        tiempo(120001); trama("ST,1000,0,kg\r\n");
        assertThatThrownBy(() -> servicio.consumir(id, b, 10L)).isInstanceOf(ApiExcepcion.class);
    }
    @Test void capturaSeInvalidaPorMovimientoFalloODesconexion() {
        for (String evento : List.of("movimiento", "protocolo", "desconexion")) {
            trama("ST,1000,0,kg\r\n"); String id = ultima().lecturaId(); servicio.reservar(id, 10L);
            switch (evento) {
                case "movimiento" -> trama("US,1000,0,kg\r\n");
                case "protocolo" -> trama("datos incomprensibles\r\n");
                default -> servicio.desconectar();
            }
            trama("ST,1000,0,kg\r\n");
            assertThatThrownBy(() -> servicio.consumir(id, b, 10L)).isInstanceOf(ApiExcepcion.class);
        }
    }
    @Test void capturaExigePesoPositivoYMuestraEstableReciente() {
        trama("ST,0,0,kg\r\n"); String cero = ultima().lecturaId();
        assertThatThrownBy(() -> servicio.reservar(cero, 10L)).isInstanceOf(ApiExcepcion.class);
        trama("US,1000,0,kg\r\n"); String inestable = ultima().lecturaId();
        assertThatThrownBy(() -> servicio.reservar(inestable, 10L)).isInstanceOf(ApiExcepcion.class);
        trama("ST,1000,0,kg\r\n"); String vencida = ultima().lecturaId(); tiempo(3001);
        assertThatThrownBy(() -> servicio.reservar(vencida, 10L)).isInstanceOf(ApiExcepcion.class);
    }
    @Test void cambiarPesoOTaraInvalidaLaCapturaInclusoConBanderaEstable() {
        for (String tramaNueva : List.of("ST,1000.5,0,kg\r\n", "ST,1000,10,kg\r\n")) {
            trama("ST,1000,0,kg\r\n"); String id = ultima().lecturaId(); servicio.reservar(id, 10L);
            trama(tramaNueva);
            assertThatThrownBy(() -> servicio.consumir(id, b, 10L)).isInstanceOf(ApiExcepcion.class);
        }
    }
    @Test void cicloCompletoDelPuertoLeeCapturaSeDesconectaYRecupera() {
        when(puerto.leer()).thenReturn("ST,+10".getBytes(StandardCharsets.US_ASCII),
                "00.0,0.0,kg\r\n".getBytes(StandardCharsets.US_ASCII));
        servicio.paso(); assertThat(servicio.estado().capturaFisicaHabilitada()).isFalse();
        servicio.paso(); assertThat(servicio.estado().capturaFisicaHabilitada()).isTrue();
        String id = ultima().lecturaId(); servicio.reservar(id, 10L);
        doThrow(new PuertoSerie.Fallo("INTERRUMPIDA", "Cable retirado")).when(puerto).leer();
        servicio.paso(); assertThat(servicio.estado().estadoFisico()).isEqualTo("DESCONECTADA");
        assertThatThrownBy(() -> servicio.consumir(id, b, 10L)).isInstanceOf(ApiExcepcion.class);
        doReturn("ST,+1000.0,0.0,kg\r\n".getBytes(StandardCharsets.US_ASCII)).when(puerto).leer();
        tiempo(5001); servicio.paso();
        assertThat(servicio.estado().estadoFisico()).isEqualTo("CONECTADA");
        String nueva = ultima().lecturaId(); servicio.reservar(nueva, 10L);
        assertThat(servicio.consumir(nueva, b, 10L).bruto()).isEqualTo(1000.0);
        verify(puerto, times(2)).abrir(any());
    }
    @Test void autoDetectaUsbSinDeclararConexionHastaRecibirPeso() {
        var usb = new PuertoSerie.Dispositivo("COM9", "USB Serial de prueba", true, "USB:0403:6001:SN:PRUEBA");
        when(puerto.dispositivos()).thenReturn(List.of(usb));
        servicio.configurar(ConfiguracionSerie.inicial("AUTO"));
        servicio.paso(); assertThat(servicio.estado().estado()).isEqualTo("ADAPTADOR_DETECTADO");
        assertThat(servicio.estado().capturaFisicaHabilitada()).isFalse();
        verify(puerto, never()).abrir(any());
        tiempo(101); servicio.paso();
        assertThat(servicio.estado().estado()).isEqualTo("SIN_RESPUESTA");
        assertThat(servicio.estado().estadoFisico()).isEqualTo("DESCONECTADA");
        when(puerto.leer()).thenReturn("ST,2000,0,kg\r\n".getBytes(StandardCharsets.US_ASCII));
        servicio.paso();
        assertThat(servicio.estado().estadoFisico()).isEqualTo("CONECTADA");
        assertThat(servicio.estado().puerto()).isEqualTo("COM9");
        assertThat(servicio.estado().parserIdentificado()).isEqualTo("CSV_KG");
        assertThat(servicio.configuracion().adaptadorId()).isEqualTo(usb.identificador());
    }
    @Test void reconoceAdaptadorConocidoAunqueCambieElNumeroCom() {
        String id = "USB:0403:6001:SN:MI-BASCULA";
        var c = ConfiguracionSerie.inicial("COM3").conAdaptador(id);
        assertThat(ServicioSerie.elegirPuerto(c, List.of(
                new PuertoSerie.Dispositivo("COM3", "Otro adaptador", true, "OTRO"),
                new PuertoSerie.Dispositivo("COM14", "Adaptador conocido", true, id)))).isEqualTo("COM14");
        assertThatThrownBy(() -> ServicioSerie.elegirPuerto(c, List.of(
                new PuertoSerie.Dispositivo("COM3", "Otro adaptador", true, "OTRO")))).isInstanceOf(PuertoSerie.Fallo.class);
    }
    @Test void autoNoAdivinaEntreVariosUsbNiAbreUnPuertoNoUsb() {
        var c = ConfiguracionSerie.inicial("AUTO");
        assertThatThrownBy(() -> ServicioSerie.elegirPuerto(c, List.of(
                new PuertoSerie.Dispositivo("COM1", "Puerto nativo", false)))).isInstanceOf(PuertoSerie.Fallo.class);
        assertThatThrownBy(() -> ServicioSerie.elegirPuerto(c, List.of(
                new PuertoSerie.Dispositivo("COM4", "USB A", true),
                new PuertoSerie.Dispositivo("COM5", "USB B", true)))).isInstanceOf(PuertoSerie.Fallo.class);
    }
    @Test void desconectarUsbInvalidaCapturaYReconectaConOtraNumeracion() {
        String id = "USB:0403:6001:SN:PRUEBA";
        when(puerto.dispositivos()).thenReturn(List.of(new PuertoSerie.Dispositivo("COM9", "USB", true, id)));
        when(puerto.leer()).thenReturn("ST,2000,0,kg\r\n".getBytes(StandardCharsets.US_ASCII));
        servicio.configurar(ConfiguracionSerie.inicial("AUTO"));
        servicio.paso(); tiempo(101); servicio.paso();
        String muestra = ultima().lecturaId(); servicio.reservar(muestra, 10L);
        when(puerto.dispositivos()).thenReturn(List.of()); tiempo(2101); servicio.paso();
        assertThat(servicio.estado().estadoFisico()).isEqualTo("DESCONECTADA");
        assertThatThrownBy(() -> servicio.consumir(muestra, b, 10L)).isInstanceOf(ApiExcepcion.class);
        when(puerto.dispositivos()).thenReturn(List.of(new PuertoSerie.Dispositivo("COM11", "USB", true, id)));
        tiempo(7102); servicio.paso(); tiempo(7203); servicio.paso();
        assertThat(servicio.estado().puerto()).isEqualTo("COM11");
        assertThat(servicio.estado().estadoFisico()).isEqualTo("CONECTADA");
        verify(puerto, times(2)).abrir(any());
    }
    @Test void parsersAutomaticosSoloReconocenFormatosCompletosConEstadoUnidadYTara() {
        var parser = ParserSerie.seleccionado(ConfiguracionSerie.inicial("AUTO"));
        assertThat(parser.leer("ST,2000,0,kg").orElseThrow().parser()).isEqualTo("CSV_KG");
        assertThat(parser.leer("US +50.0 0 kg").orElseThrow().estable()).isFalse();
        assertThat(parser.leer("ST,GROSS=3001.0,TARE=0.5,UNIT=kg").orElseThrow().parser()).isEqualTo("ETIQUETAS_KG");
        for (String invalida : List.of("2000", "ST,GS,+2000.0kg", "ST,2000,0,lb", "ST 2000 kg"))
            assertThat(parser.leer(invalida)).isEmpty();
    }
    @Test void referenciasDeProduccionNoSeConviertenEnLimitesDeCapacidad() {
        for (String peso : List.of("1.0", "49.5", "2001.5", "3000.5", "4600.0")) {
            trama("ST," + peso + ",0,kg\r\n");
            assertThat(servicio.estado().capturaFisicaHabilitada()).isTrue();
        }
        trama("ST,4600.5,0,kg\r\n");
        assertThat(servicio.estado().capturaFisicaHabilitada()).isFalse();
    }
    @Test void terminadoresAutomaticosAceptanCrLfYCrLfFragmentados() {
        for (String terminador : List.of("\r", "\n", "\r\n")) {
            trama("ST,1000,0,kg");
            for (char c : terminador.toCharArray()) trama(String.valueOf(c));
            assertThat(servicio.estado().estadoFisico()).isEqualTo("CONECTADA");
            assertThat(servicio.estado().lecturaFisica().bruto()).isEqualTo(1000.0);
        }
    }
    @Test void configuracionPersistidaRecuperaIdentidadYAdmiteFormatoAnterior() {
        var json = new ObjectMapper();
        var original = ConfiguracionSerie.inicial("AUTO").conAdaptador("USB:0403:6001:SN:BASCULA");
        var recuperada = json.readValue(json.writeValueAsString(original), ConfiguracionSerie.class);
        assertThat(recuperada.adaptadorId()).isEqualTo(original.adaptadorId());
        assertThat(recuperada.validar().parser()).isEqualTo("AUTO");
        String anterior = json.writeValueAsString(original).replace(",\"adaptadorId\":\"USB:0403:6001:SN:BASCULA\"", "");
        assertThat(json.readValue(anterior, ConfiguracionSerie.class).adaptadorId()).isNull();
    }
    @Test void inventarioSeActualizaAunqueElOperadorDesconecteElLector() {
        servicio.desconectar();
        when(puerto.dispositivos()).thenReturn(List.of(new PuertoSerie.Dispositivo("COM8", "USB-RS232", true)));
        servicio.paso();
        assertThat(servicio.estado().dispositivos()).extracting(PuertoSerie.Dispositivo::nombre).containsExactly("COM8");
        assertThat(servicio.estado().estado()).isEqualTo("DESCONECTADA");
        verify(puerto, never()).abrir(any());
    }
}
