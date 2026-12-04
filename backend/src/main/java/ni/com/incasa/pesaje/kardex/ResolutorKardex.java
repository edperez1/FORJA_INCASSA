package ni.com.incasa.pesaje.kardex;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Traduce una fila de la hoja Movimientos a un movimiento del sistema, con
 * las mismas equivalencias que usaban las fórmulas del Excel:
 *
 *   · Producto: Movimientos!C = VLOOKUP(Base, Cat. Prod). Un Id «SEM…» es el
 *     producto base saliendo de la bodega SEM (alias).
 *   · Origen:  Movimientos!D = centro de las 3 primeras letras de Base
 *     (MID(A,1,3)). En las devoluciones (D) la columna Origen está tecleada
 *     con el código de la planta que devuelve: se respeta ese valor.
 *   · Destino: Movimientos!F = centro de la columna Bodega.
 *   · Trans E con Bodega DES es un desperdicio (tipo DES).
 *   · Trans F (inventario final) no se importa: se obtiene al cerrar el periodo.
 */
public final class ResolutorKardex {

    /** Lo que el resolutor necesita saber del catálogo. */
    public interface Catalogo {
        Long productoPorIdKardex(String id);
        Long productoPorAlias(String alias);
        Long areaDeAlias(String alias);
        Long areaPorAbreviatura(String abreviatura);
        Long areaPorCodigo(String codigoContable);
        boolean esBodega(Long areaId);
        Long maquina(Long areaId, String codigo);
    }

    public record Resuelto(int fila, TipoMovimiento tipo, LocalDate fecha, Long productoId, Long origenId,
                           Long destinoId, BigDecimal pesoKg, String turno, Long maquinaId, String certificado,
                           List<String> errores, List<String> avisos) {
        public boolean valido() { return errores.isEmpty(); }
    }

    private ResolutorKardex() { }

    public static Resuelto resolver(LectorKardexCsv.Fila f, Catalogo cat) {
        List<String> err = new ArrayList<>(f.errores());
        List<String> avisos = new ArrayList<>();

        String trans = f.trans() == null ? "" : f.trans().trim().toUpperCase(Locale.ROOT);
        String base = f.base() == null ? null : f.base().trim();
        String bodega = f.bodega() == null ? null : f.bodega().trim().toUpperCase(Locale.ROOT);

        // ---- producto ----------------------------------------------------
        Long producto = null;
        Long areaAlias = null;
        if (base == null) {
            err.add("Sin Id de producto (Base)");
        } else {
            producto = cat.productoPorIdKardex(base);
            if (producto == null) {
                producto = cat.productoPorAlias(base);
                if (producto != null) areaAlias = cat.areaDeAlias(base);
            }
            if (producto == null) err.add("El producto «" + base + "» no está en el catálogo");
        }
        String prefijo = base == null || base.length() < 3 ? null : base.substring(0, 3).toUpperCase(Locale.ROOT);
        Long areaPrefijo = areaAlias != null ? areaAlias : prefijo == null ? null : cat.areaPorAbreviatura(prefijo);

        Long destino = bodega == null ? null : cat.areaPorAbreviatura(bodega);
        if (bodega == null) err.add("Sin bodega");
        else if (destino == null) err.add("La bodega «" + bodega + "» no está en el catálogo de centros");

        // ---- tipo, origen y destino --------------------------------------
        TipoMovimiento tipo = null;
        Long origen = areaPrefijo;
        switch (trans) {
            case "I" -> {
                tipo = TipoMovimiento.I;
                // El origen del saldo inicial es sólo informativo (la familia del producto).
                if (origen != null && cat.esBodega(origen)) origen = null;
            }
            case "E" -> tipo = "DES".equals(bodega) ? TipoMovimiento.DES : TipoMovimiento.E;
            case "S" -> tipo = TipoMovimiento.S;
            case "T" -> tipo = TipoMovimiento.T;
            case "D" -> {
                tipo = TipoMovimiento.D;
                if (f.origen() != null) {
                    Long planta = cat.areaPorCodigo(normalizarCodigo(f.origen()));
                    if (planta != null) origen = planta;
                    else avisos.add("Origen «" + f.origen() + "» sin centro: se usa el del producto");
                }
            }
            case "F" -> err.add("Trans F (inventario final) no se importa: se calcula al cerrar el periodo");
            default -> err.add("Tipo de transacción desconocido: «" + f.trans() + "»");
        }
        if (tipo != null && origen == null && tipo != TipoMovimiento.I) {
            err.add("No se pudo deducir el origen del movimiento a partir de «" + base + "»");
        }
        if (origen != null && origen.equals(destino)) err.add("Origen y destino son el mismo centro");

        // ---- peso, turno, máquina, certificado ---------------------------
        BigDecimal peso = f.pesoKg();
        if (peso != null && peso.signum() <= 0) err.add("Peso " + peso.toPlainString() + " kg: el KARDEX no admite pesos en cero");

        String turno = f.turno() == null ? null : f.turno().trim().toUpperCase(Locale.ROOT);
        if (turno != null && !turno.matches("[ABC]")) {
            avisos.add("Turno «" + f.turno() + "» no reconocido: se deja vacío");
            turno = null;
        }
        Long maquina = null;
        if (f.maquina() != null && origen != null) {
            maquina = cat.maquina(origen, f.maquina().trim());
            if (maquina == null) avisos.add("Máquina «" + f.maquina() + "» no registrada en la planta: se deja vacía");
        }
        String cert = f.certificado() == null ? null : f.certificado().trim();
        if (cert != null && tipo != null && tipo.sinCertificado()) {
            avisos.add("Un movimiento " + tipo.name() + " no lleva certificado: se ignora «" + cert + "»");
            cert = null;
        }
        return new Resuelto(f.fila(), tipo, f.fecha(), producto, origen, destino, peso, turno, maquina, cert,
                List.copyOf(err), List.copyOf(avisos));
    }

    /** «5» → «05», «15.1» se conserva, «2.0» → «02». */
    static String normalizarCodigo(String c) {
        String t = c.trim();
        if (t.matches("\\d+\\.0+")) t = t.substring(0, t.indexOf('.'));
        if (t.matches("\\d")) t = "0" + t;
        return t;
    }
}
