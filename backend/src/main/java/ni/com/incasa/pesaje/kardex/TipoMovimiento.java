package ni.com.incasa.pesaje.kardex;

/**
 * Tipos de movimiento del KARDEX (Catalog CC!E7:H12 más los que en el Excel
 * se distinguían por la bodega de destino).
 *
 *   I    Saldo inicial         → bodega (SEM). Carga de arranque o importación.
 *   E    Entrada de producción  planta/origen → bodega. Aquí nace el certificado.
 *   S    Salida de bodega       bodega → planta, consumo, venta, segunda… Reutiliza
 *                               el certificado: NO exige pesaje nuevo.
 *   D    Devolución             planta → bodega.
 *   T    Producto terminado     planta → PT (producción informada, sin certificado).
 *   DES  Desperdicio            planta → DES (en el Excel: Trans E con bodega DES).
 *   TR   Traslado               entre dos centros cualesquiera.
 *   AJ   Ajuste                 por inventario físico: + a destino o − de origen.
 */
public enum TipoMovimiento {
    I("Saldo inicial"),
    E("Entrada de producción"),
    S("Salida de bodega"),
    D("Devolución"),
    T("Producto terminado"),
    DES("Desperdicio"),
    TR("Traslado"),
    AJ("Ajuste por inventario");

    private final String nombre;

    TipoMovimiento(String nombre) { this.nombre = nombre; }

    public String nombre() { return nombre; }

    public static TipoMovimiento desde(String s) {
        if (s == null) return null;
        for (TipoMovimiento t : values()) if (t.name().equalsIgnoreCase(s.trim())) return t;
        return null;
    }

    /**
     * Orden dentro de un mismo día cuando sólo se conoce la fecha (importación):
     * primero lo que entra a bodega y al final las salidas, porque una bobina
     * tiene que existir antes de despacharse (cert. 289900: E y S el 05-nov).
     */
    public int ordenDelDia() {
        return switch (this) {
            case I -> 0; case E -> 1; case D -> 2; case T -> 3; case DES -> 4; case TR -> 5; case AJ -> 6; case S -> 7;
        };
    }

    /** Movimientos que pueden crear un certificado nuevo cuando el número no existe. */
    public boolean creaCertificado() { return this == I || this == E || this == D; }

    /** Movimientos que no llevan certificado nunca. */
    public boolean sinCertificado() { return this == T || this == DES || this == AJ; }
}
