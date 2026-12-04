package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.comun.Texto;
import ni.com.incasa.pesaje.kardex.KardexDtos.PeriodoDto;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Periodos mensuales del KARDEX.
 *
 * Cerrar un mes:
 *   1. guarda la foto del inventario final por producto y bodega (lo que el
 *      Excel llamaba Trans «F»), con los certificados abiertos;
 *   2. bloquea registrar o anular movimientos con fecha dentro del mes.
 *
 * El saldo inicial del mes siguiente NO se copia como filas «I»: se obtiene
 * por acumulación, así que no puede quedar desfasado del libro.
 */
@Service
public class PeriodoServicio {

    private final PeriodoRepositorio periodos;
    private final SaldoPeriodoRepositorio saldos;
    private final MovimientoRepositorio movimientos;
    private final CatalogoKardexServicio catalogo;
    private final Auditor auditor;

    /** Meses cerrados, en memoria: se consulta en cada movimiento. */
    static final LocalDate INICIO = LocalDate.of(1900, 1, 1);

    private final Set<YearMonth> cerrados = ConcurrentHashMap.newKeySet();
    private volatile boolean cargado;

    public PeriodoServicio(PeriodoRepositorio periodos, SaldoPeriodoRepositorio saldos, MovimientoRepositorio movimientos,
                           CatalogoKardexServicio catalogo, Auditor auditor) {
        this.periodos = periodos;
        this.saldos = saldos;
        this.movimientos = movimientos;
        this.catalogo = catalogo;
        this.auditor = auditor;
    }

    private void cargar() {
        if (cargado) return;
        synchronized (this) {
            if (cargado) return;
            cerrados.clear();
            periodos.cerrados().forEach(p -> cerrados.add(p.mes()));
            cargado = true;
        }
    }

