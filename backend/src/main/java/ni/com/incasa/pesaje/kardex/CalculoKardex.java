package ni.com.incasa.pesaje.kardex;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Cálculos del KARDEX, sin base de datos: reciben movimientos vigentes y
 * devuelven las cifras de las hojas del Excel, ya corregidas.
 *
 * Reglas (docs/analisis-kardex-incasa.md §4):
 *  · Existencia de una bodega = Σ kg con destino = bodega − Σ kg con origen = bodega.
 *    Se calcula SIEMPRE por acumulación: el saldo inicial de un periodo es la
 *    existencia al día anterior a «desde», no sólo las filas «I» (TRE!D8).
 *  · La producción por turno incluye la columna «sin turno»: en el Excel
 *    (TRE!E8, GAL!E8) esas entradas se perdían y daban saldos negativos.
 *  · Diferencia por planta (DIF SEM / DIF PT):
 *      real = recepción − devolución − desperdicio ; diferencia = informada − real.
 *  · Consumo por aplicar (CONS): (salidas − devoluciones) − aplicado en contabilidad.
 *  · Capa de zinc (CP ZN): producción galvanizada − (recibido − devuelto).
 *
 * Todo es puro y determinista para poder comprobarlo contra el Excel real.
 */
public final class CalculoKardex {

    private CalculoKardex() { }

    /** Proyección mínima de un movimiento vigente. */
    public record Mov(long id, TipoMovimiento tipo, LocalDate fecha, long productoId,
                      Long origenId, Long destinoId, double kg, Long certificadoId,
                      String turno, Long maquinaId, Long produccionId) { }

    /** Clave (producto, área). */
    public record Lugar(long productoId, long areaId) { }

    /* ======================================================================
     *  Existencias
     * ====================================================================*/

    /** Existencias por (producto, área) con los movimientos dados (ya filtrados por fecha). */
    public static Map<Lugar, Double> existencias(Collection<Mov> movs, Set<Long> bodegas) {
        Map<Lugar, Double> r = new HashMap<>();
        for (Mov m : movs) {
            if (m.destinoId() != null && bodegas.contains(m.destinoId())) {
                r.merge(new Lugar(m.productoId(), m.destinoId()), m.kg(), Double::sum);
            }
            if (m.origenId() != null && bodegas.contains(m.origenId())) {
                r.merge(new Lugar(m.productoId(), m.origenId()), -m.kg(), Double::sum);
            }
        }
        r.replaceAll((k, v) -> redondear(v));
        return r;
    }

    /* ======================================================================
     *  Kardex de una bodega (hojas ALA, TRE, GAL, ROL-REC, CLA-GRA…)
     * ====================================================================*/

    public static final String SIN_TURNO = "—";

    public static final class FilaKardex {
        public final long productoId;
        public double saldoInicial;
        public double inicialPeriodo;                         // filas I con fecha en el periodo
        public final Map<String, Double> produccion = new TreeMap<>();      // E por turno
        public final Map<Long, Double> devoluciones = new HashMap<>();      // D por planta que devuelve
        public double terminados;                              // T hacia la bodega
        public double desperdicios;                            // DES hacia la bodega
        public double trasladosEntrada;
        public double ajustesEntrada;
        public final Map<Long, Double> salidas = new HashMap<>();           // S por destino
        public double trasladosSalida;
        public double ajustesSalida;
        public double otrasSalidas;
        public int movimientos;

        FilaKardex(long productoId) { this.productoId = productoId; }

        public double totalProduccion()   { return suma(produccion.values()); }
        public double totalDevoluciones() { return suma(devoluciones.values()); }
        public double totalSalidas()      { return suma(salidas.values()) + trasladosSalida + ajustesSalida + otrasSalidas; }
        public double totalEntradas() {
            return inicialPeriodo + totalProduccion() + totalDevoluciones() + terminados + desperdicios
                    + trasladosEntrada + ajustesEntrada;
        }
        public double saldoFinal() { return redondear(saldoInicial + totalEntradas() - totalSalidas()); }
    }

