package ni.com.incasa.pesaje.bascula;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Pattern;

public interface ParserSerie {
    record Peso(BigDecimal bruto, BigDecimal tara, boolean estable, String unidad, String parser) { }
    Optional<Peso> leer(String trama);

    static ParserSerie ascii(ConfiguracionSerie c) {
        return formato(c.formato(), c.unidad(), c.estable(), "ASCII");
    }
    static ParserSerie seleccionado(ConfiguracionSerie c) {
        ParserSerie csv = formato("(?<estado>ST|US),(?<bruto>[+-]?[0-9]+(?:\\.[0-9]+)?),(?<tara>[+]?[0-9]+(?:\\.[0-9]+)?),(?<unidad>kg)", "kg", "ST", "CSV_KG");
        ParserSerie espacios = formato("(?<estado>ST|US) +(?<bruto>[+-]?[0-9]+(?:\\.[0-9]+)?) +(?<tara>[+]?[0-9]+(?:\\.[0-9]+)?) +(?<unidad>kg)", "kg", "ST", "ESPACIOS_KG");
        ParserSerie etiquetas = formato("(?<estado>ST|US),GROSS=(?<bruto>[+-]?[0-9]+(?:\\.[0-9]+)?),TARE=(?<tara>[+]?[0-9]+(?:\\.[0-9]+)?),UNIT=(?<unidad>kg)", "kg", "ST", "ETIQUETAS_KG");
        var candidatos = java.util.List.of(csv, espacios, etiquetas, ascii(c));
        return switch (c.parser()) {
            case "CSV_KG" -> csv;
            case "ESPACIOS_KG" -> espacios;
            case "ETIQUETAS_KG" -> etiquetas;
            case "AUTO" -> trama -> {
                for (ParserSerie candidato : candidatos) {
                    var peso = candidato.leer(trama);
                    if (peso.isPresent()) return peso;
                }
                return Optional.empty();
            };
            default -> ascii(c);
        };
    }
    private static ParserSerie formato(String formato, String unidad, String estable, String nombre) {
        Pattern patron = Pattern.compile(formato);
        return trama -> {
            var m = patron.matcher(trama);
            if (!m.matches()) return Optional.empty();
            try {
                if (!unidad.equals(m.group("unidad"))) return Optional.empty();
                return Optional.of(new Peso(new BigDecimal(m.group("bruto")), new BigDecimal(m.group("tara")),
                        estable.equals(m.group("estado")), m.group("unidad"), nombre));
            } catch (IllegalArgumentException ex) { return Optional.empty(); }
        };
    }
}
