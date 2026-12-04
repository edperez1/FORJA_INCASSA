package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.ClaseCentro;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Planta;
import ni.com.incasa.pesaje.kardex.CalculoKardex.FilaKardex;
import ni.com.incasa.pesaje.kardex.CalculoKardex.Mov;
import ni.com.incasa.pesaje.kardex.KardexDtos.Balance;
import ni.com.incasa.pesaje.kardex.KardexDtos.BalanceDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.Columna;
import ni.com.incasa.pesaje.kardex.KardexDtos.ConsumoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.Consumos;
import ni.com.incasa.pesaje.kardex.KardexDtos.ControlCertificadoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ControlCertificados;
import ni.com.incasa.pesaje.kardex.KardexDtos.DiferenciaDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.Diferencias;
import ni.com.incasa.pesaje.kardex.KardexDtos.ExistenciaDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.Existencias;
import ni.com.incasa.pesaje.kardex.KardexDtos.FilaKardexDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.KardexBodega;
import ni.com.incasa.pesaje.kardex.KardexDtos.KardexProducto;
import ni.com.incasa.pesaje.kardex.KardexDtos.LineaKardexProducto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ProduccionDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ProduccionMes;
import ni.com.incasa.pesaje.kardex.KardexDtos.ProductoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.ZincDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static ni.com.incasa.pesaje.kardex.CalculoKardex.redondear;

/**
 * Reportes y consultas equivalentes a las hojas del KARDEX, calculados sobre
 * el libro de movimientos (nunca sobre cifras tecleadas):
 *
 *   existencias ............ ALA/TRE/GAL «Saldo final», certificados abiertos
 *   kardexBodega ........... hojas ALA, TRE, GAL, ROL-REC, CLA-GRA, PUA-MAL, VAR-MES, DES, SEG
 *   kardexProducto ......... detalle cronológico con saldo corrido
 *   diferencias ............ DIF SEM y DIF PT
 *   consumos ............... CONS / CONSTT (aplicado y por aplicar)
 *   produccion ............. Prod. Mes, por turno y máquina
 *   zinc ................... CP ZN
 *   balance ................ Bal. Mat. (la hoja original está dañada: se rehace por bodega)
 *   controlCertificados .... Movimientos!Q:S (Repite, Dif., Num)
 */
@Service
public class ReporteKardexServicio {

    private final KardexConsultas consultas;
    private final CatalogoKardexServicio catalogo;
    private final MovimientoRepositorio movimientos;
    private final CertificadoRepositorio certificados;
    private final ConsumoContableRepositorio contable;

    public ReporteKardexServicio(KardexConsultas consultas, CatalogoKardexServicio catalogo,
                                 MovimientoRepositorio movimientos, CertificadoRepositorio certificados,
                                 ConsumoContableRepositorio contable) {
        this.consultas = consultas;
        this.catalogo = catalogo;
        this.movimientos = movimientos;
        this.certificados = certificados;
        this.contable = contable;
    }

    static LocalDate hoy() { return LocalDate.now(Planta.ZONA); }