    /**
     * @param anteriores movimientos vigentes con fecha &lt; desde (para el saldo inicial)
     * @param periodo    movimientos vigentes con desde ≤ fecha ≤ hasta
     * @param bodegaId   bodega cuyo kardex se calcula (SEM, DES, PT…)
     */
    public static Map<Long, FilaKardex> kardexBodega(Collection<Mov> anteriores, Collection<Mov> periodo, long bodegaId) {
        Map<Long, FilaKardex> filas = new LinkedHashMap<>();
        Function<Long, FilaKardex> fila = id -> filas.computeIfAbsent(id, FilaKardex::new);

        for (Mov m : anteriores) {
            boolean entra = eq(m.destinoId(), bodegaId);
            boolean sale = eq(m.origenId(), bodegaId);
            if (entra) fila.apply(m.productoId()).saldoInicial += m.kg();
            if (sale) fila.apply(m.productoId()).saldoInicial -= m.kg();
        }
        for (Mov m : periodo) {
            boolean entra = eq(m.destinoId(), bodegaId);
            boolean sale = eq(m.origenId(), bodegaId);
            if (!entra && !sale) continue;
            FilaKardex f = fila.apply(m.productoId());
            f.movimientos++;
            if (entra) {
                switch (m.tipo()) {
                    case I -> f.inicialPeriodo += m.kg();
                    case E -> f.produccion.merge(m.turno() == null ? SIN_TURNO : m.turno(), m.kg(), Double::sum);
                    case D -> f.devoluciones.merge(m.origenId() == null ? 0L : m.origenId(), m.kg(), Double::sum);
                    case T -> f.terminados += m.kg();
                    case DES -> f.desperdicios += m.kg();
                    case TR -> f.trasladosEntrada += m.kg();
                    case AJ -> f.ajustesEntrada += m.kg();
                    case S -> f.trasladosEntrada += m.kg();   // salida de otra bodega hacia ésta
                }
            }
            if (sale) {
                switch (m.tipo()) {
                    case S -> f.salidas.merge(m.destinoId() == null ? 0L : m.destinoId(), m.kg(), Double::sum);
                    case TR -> f.trasladosSalida += m.kg();
                    case AJ -> f.ajustesSalida += m.kg();
                    default -> f.otrasSalidas += m.kg();
                }
            }
        }
        filas.values().forEach(f -> f.saldoInicial = redondear(f.saldoInicial));
        return filas;
    }

    /* ======================================================================
     *  Diferencias por planta (DIF SEM y DIF PT)
     * ====================================================================*/

    public record DiferenciaPlanta(long plantaId, double recepcion, double devolucion, double desperdicio,
                                   double real, double informadaSemielaborado, double informadaTerminado,
                                   double informada, double diferencia, Double mermaPct,
                                   LocalDate ultimaRecepcion, LocalDate ultimaInformada) {
        public String estado() {
            if (Math.abs(diferencia) < 0.005) return "SIN DIFERENCIA";
            return diferencia > 0 ? "A FAVOR" : "EN CONTRA";
        }
        /** La planta informó producción sólo hasta antes de su última recepción: la diferencia no es definitiva. */
        public boolean informePendiente() {
            return ultimaRecepcion != null && (ultimaInformada == null || ultimaInformada.isBefore(ultimaRecepcion));
        }
    }

    public static DiferenciaPlanta diferenciaPlanta(Collection<Mov> periodo, long plantaId) {
        return diferenciaPlanta(periodo, plantaId, id -> id);
    }

    /**
     * @param grupo planta física de cada centro: una familia codificada aparte
     *              (ALR, ALG) suma en la planta donde se procesa (REC, ROL).
     */
    public static DiferenciaPlanta diferenciaPlanta(Collection<Mov> periodo, long plantaId, Function<Long, Long> grupo) {
        double recepcion = 0, devolucion = 0, desperdicio = 0, semi = 0, term = 0;
        LocalDate ultRec = null, ultInf = null;
        for (Mov m : periodo) {
            Long destino = m.destinoId() == null ? null : grupo.apply(m.destinoId());
            Long origen = m.origenId() == null ? null : grupo.apply(m.origenId());
            if (eq(destino, plantaId) && (m.tipo() == TipoMovimiento.S || m.tipo() == TipoMovimiento.TR)) {
                recepcion += m.kg();
                ultRec = max(ultRec, m.fecha());
            }
            if (!eq(origen, plantaId)) continue;
            switch (m.tipo()) {
                case D -> devolucion += m.kg();
                case DES -> desperdicio += m.kg();
                case E -> { semi += m.kg(); ultInf = max(ultInf, m.fecha()); }
                case T -> { term += m.kg(); ultInf = max(ultInf, m.fecha()); }
                default -> { }
            }
        }
        double real = recepcion - devolucion - desperdicio;
        double informada = semi + term;
        Double merma = real > 0 ? redondear(desperdicio / (recepcion - devolucion) * 100) : null;
        return new DiferenciaPlanta(plantaId, redondear(recepcion), redondear(devolucion), redondear(desperdicio),
                redondear(real), redondear(semi), redondear(term), redondear(informada),
                redondear(informada - real), merma, ultRec, ultInf);
    }

