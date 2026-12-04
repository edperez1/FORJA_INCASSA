package ni.com.incasa.pesaje.bascula;

import ni.com.incasa.pesaje.comun.ApiExcepcion;
import java.util.Set;
import java.util.regex.Pattern;

/** Formato provisional explícito; nunca se deduce un peso de números sueltos. */
public record ConfiguracionSerie(String puerto, int baudios, int bits, int paridad,
        int parada, int flujo, String terminador, String parser, String formato,
        String unidad, String estable, long esperaMs, long reconexionMs, String adaptadorId) {
    public ConfiguracionSerie(String puerto, int baudios, int bits, int paridad, int parada, int flujo,
            String terminador, String parser, String formato, String unidad, String estable, long esperaMs, long reconexionMs) {
        this(puerto, baudios, bits, paridad, parada, flujo, terminador, parser, formato, unidad, estable, esperaMs, reconexionMs, null);
    }
    public ConfiguracionSerie {
        if (puerto != null) puerto = puerto.trim().toUpperCase(java.util.Locale.ROOT);
    }
    public static ConfiguracionSerie inicial(String puerto) {
        return new ConfiguracionSerie(puerto, 9600, 8, 0, 1, 0, "AUTO", "AUTO",
                "(?<estado>ST|US),(?<bruto>[+-]?[0-9]+(?:\\.[0-9]+)?),(?<tara>[+]?[0-9]+(?:\\.[0-9]+)?),(?<unidad>kg)",
                "kg", "ST", 3000, 5000);
    }
    public ConfiguracionSerie validar() {
        if (puerto == null || !("AUTO".equals(puerto) || puerto.matches("COM[1-9][0-9]{0,3}")) || baudios < 300 || baudios > 921600
                || bits < 5 || bits > 8 || paridad < 0 || paridad > 4
                || !Set.of(1, 2, 3).contains(parada) || !Set.of(0, 17, 4096, 65536, 69632).contains(flujo)
                || terminador == null || !Set.of("AUTO", "CR", "LF", "CRLF").contains(terminador)
                || parser == null || !Set.of("AUTO", "ASCII", "CSV_KG", "ESPACIOS_KG", "ETIQUETAS_KG").contains(parser)
                || !"kg".equals(unidad) || estable == null || estable.isBlank() || estable.length() > 20
                || esperaMs < 500 || esperaMs > 30000 || reconexionMs < 1000 || reconexionMs > 60000
                || formato == null || formato.length() > 300 || (adaptadorId != null && adaptadorId.length() > 250)) {
            throw ApiExcepcion.validacion("configuracion", "Parámetros seriales inválidos");
        }
        try {
            Pattern.compile(formato);
            for (String grupo : Set.of("estado", "bruto", "tara", "unidad"))
                if (!formato.contains("(?<" + grupo + ">")) throw new IllegalArgumentException();
        } catch (IllegalArgumentException ex) {
            throw ApiExcepcion.validacion("formato", "El formato requiere grupos estado, bruto, tara y unidad");
        }
        return this;
    }
    public String separador() { return switch (terminador) { case "CR" -> "\r"; case "LF" -> "\n"; default -> "\r\n"; }; }
    public ConfiguracionSerie conPuerto(String nombre) {
        return new ConfiguracionSerie(nombre, baudios, bits, paridad, parada, flujo, terminador, parser,
                formato, unidad, estable, esperaMs, reconexionMs, adaptadorId);
    }
    public ConfiguracionSerie conAdaptador(String identificador) {
        return new ConfiguracionSerie(puerto, baudios, bits, paridad, parada, flujo, terminador, parser,
                formato, unidad, estable, esperaMs, reconexionMs, identificador);
    }
}
