package ni.com.incasa.pesaje.catalogo;

/**
 * Papel de un centro de costo en el KARDEX.
 *
 *   BODEGA   guarda existencias (SEM 01, DES 13, PT 14). Sólo las bodegas
 *            tienen saldo: es lo que calculan las hojas TRE, GAL, ALA…
 *   PLANTA   transforma: recibe salidas de bodega y devuelve producción,
 *            devoluciones y desperdicio.
 *   ORIGEN   entrada de materia prima (ALA bodega MP, IMP importado).
 *   CONSUMO  consumos internos 15.1 a 15.11.
 *   DESTINO  venta, segunda, carretes, amarra, reposición.
 */
public enum ClaseCentro {
    PLANTA, BODEGA, ORIGEN, CONSUMO, DESTINO;

    public static ClaseCentro desde(String s) {
        if (s == null) return null;
        for (ClaseCentro c : values()) if (c.name().equals(s)) return c;
        return null;
    }
}