    /* ======================================================================
     *  Consumo por planta y producto (CONS: salidas − devoluciones)
     * ====================================================================*/

    public record Consumo(long productoId, double salidas, double devoluciones) {
        public double neto() { return redondear(salidas - devoluciones); }
    }

    public static Map<Long, Consumo> consumoPlanta(Collection<Mov> periodo, long plantaId) {
        Map<Long, double[]> a = new HashMap<>();
        for (Mov m : periodo) {
            if (m.tipo() == TipoMovimiento.S && eq(m.destinoId(), plantaId)) {
                a.computeIfAbsent(m.productoId(), k -> new double[2])[0] += m.kg();
            } else if (m.tipo() == TipoMovimiento.D && eq(m.origenId(), plantaId)) {
                a.computeIfAbsent(m.productoId(), k -> new double[2])[1] += m.kg();
            }
        }
        Map<Long, Consumo> r = new HashMap<>();
        a.forEach((id, v) -> r.put(id, new Consumo(id, redondear(v[0]), redondear(v[1]))));
        return r;
    }

    /* ======================================================================
     *  Producción por planta, turno y máquina (Prod. Mes, rendimiento)
     * ====================================================================*/

    public record Produccion(long plantaId, String turno, Long maquinaId, double kg, int registros) { }

    public static List<Produccion> produccion(Collection<Mov> periodo) {
        Map<String, double[]> a = new LinkedHashMap<>();
        Map<String, Object[]> claves = new HashMap<>();
        for (Mov m : periodo) {
            if ((m.tipo() != TipoMovimiento.E && m.tipo() != TipoMovimiento.T) || m.origenId() == null) continue;
            String t = m.turno() == null ? SIN_TURNO : m.turno();
            String k = m.origenId() + "|" + t + "|" + m.maquinaId();
            claves.putIfAbsent(k, new Object[]{m.origenId(), t, m.maquinaId()});
            double[] v = a.computeIfAbsent(k, x -> new double[2]);
            v[0] += m.kg();
            v[1]++;
        }
        List<Produccion> r = new ArrayList<>();
        a.forEach((k, v) -> {
            Object[] c = claves.get(k);
            r.add(new Produccion((Long) c[0], (String) c[1], (Long) c[2], redondear(v[0]), (int) v[1]));
        });
        r.sort(Comparator.comparing(Produccion::plantaId).thenComparing(Produccion::turno));
        return r;
    }

    /* ======================================================================
     *  Capa de zinc (CP ZN)
     * ====================================================================*/

    public record Zinc(String calibre, double recibido, double devuelto, double disponible,
                       double producido, double capaReal, Double kgPorTonelada, double capaTeorica,
                       double realMenosTeorica) { }