    /**
     * Cambia la memoria de meses cerrados sólo cuando la transacción se
     * confirma: si el cierre falla y se revierte, el mes no queda «cerrado»
     * en memoria mientras sigue abierto en la base.
     */
    private void alConfirmar(Runnable accion) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { accion.run(); }
            });
        } else {
            accion.run();
        }
    }

    /** Olvida la memoria de meses cerrados (p. ej. tras «Empezar de cero»): se relee de la base. */
    public void olvidar() {
        alConfirmar(() -> cargado = false);
    }

    public boolean cerrado(LocalDate fecha) {
        cargar();
        return cerrados.contains(YearMonth.from(fecha));
    }

    /** Falla si la fecha cae en un periodo cerrado. */
    public void exigirAbierto(LocalDate fecha) {
        if (fecha != null && cerrado(fecha)) {
            throw new ApiExcepcion(HttpStatus.CONFLICT, "PERIODO_CERRADO",
                    "El periodo " + nombre(YearMonth.from(fecha)) + " está cerrado: no admite movimientos. "
                    + "Un responsable de inventario puede reabrirlo.");
        }
    }

    @Transactional(readOnly = true)
    public List<PeriodoDto> listar() {
        List<PeriodoDto> r = new ArrayList<>();
        Map<YearMonth, Periodo> existentes = new HashMap<>();
        periodos.todos().forEach(p -> existentes.put(p.mes(), p));
        // También se listan los meses con movimientos que aún no tienen registro de periodo.
        List<Object[]> rango = movimientos.rangoFechas();
        if (!rango.isEmpty() && rango.get(0)[0] != null) {
            YearMonth ini = YearMonth.from((LocalDate) rango.get(0)[0]);
            YearMonth fin = YearMonth.from((LocalDate) rango.get(0)[1]);
            for (YearMonth m = ini; !m.isAfter(fin); m = m.plusMonths(1)) existentes.putIfAbsent(m, null);
        }
        existentes.entrySet().stream()
                .sorted(Map.Entry.<YearMonth, Periodo>comparingByKey().reversed())
                .forEach(e -> {
                    YearMonth m = e.getKey();
                    Periodo p = e.getValue();
                    long n = movimientos.contarEnRango(m.atDay(1), m.atEndOfMonth());
                    double kg = p == null || !p.cerrado() ? 0
                            : saldos.findByPeriodoId(p.getId()).stream().mapToDouble(s -> s.getKg().doubleValue()).sum();
                    r.add(new PeriodoDto(p == null ? null : p.getId(), m.getYear(), m.getMonthValue(),
                            p == null ? Periodo.ABIERTO : p.getEstado(), p == null ? null : p.getCerradoPor(),
                            p == null ? null : p.getCerradoEn(), p == null ? null : p.getObservaciones(), n,
                            CalculoKardex.redondear(kg)));
                });
        return r;
    }

    @Transactional
    public PeriodoDto cerrar(SesionActual s, int anio, int mes, String observaciones) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        YearMonth ym = valido(anio, mes);
        // No se cierra un mes si el anterior con movimientos sigue abierto: el saldo final saldría a medias.
        Periodo p = periodos.findByAnioAndMes(anio, mes).orElseGet(() -> periodos.save(new Periodo(ym)));
        if (p.cerrado()) throw new ApiExcepcion(HttpStatus.CONFLICT, "PERIODO_CERRADO", "El periodo ya está cerrado");
        List<Object[]> rango = movimientos.rangoFechas();
        if (!rango.isEmpty() && rango.get(0)[0] != null) {
            cargar();
            for (YearMonth m = YearMonth.from((LocalDate) rango.get(0)[0]); m.isBefore(ym); m = m.plusMonths(1)) {
                if (!cerrados.contains(m) && movimientos.contarEnRango(m.atDay(1), m.atEndOfMonth()) > 0) {
                    throw new ApiExcepcion(HttpStatus.CONFLICT, "PERIODO_ANTERIOR_ABIERTO",
                            "Cierra primero " + nombre(m) + ": tiene movimientos y sigue abierto, "
                            + "así que el inventario final de " + nombre(ym) + " saldría a medias");
                }
            }
        }

        // Foto del inventario final: existencias por producto y bodega al último día del mes.
        CatalogoKardexServicio.Vista v = catalogo.vista();
        Map<CalculoKardex.Lugar, Double> exist = new HashMap<>();
        for (Object[] f : movimientos.acumuladoAntes(ym.atEndOfMonth().plusDays(1))) {
            long prod = (Long) f[0];
            Long o = (Long) f[1], d = (Long) f[2];
            double kg = ((BigDecimal) f[3]).doubleValue();
            if (d != null && v.esBodega(d)) exist.merge(new CalculoKardex.Lugar(prod, d), kg, Double::sum);
            if (o != null && v.esBodega(o)) exist.merge(new CalculoKardex.Lugar(prod, o), -kg, Double::sum);
        }
        // Certificados abiertos al cierre: el último movimiento de cada bobina hasta fin de mes deja la bobina en bodega.
        Map<Long, CalculoKardex.Mov> ultimo = new HashMap<>();
        for (Object[] f : movimientos.proyeccion(INICIO, ym.atEndOfMonth())) {
            CalculoKardex.Mov m = KardexConsultas.mov(f);
            if (m.certificadoId() == null) continue;
            ultimo.merge(m.certificadoId(), m, (a, b) ->
                    b.fecha().isAfter(a.fecha()) || (b.fecha().equals(a.fecha()) && b.id() > a.id()) ? b : a);
        }
        Map<CalculoKardex.Lugar, Integer> certs = new HashMap<>();
        ultimo.values().forEach(m -> {
            if (m.destinoId() != null && v.esBodega(m.destinoId())) {
                certs.merge(new CalculoKardex.Lugar(m.productoId(), m.destinoId()), 1, Integer::sum);
            }
        });

        saldos.borrarDe(p.getId());
        exist.forEach((l, kg) -> {
            double r = CalculoKardex.redondear(kg);
            if (Math.abs(r) < 0.005) return;
            saldos.save(new SaldoPeriodo(p.getId(), l.productoId(), l.areaId(),
                    BigDecimal.valueOf(r).setScale(2, RoundingMode.HALF_UP), certs.getOrDefault(l, 0)));
        });
        p.cerrar(s.usuario(), Texto.opcional(observaciones));
        alConfirmar(() -> cerrados.add(ym));
        auditor.anotar(s.usuario(), "CIERRE_PERIODO", "periodo", p.getId(), nombre(ym));
        return listar().stream().filter(x -> x.anio() == anio && x.mes() == mes).findFirst().orElseThrow();
    }

    @Transactional
    public PeriodoDto reabrir(SesionActual s, int anio, int mes, String motivo) {
        s.exigir(Permiso.GESTIONAR_INVENTARIO);
        YearMonth ym = valido(anio, mes);
        Periodo p = periodos.findByAnioAndMes(anio, mes)
                .orElseThrow(() -> ApiExcepcion.noEncontrado("El periodo " + nombre(ym)));
        if (!p.cerrado()) throw new ApiExcepcion(HttpStatus.CONFLICT, "PERIODO_ABIERTO", "El periodo ya está abierto");
        String m = Texto.obligatorio("observaciones", motivo, "Explica por qué se reabre el periodo");
        cargar();
        YearMonth posterior = cerrados.stream().filter(x -> x.isAfter(ym)).min(YearMonth::compareTo).orElse(null);
        if (posterior != null) {
            throw new ApiExcepcion(HttpStatus.CONFLICT, "PERIODO_POSTERIOR_CERRADO",
                    "Reabre primero " + nombre(posterior) + ": su inventario final depende de " + nombre(ym));
        }
        p.reabrir(m);
        alConfirmar(() -> cerrados.remove(ym));
        auditor.anotar(s.usuario(), "REAPERTURA_PERIODO", "periodo", p.getId(), nombre(ym) + " · " + m);
        return listar().stream().filter(x -> x.anio() == anio && x.mes() == mes).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<SaldoPeriodo> saldos(int anio, int mes) {
        return periodos.findByAnioAndMes(anio, mes).map(p -> saldos.findByPeriodoId(p.getId())).orElse(List.of());
    }

    private static YearMonth valido(int anio, int mes) {
        if (mes < 1 || mes > 12 || anio < 2000 || anio > 2100) throw ApiExcepcion.validacion("mes", "Periodo inválido");
        return YearMonth.of(anio, mes);
    }

    static String nombre(YearMonth m) {
        String[] meses = {"enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
                "septiembre", "octubre", "noviembre", "diciembre"};
        return meses[m.getMonthValue() - 1] + " " + m.getYear();
    }
}
