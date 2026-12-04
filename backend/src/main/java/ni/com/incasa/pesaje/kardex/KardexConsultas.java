package ni.com.incasa.pesaje.kardex;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Carga movimientos vigentes como {@link CalculoKardex.Mov} para los cálculos. */
@Component
public class KardexConsultas {

    private final MovimientoRepositorio movimientos;

    public KardexConsultas(MovimientoRepositorio movimientos) {
        this.movimientos = movimientos;
    }

    /** Fila de {@link MovimientoRepositorio#proyeccion} → Mov. */
    static CalculoKardex.Mov mov(Object[] f) {
        return new CalculoKardex.Mov((Long) f[0], (TipoMovimiento) f[1], (LocalDate) f[2], (Long) f[3],
                (Long) f[4], (Long) f[5], ((BigDecimal) f[6]).doubleValue(), (Long) f[7],
                (String) f[8], (Long) f[9], (Long) f[10]);
    }

    @Transactional(readOnly = true)
    public List<CalculoKardex.Mov> periodo(LocalDate desde, LocalDate hasta) {
        List<CalculoKardex.Mov> r = new ArrayList<>();
        for (Object[] f : movimientos.proyeccion(desde, hasta)) r.add(mov(f));
        return r;
    }

    /**
     * Movimientos anteriores a una fecha, ya agrupados por (producto, origen,
     * destino). Sólo sirven para saldos: tipo, fecha y certificado no son reales.
     */
    @Transactional(readOnly = true)
    public List<CalculoKardex.Mov> anteriores(LocalDate antes) {
        List<CalculoKardex.Mov> r = new ArrayList<>();
        long i = 0;
        for (Object[] f : movimientos.acumuladoAntes(antes)) {
            r.add(new CalculoKardex.Mov(--i, TipoMovimiento.TR, antes.minusDays(1), (Long) f[0], (Long) f[1],
                    (Long) f[2], ((BigDecimal) f[3]).doubleValue(), null, null, null, null));
        }
        return r;
    }

    @Transactional(readOnly = true)
    public List<CalculoKardex.Mov> deCertificados(Collection<Long> ids) {
        List<CalculoKardex.Mov> r = new ArrayList<>();
        List<Long> todos = new ArrayList<>(ids);
        for (int i = 0; i < todos.size(); i += 1000) {
            for (Object[] f : movimientos.proyeccionCertificados(todos.subList(i, Math.min(i + 1000, todos.size())))) {
                r.add(mov(f));
            }
        }
        return r;
    }
}
