package ni.com.incasa.pesaje.kardex;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Las pestañas del Excel KARDEX (ALA, TRE, GAL, DES): qué productos lleva cada
 * hoja, tal como aparecen en su columna B. Así «GAL» en el sistema muestra los
 * mismos productos que la hoja GAL. Fuente: kardex/excel/secciones.txt.
 */
public final class SeccionesKardex {

    private static final Map<String, Set<String>> SECCIONES = cargar();

    private SeccionesKardex() { }

    public static Set<String> codigos(String seccion) {
        return seccion == null ? null : SECCIONES.get(seccion.trim().toUpperCase(Locale.ROOT));
    }

    public static List<String> nombres() { return List.copyOf(SECCIONES.keySet()); }

    private static Map<String, Set<String>> cargar() {
        Map<String, Set<String>> m = new LinkedHashMap<>();
        try (InputStream in = SeccionesKardex.class.getClassLoader().getResourceAsStream("kardex/excel/secciones.txt")) {
            if (in == null) return m;
            for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (l.isBlank() || l.startsWith("#") || !l.contains(":")) continue;
                String[] p = l.split(":", 2);
                m.put(p[0].trim(), Set.of(p[1].trim().split(",")));
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer kardex/excel/secciones.txt", e);
        }
        return m;
    }
}