    /**
     * @param calibreDe calibre de cada producto (para agrupar como CP ZN, que
     *                  emparejaba trefilado y galvanizado del mismo calibre)
     */
    public static List<Zinc> zinc(Collection<Mov> periodo, long galvanizadoId, Function<Long, String> calibreDe,
                                  double teoricoKgPorTonelada) {
        Map<String, double[]> a = new TreeMap<>(Comparator.comparingDouble(CalculoKardex::numero)
                .thenComparing(Comparator.naturalOrder()));
        for (Mov m : periodo) {
            String cal = calibreDe.apply(m.productoId());
            if (cal == null) cal = "Sin calibre";
            if (m.tipo() == TipoMovimiento.S && eq(m.destinoId(), galvanizadoId)) {
                a.computeIfAbsent(cal, k -> new double[3])[0] += m.kg();
            } else if (m.tipo() == TipoMovimiento.D && eq(m.origenId(), galvanizadoId)) {
                a.computeIfAbsent(cal, k -> new double[3])[1] += m.kg();
            } else if (m.tipo() == TipoMovimiento.E && eq(m.origenId(), galvanizadoId)) {
                a.computeIfAbsent(cal, k -> new double[3])[2] += m.kg();
            }
        }
        List<Zinc> r = new ArrayList<>();
        a.forEach((cal, v) -> {
            double disp = v[0] - v[1];
            double capa = v[2] - disp;
            double teo = v[2] / 1000 * teoricoKgPorTonelada;
            r.add(new Zinc(cal, redondear(v[0]), redondear(v[1]), redondear(disp), redondear(v[2]),
                    redondear(capa), v[2] > 0 ? redondear(capa / (v[2] / 1000)) : null,
                    redondear(teo), redondear(capa - teo)));
        });
        return r;
    }

    /* ======================================================================
     *  Certificados: ubicación y control de pares (Movimientos!Q, R, S)
     * ====================================================================*/

    /** Último movimiento vigente de un certificado: decide dónde está la bobina. */
    public static Mov ultimo(Collection<Mov> movsDelCertificado) {
        return movsDelCertificado.stream()
                .max(Comparator.comparing(Mov::fecha).thenComparingLong(Mov::id))
                .orElse(null);
    }

    public record ControlCertificado(long certificadoId, int movimientos, double kgEntrada, double kgSalida,
                                     double diferenciaKg, boolean productoDistinto, boolean salidaAntesDeEntrada,
                                     boolean abierto) {
        public boolean conObservacion() {
            return Math.abs(diferenciaKg) > 0.005 || productoDistinto || salidaAntesDeEntrada || movimientos > 2;
        }
    }

    /**
     * Control del KARDEX por certificado: un par entrada/salida debe tener
     * el mismo peso (Dif = 0) y el mismo producto (Num = 0), y la salida no
     * puede ser anterior a la entrada.
     */
    public static List<ControlCertificado> controlCertificados(Collection<Mov> movs) {
        Map<Long, List<Mov>> por = new HashMap<>();
        for (Mov m : movs) if (m.certificadoId() != null) por.computeIfAbsent(m.certificadoId(), k -> new ArrayList<>()).add(m);
        List<ControlCertificado> r = new ArrayList<>();
        por.forEach((id, lista) -> {
            double ent = 0, sal = 0;
            LocalDate primeraEntrada = null, primeraSalida = null;
            long producto = lista.get(0).productoId();
            boolean distinto = false;
            for (Mov m : lista) {
                if (m.productoId() != producto) distinto = true;
                switch (m.tipo()) {
                    case I, E, D -> { ent += m.kg(); primeraEntrada = min(primeraEntrada, m.fecha()); }
                    case S -> { sal += m.kg(); primeraSalida = min(primeraSalida, m.fecha()); }
                    default -> { }
                }
            }
            boolean antes = primeraEntrada != null && primeraSalida != null && primeraSalida.isBefore(primeraEntrada);
            double dif = sal > 0 && ent > 0 ? redondear(sal - ent) : 0;
            r.add(new ControlCertificado(id, lista.size(), redondear(ent), redondear(sal), dif, distinto, antes, sal == 0));
        });
        r.sort(Comparator.comparingLong(ControlCertificado::certificadoId));
        return r;
    }

    /* ======================================================================
     *  Utilidades
     * ====================================================================*/

    public static double redondear(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static double suma(Collection<Double> v) {
        double s = 0;
        for (Double d : v) s += d;
        return s;
    }

    private static boolean eq(Long a, long b) { return a != null && a == b; }

    private static LocalDate max(LocalDate a, LocalDate b) { return a == null || b.isAfter(a) ? b : a; }

    private static LocalDate min(LocalDate a, LocalDate b) { return a == null || b.isBefore(a) ? b : a; }

    private static double numero(String s) {
        try { return Double.parseDouble(s); } catch (RuntimeException e) { return Double.MAX_VALUE; }
    }
}