    private static void exigirRango(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) throw ApiExcepcion.validacion("desde", "Indica el rango de fechas");
        if (hasta.isBefore(desde)) throw ApiExcepcion.validacion("hasta", "La fecha final es anterior a la inicial");
        if (desde.plusYears(3).isBefore(hasta)) throw ApiExcepcion.validacion("hasta", "El rango no puede pasar de tres años");
    }

    /* ====================================================================
     *  Existencias (por producto y bodega, con certificados abiertos)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public Existencias existencias(LocalDate fecha, Long bodegaId, Long familiaId, String tipoProducto) {
        LocalDate corte = fecha == null ? hoy() : fecha;
        CatalogoKardexServicio.Vista v = catalogo.vista();
        List<Mov> todos = consultas.periodo(PeriodoServicio.INICIO, corte);
        Map<CalculoKardex.Lugar, Double> exist = CalculoKardex.existencias(todos, v.bodegas());

        // Bobina por bobina: el último movimiento hasta el corte decide dónde está.
        Map<Long, Mov> ultimo = new HashMap<>();
        for (Mov m : todos) {
            if (m.certificadoId() == null) continue;
            ultimo.merge(m.certificadoId(), m, (a, b) ->
                    b.fecha().isAfter(a.fecha()) || (b.fecha().equals(a.fecha()) && b.id() > a.id()) ? b : a);
        }
        Map<CalculoKardex.Lugar, double[]> certs = new HashMap<>();
        Map<Long, Double> pesoCert = new HashMap<>();
        for (Mov m : todos) if (m.certificadoId() != null && m.tipo().creaCertificado()) pesoCert.merge(m.certificadoId(), m.kg(), (a, b) -> b);
        for (Mov m : ultimo.values()) {
            if (m.destinoId() == null || !v.esBodega(m.destinoId())) continue;
            double[] c = certs.computeIfAbsent(new CalculoKardex.Lugar(m.productoId(), m.destinoId()), k -> new double[2]);
            c[0]++;
            c[1] += m.kg();
        }

        List<ExistenciaDto> filas = new ArrayList<>();
        double total = 0;
        int totalCert = 0;
        for (var e : exist.entrySet()) {
            double kg = e.getValue();
            double[] c = certs.getOrDefault(e.getKey(), new double[2]);
            if (Math.abs(kg) < 0.005 && c[0] == 0) continue;
            if (bodegaId != null && e.getKey().areaId() != bodegaId) continue;
            Producto p = v.productos().get(e.getKey().productoId());
            if (p == null) continue;
            if (familiaId != null && (p.getFamilia() == null || !familiaId.equals(p.getFamilia().getId()))) continue;
            if (tipoProducto != null && !tipoProducto.isBlank() && !tipoProducto.equals(p.getTipoProducto())) continue;
            Double unidades = p.getKgPorUnidad() == null ? null : redondear(kg / p.getKgPorUnidad().doubleValue());
            filas.add(new ExistenciaDto(p.getId(), p.getNombre(), p.getCodigoContable(), p.getIdKardex(),
                    p.getFamilia() == null ? null : p.getFamilia().getAbreviatura(), p.getTipoProducto(),
                    e.getKey().areaId(), v.etiqueta(e.getKey().areaId()), redondear(kg), (int) c[0],
                    redondear(c[1]), redondear(kg - c[1]), p.getUnidad() == null ? null : p.getUnidad().getCodigo(),
                    unidades));
            total += kg;
            totalCert += (int) c[0];
        }
        filas.sort(Comparator.comparing(ExistenciaDto::area, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ExistenciaDto::codigoContable, Comparator.nullsLast(Comparator.naturalOrder())));
        return new Existencias(corte, filas, redondear(total), totalCert);
    }

    /* ====================================================================
     *  Kardex de bodega (equivalente a TRE, GAL, ALA…)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public KardexBodega kardexBodega(Long bodegaId, LocalDate desde, LocalDate hasta, Long familiaId, boolean todos) {
        return kardexBodega(bodegaId, desde, hasta, familiaId, todos, null);
    }

    /** `seccion` = hoja del Excel (ALA, TRE, GAL, DES): sólo los productos que esa hoja lleva. */
    @Transactional(readOnly = true)
    public KardexBodega kardexBodega(Long bodegaId, LocalDate desde, LocalDate hasta, Long familiaId, boolean todos,
                                     String seccion) {
        exigirRango(desde, hasta);
        Set<String> deLaHoja = seccion == null || seccion.isBlank() ? null : SeccionesKardex.codigos(seccion);
        if (seccion != null && !seccion.isBlank() && deLaHoja == null) {
            throw ApiExcepcion.validacion("seccion", "Sección desconocida: " + seccion);
        }
        CatalogoKardexServicio.Vista v = catalogo.vista();
        long bodega = bodegaId != null ? bodegaId : v.sem();
        if (!v.areas().containsKey(bodega)) throw ApiExcepcion.validacion("bodegaId", "La bodega no existe");

        Map<Long, FilaKardex> filas = CalculoKardex.kardexBodega(consultas.anteriores(desde), consultas.periodo(desde, hasta), bodega);

        Set<String> turnos = new TreeSet<>();
        Set<Long> devs = new HashSet<>();
        Set<Long> sals = new HashSet<>();
        List<FilaKardex> elegidas = new ArrayList<>();
        for (FilaKardex f : filas.values()) {
            Producto p = v.productos().get(f.productoId);
            if (p == null) continue;
            if (familiaId != null && (p.getFamilia() == null || !familiaId.equals(p.getFamilia().getId()))) continue;
            if (deLaHoja != null && !deLaHoja.contains(String.valueOf(p.getCodigoContable()))) continue;
            if (!todos && f.movimientos == 0 && Math.abs(f.saldoInicial) < 0.005) continue;
            elegidas.add(f);
            turnos.addAll(f.produccion.keySet());
            devs.addAll(f.devoluciones.keySet());
            sals.addAll(f.salidas.keySet());
        }
        List<Columna> colTurnos = turnos.stream().map(t -> new Columna(t, CalculoKardex.SIN_TURNO.equals(t) ? "Sin turno" : "Turno " + t)).toList();
        List<Columna> colDev = columnas(devs, v);
        List<Columna> colSal = columnas(sals, v);

        List<FilaKardexDto> dtos = new ArrayList<>();
        FilaAcumulada total = new FilaAcumulada();
        elegidas.sort(Comparator.comparing(f -> String.valueOf(v.productos().get(f.productoId).getCodigoContable())));
        for (FilaKardex f : elegidas) {
            Producto p = v.productos().get(f.productoId);
            FilaKardexDto d = dto(f, p);
            dtos.add(d);
            total.sumar(d);
        }
        return new KardexBodega(bodega, v.etiqueta(bodega), desde, hasta, colTurnos, colDev, colSal, dtos, total.dto());
    }

    /* ====================================================================
     *  Desperdicio por planta (hoja DES): lo que entró a la bodega DES,
     *  por producto y planta de origen.
     * ==================================================================*/

    public record FilaDesperdicio(Long productoId, String codigoContable, String producto,
                                  Map<String, Double> plantas, double total) { }

    public record Desperdicio(LocalDate desde, LocalDate hasta, List<Columna> plantas, List<FilaDesperdicio> filas,
                              Map<String, Double> totalPlantas, double total) { }

    @Transactional(readOnly = true)
    public Desperdicio desperdicio(LocalDate desde, LocalDate hasta) {
        exigirRango(desde, hasta);
        CatalogoKardexServicio.Vista v = catalogo.vista();
        Long des = v.areas().values().stream().filter(a -> "DES".equalsIgnoreCase(a.getAbreviatura()))
                .map(Area::getId).findFirst().orElse(null);
        Map<Long, Map<Long, Double>> porProducto = new HashMap<>();
        Set<Long> plantas = new HashSet<>();
        if (des != null) {
            for (Mov m : consultas.periodo(desde, hasta)) {
                if (m.destinoId() == null || !des.equals(m.destinoId())) continue;
                if (m.tipo() == TipoMovimiento.AJ) continue;
                long origen = m.origenId() == null ? 0L : m.origenId();
                plantas.add(origen);
                porProducto.computeIfAbsent(m.productoId(), k -> new HashMap<>()).merge(origen, m.kg(), Double::sum);
            }
        }
        List<Columna> cols = columnas(plantas, v);
        Map<String, Double> totalPlantas = new TreeMap<>();
        List<FilaDesperdicio> filas = new ArrayList<>();
        double total = 0;
        for (var e : porProducto.entrySet()) {
            Producto p = v.productos().get(e.getKey());
            if (p == null) continue;
            Map<String, Double> kg = new TreeMap<>();
            double t = 0;
            for (var x : e.getValue().entrySet()) {
                kg.put(String.valueOf(x.getKey()), redondear(x.getValue()));
                totalPlantas.merge(String.valueOf(x.getKey()), x.getValue(), Double::sum);
                t += x.getValue();
            }
            total += t;
            filas.add(new FilaDesperdicio(p.getId(), p.getCodigoContable(), p.getNombre(), kg, redondear(t)));
        }
        totalPlantas.replaceAll((k, x) -> redondear(x));
        filas.sort(Comparator.comparing(f -> String.valueOf(f.codigoContable())));
        return new Desperdicio(desde, hasta, cols, filas, totalPlantas, redondear(total));
    }

    private static List<Columna> columnas(Set<Long> ids, CatalogoKardexServicio.Vista v) {
        return ids.stream()
                .sorted(Comparator.comparing(id -> String.valueOf(v.areas().get(id) == null ? "" : v.areas().get(id).getCodigoContable())))
                .map(id -> {
                    Area a = v.areas().get(id);
                    return new Columna(String.valueOf(id), a == null ? "—" : a.getAbreviatura() == null ? a.getNombre() : a.getAbreviatura());
                }).toList();
    }

    private static FilaKardexDto dto(FilaKardex f, Producto p) {
        Map<String, Double> prod = new TreeMap<>();
        f.produccion.forEach((k, v) -> prod.put(k, redondear(v)));
        Map<String, Double> dev = new TreeMap<>();
        f.devoluciones.forEach((k, v) -> dev.put(String.valueOf(k), redondear(v)));
        Map<String, Double> sal = new TreeMap<>();
        f.salidas.forEach((k, v) -> sal.put(String.valueOf(k), redondear(v)));
        double otrasEnt = f.inicialPeriodo + f.terminados + f.desperdicios + f.trasladosEntrada + f.ajustesEntrada;
        double otrasSal = f.trasladosSalida + f.ajustesSalida + f.otrasSalidas;
        return new FilaKardexDto(p.getId(), p.getNombre(), p.getCodigoContable(), p.getIdKardex(),
                p.getFamilia() == null ? null : p.getFamilia().getAbreviatura(), redondear(f.saldoInicial), prod,
                redondear(f.totalProduccion()), dev, redondear(f.totalDevoluciones()), redondear(otrasEnt), sal,
                redondear(otrasSal), redondear(f.totalSalidas()), f.saldoFinal(), f.movimientos);
    }

    /** Suma de filas para la línea de total. */
    private static final class FilaAcumulada {
        double si, tp, td, oe, os, ts, sf;
        int n;
        final Map<String, Double> prod = new TreeMap<>(), dev = new TreeMap<>(), sal = new TreeMap<>();

        void sumar(FilaKardexDto d) {
            si += d.saldoInicial(); tp += d.totalProduccion(); td += d.totalDevoluciones();
            oe += d.otrasEntradas(); os += d.otrasSalidas(); ts += d.totalSalidas(); sf += d.saldoFinal();
            n += d.movimientos();
            d.produccion().forEach((k, v) -> prod.merge(k, v, Double::sum));
            d.devoluciones().forEach((k, v) -> dev.merge(k, v, Double::sum));
            d.salidas().forEach((k, v) -> sal.merge(k, v, Double::sum));
        }

        FilaKardexDto dto() {
            prod.replaceAll((k, v) -> redondear(v));
            dev.replaceAll((k, v) -> redondear(v));
            sal.replaceAll((k, v) -> redondear(v));
            return new FilaKardexDto(null, "Total", null, null, null, redondear(si), prod, redondear(tp), dev,
                    redondear(td), redondear(oe), sal, redondear(os), redondear(ts), redondear(sf), n);
        }
    }

    /* ====================================================================
     *  Kardex de un producto (detalle con saldo corrido)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public KardexProducto kardexProducto(Long productoId, Long bodegaId, LocalDate desde, LocalDate hasta) {
        exigirRango(desde, hasta);
        CatalogoKardexServicio.Vista v = catalogo.vista();
        Producto p = v.productos().get(productoId);
        if (p == null) throw ApiExcepcion.noEncontrado("El producto");
        long bodega = bodegaId != null ? bodegaId : v.sem();
        double saldo = 0;
        for (Mov m : consultas.anteriores(desde)) {
            if (m.productoId() != productoId) continue;
            if (m.destinoId() != null && m.destinoId() == bodega) saldo += m.kg();
            if (m.origenId() != null && m.origenId() == bodega) saldo -= m.kg();
        }
        double inicial = redondear(saldo), ent = 0, sal = 0;
        List<LineaKardexProducto> lineas = new ArrayList<>();
        for (Movimiento m : movimientos.deProductoEnArea(productoId, bodega, desde, hasta)) {
            boolean entra = m.getDestino() != null && m.getDestino().getId() == bodega;
            double kg = m.getPesoKg().doubleValue();
            double e = entra ? kg : 0, s = entra ? 0 : kg;
            saldo += e - s;
            ent += e;
            sal += s;
            lineas.add(new LineaKardexProducto(m.getId(), m.getFecha(), m.getTipo().name(), m.getTipo().nombre(),
                    m.getOrigen() == null ? null : m.getOrigen().etiqueta(),
                    m.getDestino() == null ? null : m.getDestino().etiqueta(),
                    m.getCertificado() == null ? null : m.getCertificado().getNumero(), m.getTurno(),
                    m.getMaquina() == null ? null : m.getMaquina().getCodigo(), redondear(e), redondear(s),
                    redondear(saldo), m.getDocumento()));
        }
        return new KardexProducto(ProductoDto.de(p), bodega, v.etiqueta(bodega), desde, hasta, inicial,
                redondear(ent), redondear(sal), redondear(saldo), lineas);
    }

    /* ====================================================================
     *  Diferencias por planta (DIF SEM, DIF PT)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public Diferencias diferencias(LocalDate desde, LocalDate hasta) {
        exigirRango(desde, hasta);
        CatalogoKardexServicio.Vista v = catalogo.vista();
        List<Mov> periodo = consultas.periodo(desde, hasta);
        java.util.function.Function<Long, Long> grupo = v::grupo;
        Set<Long> plantas = new HashSet<>();
        for (Mov m : periodo) {
            for (Long id : new Long[]{m.origenId(), m.destinoId()}) {
                Area a = id == null ? null : v.areas().get(id);
                if (a != null && a.claseCentro() == ClaseCentro.PLANTA) plantas.add(grupo.apply(id));
            }
        }
        List<DiferenciaDto> filas = new ArrayList<>();
        for (Long id : plantas) {
            CalculoKardex.DiferenciaPlanta d = CalculoKardex.diferenciaPlanta(periodo, id, grupo);
            if (d.recepcion() == 0 && d.informada() == 0 && d.desperdicio() == 0 && d.devolucion() == 0) continue;
            String tipoPlanta = d.informadaTerminado() > d.informadaSemielaborado() ? "TERMINADO" : "SEMIELABORADO";
            filas.add(dto(d, v.etiqueta(id), tipoPlanta));
        }
        filas.sort(Comparator.comparing(DiferenciaDto::grupo).reversed()
                .thenComparing(f -> String.valueOf(v.areas().get(f.plantaId()).getCodigoContable())));
        List<String> notas = new ArrayList<>();
        notas.add("Real = recepción − devolución − desperdicio. Diferencia = informada − real (negativa: «en contra»).");
        long pendientes = filas.stream().filter(DiferenciaDto::informePendiente).count();
        if (v.areas().values().stream().anyMatch(a -> a.getPlantaId() != null)) {
            notas.add("Las familias con planta física asignada (p. ej. ALR → REC, ALG → ROL) se suman en esa planta.");
        }
        if (pendientes > 0) {
            notas.add(pendientes + " planta(s) informaron producción sólo hasta antes de su última recepción: "
                    + "su diferencia incluye material aún en proceso o pendiente de informar, no es merma definitiva.");
        }
        return new Diferencias(desde, hasta, filas, total(filas, "SEMIELABORADO"), total(filas, "TERMINADO"), notas);
    }

    private static DiferenciaDto dto(CalculoKardex.DiferenciaPlanta d, String planta, String grupo) {
        return new DiferenciaDto(d.plantaId(), planta, grupo, d.recepcion(), d.devolucion(), d.desperdicio(), d.real(),
                d.informadaSemielaborado(), d.informadaTerminado(), d.informada(), d.diferencia(), d.mermaPct(),
                d.estado(), d.ultimaRecepcion(), d.ultimaInformada(), d.informePendiente());
    }

    private static DiferenciaDto total(List<DiferenciaDto> filas, String grupo) {
        double r = 0, dv = 0, de = 0, re = 0, s = 0, t = 0, i = 0, df = 0;
        for (DiferenciaDto f : filas) {
            if (!grupo.equals(f.grupo())) continue;
            r += f.recepcion(); dv += f.devolucion(); de += f.desperdicio(); re += f.real();
            s += f.informadaSemielaborado(); t += f.informadaTerminado(); i += f.informada(); df += f.diferencia();
        }
        String estado = Math.abs(df) < 0.005 ? "SIN DIFERENCIA" : df > 0 ? "A FAVOR" : "EN CONTRA";
        Double merma = (r - dv) > 0 ? redondear(de / (r - dv) * 100) : null;
        return new DiferenciaDto(null, "Total " + grupo.toLowerCase(), grupo, redondear(r), redondear(dv), redondear(de),
                redondear(re), redondear(s), redondear(t), redondear(i), redondear(df), merma, estado, null, null, false);
    }

    /* ====================================================================
     *  Consumo aplicado y por aplicar (CONS)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public Consumos consumos(int anio, int mes, Long plantaId) {
        YearMonth ym = YearMonth.of(anio, mes);
        CatalogoKardexServicio.Vista v = catalogo.vista();
        List<Mov> periodo = consultas.periodo(ym.atDay(1), ym.atEndOfMonth());
        Map<String, ConsumoContable> aplicado = new HashMap<>();
        for (ConsumoContable c : contable.delMes(anio, mes)) aplicado.put(c.getArea().getId() + "|" + c.getProducto().getId(), c);

        Set<Long> plantas = new HashSet<>();
        for (Mov m : periodo) {
            if (m.tipo() == TipoMovimiento.S && m.destinoId() != null) plantas.add(m.destinoId());
            if (m.tipo() == TipoMovimiento.D && m.origenId() != null) plantas.add(m.origenId());
        }
        aplicado.values().forEach(c -> plantas.add(c.getArea().getId()));
        if (plantaId != null) plantas.retainAll(Set.of(plantaId));

        List<ConsumoDto> filas = new ArrayList<>();
        double tn = 0, ta = 0, tp = 0;
        for (Long pl : plantas) {
            Map<Long, CalculoKardex.Consumo> cons = new HashMap<>(CalculoKardex.consumoPlanta(periodo, pl));
            aplicado.values().stream().filter(c -> c.getArea().getId().equals(pl))
                    .forEach(c -> cons.putIfAbsent(c.getProducto().getId(), new CalculoKardex.Consumo(c.getProducto().getId(), 0, 0)));
            for (CalculoKardex.Consumo c : cons.values()) {
                Producto p = v.productos().get(c.productoId());
                ConsumoContable ap = aplicado.get(pl + "|" + c.productoId());
                Double kgAp = ap == null ? null : ap.getKgAplicado().doubleValue();
                double porAplicar = redondear(c.neto() - (kgAp == null ? 0 : kgAp));
                filas.add(new ConsumoDto(pl, v.etiqueta(pl), c.productoId(), p == null ? "?" : p.getNombre(),
                        p == null ? null : p.getCodigoContable(), c.salidas(), c.devoluciones(), c.neto(), kgAp,
                        porAplicar, ap == null ? null : ap.getDocumento()));
                tn += c.neto();
                ta += kgAp == null ? 0 : kgAp;
                tp += porAplicar;
            }
        }
        filas.sort(Comparator.comparing(ConsumoDto::planta).thenComparing(ConsumoDto::codigoContable, Comparator.nullsLast(Comparator.naturalOrder())));
        List<String> notas = List.of("Consumo = salidas de bodega hacia la planta − devoluciones de la planta.",
                "Por aplicar = consumo − lo ya aplicado en el sistema contable (registro mensual en «Control → Consumo contable»).");
        return new Consumos(anio, mes, ym.atDay(1), ym.atEndOfMonth(), filas, redondear(tn), redondear(ta), redondear(tp), notas);
    }

    /* ====================================================================
     *  Producción por planta, turno y máquina (Prod. Mes)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public ProduccionMes produccion(LocalDate desde, LocalDate hasta) {
        exigirRango(desde, hasta);
        CatalogoKardexServicio.Vista v = catalogo.vista();
        Map<Long, String> maquinas = new HashMap<>();
        v.maquinas().forEach((k, id) -> maquinas.put(id, k.substring(k.indexOf('|') + 1)));
        List<ProduccionDto> detalle = new ArrayList<>();
        Map<Long, double[]> porPlanta = new LinkedHashMap<>();
        double total = 0;
        for (CalculoKardex.Produccion p : CalculoKardex.produccion(consultas.periodo(desde, hasta))) {
            detalle.add(new ProduccionDto(p.plantaId(), v.etiqueta(p.plantaId()), p.turno(), p.maquinaId(),
                    p.maquinaId() == null ? null : maquinas.get(p.maquinaId()), p.kg(), redondear(p.kg() / 1000), p.registros()));
            double[] a = porPlanta.computeIfAbsent(p.plantaId(), k -> new double[2]);
            a[0] += p.kg();
            a[1] += p.registros();
            total += p.kg();
        }
        List<ProduccionDto> plantas = porPlanta.entrySet().stream()
                .map(e -> new ProduccionDto(e.getKey(), v.etiqueta(e.getKey()), null, null, null, redondear(e.getValue()[0]),
                        redondear(e.getValue()[0] / 1000), (int) e.getValue()[1]))
                .sorted(Comparator.comparing(ProduccionDto::kg).reversed()).toList();
        return new ProduccionMes(desde, hasta, detalle, plantas, redondear(total));
    }

    /* ====================================================================
     *  Capa de zinc (CP ZN)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public KardexDtos.Zinc zinc(LocalDate desde, LocalDate hasta, Long plantaId) {
        exigirRango(desde, hasta);
        CatalogoKardexServicio.Vista v = catalogo.vista();
        Long gal = plantaId != null ? plantaId : v.areaPorAbreviatura("GAL");
        if (gal == null) throw ApiExcepcion.validacion("plantaId", "No hay planta de galvanizado (GAL) en el catálogo");
        double teo = catalogo.zincTeorico();
        List<CalculoKardex.Zinc> z = CalculoKardex.zinc(consultas.periodo(desde, hasta), gal,
                id -> v.productos().get(id) == null ? null : v.productos().get(id).getCalibre(), teo);
        List<ZincDto> filas = z.stream().filter(x -> x.recibido() != 0 || x.producido() != 0)
                .map(x -> new ZincDto(x.calibre(), x.recibido(), x.devuelto(), x.disponible(), x.producido(), x.capaReal(),
                        x.kgPorTonelada(), x.capaTeorica(), x.realMenosTeorica())).toList();
        double r = 0, d = 0, p = 0;
        for (ZincDto f : filas) { r += f.recibido(); d += f.devuelto(); p += f.producido(); }
        double capa = p - (r - d), t = p / 1000 * teo;
        ZincDto total = new ZincDto("Total", redondear(r), redondear(d), redondear(r - d), redondear(p), redondear(capa),
                p > 0 ? redondear(capa / (p / 1000)) : null, redondear(t), redondear(capa - t));
        List<String> notas = List.of(
                "Capa de zinc real = kg galvanizados producidos − (kg recibidos − kg devueltos), por calibre.",
                "Teórico configurable: " + teo + " kg de zinc por tonelada (INCASA_ZINC_TEORICO; valor del KARDEX, pendiente de confirmar).",
                "Por calibre, la recepción y la producción del mismo periodo pueden no corresponder a las mismas bobinas: lea el total.");
        return new KardexDtos.Zinc(desde, hasta, gal, v.etiqueta(gal), teo, filas, total, notas);
    }

    /* ====================================================================
     *  Balance de materiales (por bodega)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public Balance balance(LocalDate desde, LocalDate hasta) {
        exigirRango(desde, hasta);
        CatalogoKardexServicio.Vista v = catalogo.vista();
        Map<CalculoKardex.Lugar, Double> si = CalculoKardex.existencias(consultas.anteriores(desde), v.bodegas());
        List<Mov> periodo = consultas.periodo(desde, hasta);
        Map<Long, double[]> b = new TreeMap<>();
        Map<Long, Map<String, Double>> ent = new HashMap<>(), sal = new HashMap<>();
        si.forEach((l, kg) -> b.computeIfAbsent(l.areaId(), k -> new double[4])[0] += kg);
        double mp = 0, prod = 0, des = 0, despachos = 0;
        for (Mov m : periodo) {
            if (m.destinoId() != null && v.esBodega(m.destinoId())) {
                b.computeIfAbsent(m.destinoId(), k -> new double[4])[1] += m.kg();
                ent.computeIfAbsent(m.destinoId(), k -> new TreeMap<>()).merge(m.tipo().name(), m.kg(), Double::sum);
            }
            if (m.origenId() != null && v.esBodega(m.origenId())) {
                b.computeIfAbsent(m.origenId(), k -> new double[4])[2] += m.kg();
                sal.computeIfAbsent(m.origenId(), k -> new TreeMap<>()).merge(m.tipo().name(), m.kg(), Double::sum);
            }
            Area o = m.origenId() == null ? null : v.areas().get(m.origenId());
            Area d = m.destinoId() == null ? null : v.areas().get(m.destinoId());
            if (m.tipo() == TipoMovimiento.E && o != null && o.claseCentro() == ClaseCentro.ORIGEN) mp += m.kg();
            if ((m.tipo() == TipoMovimiento.E || m.tipo() == TipoMovimiento.T) && o != null && o.claseCentro() == ClaseCentro.PLANTA) prod += m.kg();
            if (m.tipo() == TipoMovimiento.DES) des += m.kg();
            if (m.tipo() == TipoMovimiento.S && d != null && (d.claseCentro() == ClaseCentro.DESTINO || d.claseCentro() == ClaseCentro.CONSUMO)) despachos += m.kg();
        }
        List<BalanceDto> filas = new ArrayList<>();
        double tsi = 0, tsf = 0;
        for (var e : b.entrySet()) {
            double[] a = e.getValue();
            double sf = a[0] + a[1] - a[2];
            Map<String, Double> en = ent.getOrDefault(e.getKey(), Map.of()).entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey, x -> redondear(x.getValue()), (x, y) -> x, TreeMap::new));
            Map<String, Double> sa = sal.getOrDefault(e.getKey(), Map.of()).entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey, x -> redondear(x.getValue()), (x, y) -> x, TreeMap::new));
            filas.add(new BalanceDto(e.getKey(), v.etiqueta(e.getKey()), redondear(a[0]), redondear(a[1]), redondear(a[2]),
                    redondear(sf), en, sa));
            tsi += a[0];
            tsf += sf;
        }
        List<String> notas = List.of(
                "Cada bodega cumple: saldo inicial + entradas − salidas = saldo final.",
                "La hoja «Bal. Mat.» del Excel tenía 17 referencias dañadas (#REF!): este balance la sustituye con cifras del libro.");
        return new Balance(desde, hasta, filas, redondear(mp), redondear(prod), redondear(des), redondear(despachos),
                redondear(tsi), redondear(tsf), notas);
    }

    /* ====================================================================
     *  Control de certificados (Repite, Dif., Num)
     * ==================================================================*/

    @Transactional(readOnly = true)
    public ControlCertificados controlCertificados(LocalDate desde, LocalDate hasta) {
        exigirRango(desde, hasta);
        CatalogoKardexServicio.Vista v = catalogo.vista();
        List<Mov> periodo = consultas.periodo(desde, hasta);
        Set<Long> ids = new HashSet<>();
        List<Long> sinCert = new ArrayList<>();
        double kgSinCert = 0;
        for (Mov m : periodo) {
            if (m.certificadoId() != null) ids.add(m.certificadoId());
            else if (!m.tipo().sinCertificado()) { sinCert.add(m.id()); kgSinCert += m.kg(); }
        }
        List<CalculoKardex.ControlCertificado> control = CalculoKardex.controlCertificados(consultas.deCertificados(ids));
        Map<Long, Certificado> certs = new HashMap<>();
        List<Long> todos = new ArrayList<>(ids);
        for (int i = 0; i < todos.size(); i += 1000) {
            certificados.conDetalle(todos.subList(i, Math.min(i + 1000, todos.size()))).forEach(c -> certs.put(c.getId(), c));
        }
        int pares = 0, abiertos = 0, obs = 0;
        double kgAbiertos = 0;
        List<ControlCertificadoDto> observados = new ArrayList<>();
        for (CalculoKardex.ControlCertificado k : control) {
            Certificado c = certs.get(k.certificadoId());
            if (c == null) continue;
            if (k.kgSalida() > 0 && k.kgEntrada() > 0) pares++;
            if (c.getEstado() == EstadoCertificado.EN_BODEGA) { abiertos++; kgAbiertos += c.getPesoKg().doubleValue(); }
            if (k.conObservacion()) {
                obs++;
                observados.add(new ControlCertificadoDto(c.getId(), c.getNumero(), c.getProducto().getNombre(),
                        c.getProducto().getCodigoContable(), k.movimientos(), k.kgEntrada(), k.kgSalida(), k.diferenciaKg(),
                        k.productoDistinto(), k.salidaAntesDeEntrada(), k.abierto(), c.getEstado().name(),
                        c.getAreaActual() == null ? null : c.getAreaActual().etiqueta()));
            }
        }
        List<MovimientoDto> sin = new ArrayList<>();
        List<Long> primeros = sinCert.subList(0, Math.min(500, sinCert.size()));
        if (!primeros.isEmpty()) {
            movimientos.conDetalle(primeros).stream()
                    .sorted(Comparator.comparing(Movimiento::getFecha).thenComparing(Movimiento::getId))
                    .forEach(m -> sin.add(MovimientoDto.de(m)));
        }
        return new ControlCertificados(desde, hasta, ids.size(), pares, abiertos, obs, redondear(kgAbiertos),
                sinCert.size(), redondear(kgSinCert), observados, sin);
    }
}
