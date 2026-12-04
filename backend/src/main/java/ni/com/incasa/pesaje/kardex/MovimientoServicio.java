package ni.com.incasa.pesaje.kardex;

import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.AreaRepositorio;
import ni.com.incasa.pesaje.catalogo.ClaseCentro;
import ni.com.incasa.pesaje.catalogo.Maquina;
import ni.com.incasa.pesaje.catalogo.MaquinaRepositorio;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.catalogo.ProductoRepositorio;
import ni.com.incasa.pesaje.catalogo.UnidadMedida;
import ni.com.incasa.pesaje.catalogo.UnidadMedidaRepositorio;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.comun.Texto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoCorreccion;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoPeticion;
import ni.com.incasa.pesaje.pesaje.Pesaje;
import ni.com.incasa.pesaje.produccion.EstadoProduccion;
import ni.com.incasa.pesaje.produccion.Produccion;
import ni.com.incasa.pesaje.produccion.ProduccionRepositorio;
import ni.com.incasa.pesaje.usuario.Permiso;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Registro, corrección y anulación de movimientos del KARDEX.
 *
 * Reglas de origen/destino (docs/analisis-kardex-incasa.md §7, M3):
 *
 *   tipo  origen                     destino                         certificado
 *   I     (familia, informativo)     bodega                          opcional; lo crea si no existe
 *   E     planta u origen MP         bodega (SEM)                    opcional; lo crea (nace aquí)
 *   S     bodega                     planta, consumo, venta…         recomendado; debe estar EN_BODEGA en el origen
 *   D     planta                     bodega                          opcional; si existe, debe estar EN_PLANTA en el origen
 *   T     planta                     bodega PT                       no lleva
 *   DES   planta                     bodega DES                      no lleva
 *   TR    cualquiera                 cualquiera                      opcional; debe estar en el origen
 *   AJ    sólo desde inventario físico (ConteoFisicoServicio)
 *
 * Una salida con certificado toma el peso del certificado: no exige pesaje.
 * Si se indica otro peso (re-pesaje) se exige la justificación.
 * Una salida sin certificado no puede dejar la bodega en negativo.
 */
@Service
public class MovimientoServicio {

    private final MovimientoRepositorio movimientos;
    private final CertificadoRepositorio certificados;
    private final CertificadoServicio certificadoServicio;
    private final ProductoRepositorio productos;
    private final AreaRepositorio areas;
    private final MaquinaRepositorio maquinas;
    private final UnidadMedidaRepositorio unidades;
    private final ProduccionRepositorio producciones;
    private final PeriodoServicio periodos;
    private final Auditor auditor;

    public MovimientoServicio(MovimientoRepositorio movimientos, CertificadoRepositorio certificados,
                              CertificadoServicio certificadoServicio, ProductoRepositorio productos,
                              AreaRepositorio areas, MaquinaRepositorio maquinas, UnidadMedidaRepositorio unidades,
                              ProduccionRepositorio producciones, PeriodoServicio periodos, Auditor auditor) {
        this.movimientos = movimientos;
        this.certificados = certificados;
        this.certificadoServicio = certificadoServicio;
        this.productos = productos;
        this.areas = areas;
        this.maquinas = maquinas;
        this.unidades = unidades;
        this.producciones = producciones;
        this.periodos = periodos;
        this.auditor = auditor;
    }

    /* ====================================================================
     *  Alta
     * ==================================================================*/

    @Transactional
    public MovimientoDto registrar(SesionActual s, MovimientoPeticion p) {
        s.exigir(Permiso.REGISTRAR_MOVIMIENTOS);
        return alta(s, p);
    }

    /**
     * Movimiento que respalda un pesaje recién capturado (misma transacción
     * que el pesaje; el permiso PESAR ya se comprobó).
     */
    @Transactional
    public MovimientoDto desdePesaje(SesionActual s, Pesaje r, Produccion pr,
                                     ni.com.incasa.pesaje.pesaje.PesajePeticiones.KardexPesaje k) {
        boolean salida = r.getTipo() == ni.com.incasa.pesaje.pesaje.TipoPesaje.SALIDA;
        String t = Texto.opcional(k.tipo());
        TipoMovimiento tipo = TipoMovimiento.desde(t == null ? (salida ? "E" : "S") : t);
        if (tipo == null) throw ApiExcepcion.validacion("kardex.tipo", "Tipo de movimiento desconocido");
        if (salida && tipo != TipoMovimiento.E && tipo != TipoMovimiento.DES && tipo != TipoMovimiento.T) {
            throw ApiExcepcion.validacion("kardex.tipo",
                    "Lo que sale del proceso se registra como producción (E), desperdicio (DES) o producto terminado (T)");
        }
        if (!salida && tipo != TipoMovimiento.S) {
            throw ApiExcepcion.validacion("kardex.tipo", "La bobina que entra al proceso se registra como salida de bodega (S)");
        }

        Long origenId = k.origenId(), destinoId = k.destinoId();
        Long productoId;
        String numero;
        if (salida) {
            productoId = pr.getProducto().getId();
            numero = tipo == TipoMovimiento.E ? CertificadoServicio.normalizar(k.certificado()) : null;
            if (origenId == null && pr.getAreaProceso() != null) origenId = pr.getAreaProceso().getId();
            if (destinoId == null) {
                destinoId = areas.findFirstByAbreviaturaIgnoreCase(switch (tipo) {
                    case DES -> "DES";
                    case T -> "PT";
                    default -> "SEM";
                }).map(Area::getId).orElse(null);
            }
        } else {
            numero = CertificadoServicio.normalizar(r.getCodigoBobina());
            Certificado cert = numero == null ? null : certificados.findByNumero(numero).orElse(null);
            if (cert == null) {
                throw ApiExcepcion.validacion("codigoBobina", "La bobina " + r.getCodigoBobina()
                        + " no tiene certificado en el KARDEX: regístralo primero o desmarca «Registrar en el KARDEX»");
            }
            productoId = cert.getProducto().getId();
            if (origenId == null && cert.getAreaActual() != null) origenId = cert.getAreaActual().getId();
            if (destinoId == null && pr.getAreaProceso() != null) destinoId = pr.getAreaProceso().getId();
        }

        String obs = "Pesaje " + r.getFolio() + (r.getObservaciones() == null ? "" : " · " + r.getObservaciones());
        if (obs.length() > 500) obs = obs.substring(0, 500);
        // La bobina que entra ya cuenta como entrada de la producción por su
        // pesaje: el movimiento S no se liga a la producción para no sumarla dos veces.
        MovimientoPeticion p = new MovimientoPeticion(tipo.name(), LocalDate.now(ni.com.incasa.pesaje.comun.Planta.ZONA),
                productoId, origenId, destinoId, null, null, null, numero, r.getId(),
                salida ? pr.getId() : null, k.maquinaId(), k.turno(), r.getFolio(), obs);
        return alta(s, p);
    }

    private MovimientoDto alta(SesionActual s, MovimientoPeticion p) {
        TipoMovimiento tipo = TipoMovimiento.desde(p.tipo());
        if (tipo == null) throw ApiExcepcion.validacion("tipo", "Tipo de movimiento desconocido");
        if (tipo == TipoMovimiento.AJ) {
            throw ApiExcepcion.validacion("tipo", "Los ajustes se generan desde un inventario físico cerrado");
        }
        if (p.fecha().isAfter(LocalDate.now(ni.com.incasa.pesaje.comun.Planta.ZONA).plusDays(1))) {
            throw ApiExcepcion.validacion("fecha", "La fecha no puede ser futura");
        }
        periodos.exigirAbierto(p.fecha());

        Producto producto = productos.findById(p.productoId()).orElse(null);
        if (producto == null || !producto.isActivo()) {
            throw ApiExcepcion.validacion("productoId", "El producto no existe o está desactivado");
        }
        Area origen = p.origenId() == null ? null : areaActiva("origenId", p.origenId());
        Area destino = p.destinoId() == null ? null : areaActiva("destinoId", p.destinoId());
        validarLugares(tipo, origen, destino);

        // La producción de cada planta se reporta por turno (TRE!E/F, GAL!E/F
        // sólo suman turnos A y B): una entrada E desde planta exige turno.
        String turno = turno(p.turno());
        if (tipo == TipoMovimiento.E && turno == null && origen != null && origen.claseCentro() == ClaseCentro.PLANTA) {
            throw ApiExcepcion.validacion("turno", "Indica el turno (A o B): la producción de planta se reporta por turno");
        }

        // ---- pesaje que respalda el peso (opcional) ----
        Pesaje pesaje = null;
        if (p.pesajeId() != null) {
            pesaje = certificadoServicio.pesajeVigente(p.pesajeId());
            if (movimientos.vigentesConPesaje(pesaje.getId()) > 0) {
                throw ApiExcepcion.validacion("pesajeId", "El pesaje " + pesaje.getFolio() + " ya respalda otro movimiento");
            }
        }

        // ---- certificado ----
        String numero = CertificadoServicio.normalizar(p.certificado());
        if (numero != null && tipo.sinCertificado()) {
            throw ApiExcepcion.validacion("certificado", "Un movimiento de tipo «" + tipo.nombre() + "» no lleva certificado");
        }
        // Con bloqueo: si dos terminales mueven la misma bobina a la vez, la
        // segunda espera y vuelve a validar su ubicación con el dato ya guardado.
        Certificado cert = numero == null ? null : certificados.bloquearPorNumero(numero).orElse(null);
        if (cert != null && !cert.vigente()) {
            throw ApiExcepcion.validacion("certificado", "El certificado " + numero + " está anulado");
        }

        // ---- peso ----
        BigDecimal peso = p.pesoKg() == null ? null : p.pesoKg().setScale(2, RoundingMode.HALF_UP);
        if (pesaje != null) {
            BigDecimal neto = pesaje.getPesoNeto().setScale(2, RoundingMode.HALF_UP);
            if (peso != null && peso.compareTo(neto) != 0) {
                throw ApiExcepcion.validacion("pesoKg", "El peso lo da el pesaje " + pesaje.getFolio() + ": " + neto.toPlainString() + " kg");
            }
            peso = neto;
        }
        if (peso == null && cert != null && (tipo == TipoMovimiento.S || tipo == TipoMovimiento.TR || tipo == TipoMovimiento.D)) {
            peso = cert.getPesoKg();      // la bobina se mueve con su peso certificado: sin pesaje nuevo
        }
        if (peso == null || peso.signum() <= 0) throw ApiExcepcion.validacion("pesoKg", "Indica un peso mayor que cero");
        if (peso.compareTo(new BigDecimal("9999999999")) > 0) throw ApiExcepcion.validacion("pesoKg", "Peso fuera de rango");

        String obs = Texto.opcional(p.observaciones());

        // ---- reglas del certificado según el tipo ----
        if (cert != null) {
            if (!cert.getProducto().getId().equals(producto.getId())) {
                throw ApiExcepcion.validacion("certificado", "El certificado " + numero + " es de «"
                        + cert.getProducto().etiqueta() + "»: no coincide con el producto elegido");
            }
            switch (tipo) {
                case S, TR -> exigirUbicado(cert, origen, numero);
                case D -> {
                    if (cert.getEstado() != EstadoCertificado.EN_PLANTA || !mismo(cert.getAreaActual(), origen)) {
                        throw ApiExcepcion.validacion("certificado", "El certificado " + numero + " no está en "
                                + (origen == null ? "la planta" : origen.etiqueta()) + " (" + ubicacion(cert) + "): no se puede devolver desde ahí");
                    }
                }
                case I, E -> {
                    if (cert.getEstado() != EstadoCertificado.SIN_UBICAR) {
                        throw ApiExcepcion.validacion("certificado", "El certificado " + numero + " ya está registrado ("
                                + ubicacion(cert) + "). Un certificado nace una sola vez.");
                    }
                }
                default -> { }
            }
            if ((tipo == TipoMovimiento.S || tipo == TipoMovimiento.TR) && peso.compareTo(cert.getPesoKg()) != 0 && obs == null) {
                throw ApiExcepcion.validacion("observaciones", "El peso (" + peso.toPlainString() + " kg) difiere del certificado ("
                        + cert.getPesoKg().toPlainString() + " kg): explica el re-pesaje en las observaciones");
            }
        } else if (numero == null && (tipo == TipoMovimiento.S || tipo == TipoMovimiento.TR) && origen != null && origen.esBodega()) {
            // Sin certificado: la bodega no puede quedar en negativo.
            double existencia = existencia(producto.getId(), origen.getId());
            if (existencia + 0.001 < peso.doubleValue()) {
                throw ApiExcepcion.validacion("pesoKg", "En " + origen.etiqueta() + " hay " + kg(existencia) + " kg de este producto: "
                        + "no alcanza para sacar " + peso.toPlainString() + " kg");
            }
            if (obs == null) {
                throw ApiExcepcion.validacion("observaciones", "Una salida sin certificado necesita una explicación");
            }
        } else if (numero != null && (tipo == TipoMovimiento.S || tipo == TipoMovimiento.TR)) {
            throw ApiExcepcion.validacion("certificado", "El certificado " + numero + " no está registrado: "
                    + "registra primero su entrada");
        }

        // ---- turno, máquina, unidad, producción ----
        Maquina maquina = p.maquinaId() == null ? null : maquinaDe(p.maquinaId(), origen);
        UnidadMedida unidad = p.unidadId() == null ? null : unidades.findById(p.unidadId())
                .orElseThrow(() -> ApiExcepcion.validacion("unidadId", "La unidad no existe"));
        BigDecimal cantidad = p.cantidad() == null ? null : p.cantidad().setScale(2, RoundingMode.HALF_UP);
        if (cantidad != null && cantidad.signum() <= 0) throw ApiExcepcion.validacion("cantidad", "La cantidad debe ser mayor que cero");
        Produccion produccion = p.produccionId() == null ? null : produccion(p.produccionId(), tipo);

        // ---- guardar ----
        Movimiento m = new Movimiento(tipo, p.fecha(), producto, origen, destino, peso, s.usuario());
        m.setTurno(turno);
        m.setMaquina(maquina);
        m.setUnidad(unidad);
        m.setCantidad(cantidad);
        m.setPesajeId(pesaje == null ? null : pesaje.getId());
        m.setProduccionId(produccion == null ? null : produccion.getId());
        m.setDocumento(Texto.opcional(p.documento()));
        m.setObservaciones(obs);

        if (numero != null && cert == null) {
            cert = certificadoServicio.crear(numero, producto, peso, p.fecha(),
                    tipo == TipoMovimiento.D ? null : origen, pesaje == null ? null : pesaje.getId(), "MANUAL", s.usuario());
        } else if (cert != null && cert.getPesajeId() == null && pesaje != null && tipo.creaCertificado()) {
            cert.setPesajeId(pesaje.getId());
        }
        m.setCertificado(cert);
        m = movimientos.saveAndFlush(m);
        if (cert != null) certificadoServicio.recalcular(cert);

        auditor.anotar(s.usuario(), "ALTA_MOVIMIENTO", "movimiento", m.getId(), resumen(m));
        return MovimientoDto.de(m);
    }

    /* ====================================================================
     *  Corrección (sólo datos que no alteran saldos)
     * ==================================================================*/

    @Transactional
    public MovimientoDto corregir(SesionActual s, Long id, MovimientoCorreccion c) {
        s.exigir(Permiso.REGISTRAR_MOVIMIENTOS);
        Movimiento m = vigente(id);
        periodos.exigirAbierto(m.getFecha());
        if (c.documento() != null) m.setDocumento(Texto.opcional(c.documento()));
        if (c.observaciones() != null) m.setObservaciones(Texto.opcional(c.observaciones()));
        if (c.turno() != null) m.setTurno(turno(c.turno()));
        if (Boolean.TRUE.equals(c.quitarMaquina())) m.setMaquina(null);
        else if (c.maquinaId() != null) m.setMaquina(maquinaDe(c.maquinaId(), m.getOrigen()));
        m.marcarModificado(s.usuario());
        auditor.anotar(s.usuario(), "EDICION_MOVIMIENTO", "movimiento", id, resumen(m));
        return MovimientoDto.de(m);
    }

    /* ====================================================================
     *  Anulación
     * ==================================================================*/

    /**
     * Eliminar de verdad, como borrar la fila en el Excel. Queda sólo en la
     * auditoría. Se cuida una cosa: el recorrido de una bobina se borra del
     * último movimiento hacia atrás, para que su certificado siga siendo coherente.
     */
    @Transactional
    public void eliminar(SesionActual s, Long id) {
        s.exigir(Permiso.REGISTRAR_MOVIMIENTOS);
        Movimiento m = movimientos.findById(id).orElseThrow(() -> ApiExcepcion.noEncontrado("El movimiento"));
        periodos.exigirAbierto(m.getFecha());
        Certificado cert = m.getCertificado();
        if (cert != null) {
            for (Movimiento otro : movimientos.historialCertificado(cert.getId())) {
                if (otro.getId().equals(m.getId())) continue;
                boolean posterior = otro.getFecha().isAfter(m.getFecha())
                        || (otro.getFecha().equals(m.getFecha()) && otro.getId() > m.getId());
                if (posterior && otro.vigente()) {
                    throw new ApiExcepcion(HttpStatus.CONFLICT, "MOVIMIENTO_CON_POSTERIORES",
                            "La bobina " + cert.getNumero() + " tiene un movimiento posterior (" + otro.getTipo().nombre()
                            + " del " + otro.getFecha() + "): bórralo primero");
                }
            }
        }
        // Igual que al anular: borrar una entrada ya consumida dejaría la bodega en negativo.
        if (m.vigente() && m.getDestino() != null && m.getDestino().esBodega()) {
            double existencia = existencia(m.getProducto().getId(), m.getDestino().getId());
            if (existencia + 0.001 < m.getPesoKg().doubleValue()) {
                throw new ApiExcepcion(HttpStatus.CONFLICT, "EXISTENCIA_INSUFICIENTE",
                        "Borrar esta entrada dejaría " + m.getDestino().etiqueta() + " en negativo ("
                        + kg(existencia) + " kg disponibles). Borra antes las salidas que la consumieron.");
            }
        }
        String texto = resumen(m);
        movimientos.delete(m);
        movimientos.flush();
        if (cert != null) {
            if (movimientos.countByCertificadoId(cert.getId()) == 0) certificados.delete(cert);
            else certificadoServicio.recalcular(cert);
        }
        auditor.anotar(s.usuario(), "ELIMINAR_MOVIMIENTO", "movimiento", id, texto);
    }

    @Transactional
    public void anular(SesionActual s, Long id, String motivo) {
        s.exigir(Permiso.CORREGIR);
        Movimiento m = vigente(id);
        periodos.exigirAbierto(m.getFecha());
        String mot = Texto.obligatorio("motivo", motivo, "Indica el motivo de la anulación");
        if (mot.length() > 300) mot = mot.substring(0, 300);

        Certificado cert = m.getCertificado();
        if (cert != null) {
            // Sólo el último movimiento de la bobina: anular uno intermedio dejaría su recorrido incoherente.
            for (Movimiento otro : movimientos.historialCertificado(cert.getId())) {
                if (!otro.vigente() || otro.getId().equals(m.getId())) continue;
                boolean posterior = otro.getFecha().isAfter(m.getFecha())
                        || (otro.getFecha().equals(m.getFecha()) && otro.getId() > m.getId());
                if (posterior) {
                    throw new ApiExcepcion(HttpStatus.CONFLICT, "MOVIMIENTO_CON_POSTERIORES",
                            "El certificado " + cert.getNumero() + " tiene movimientos posteriores (" + otro.getTipo().nombre()
                            + " del " + otro.getFecha() + "): anúlalos primero");
                }
            }
        }
        // Una bodega no puede quedar en negativo por anular una entrada.
        if (m.getDestino() != null && m.getDestino().esBodega()) {
            double existencia = existencia(m.getProducto().getId(), m.getDestino().getId());
            if (existencia + 0.001 < m.getPesoKg().doubleValue()) {
                throw new ApiExcepcion(HttpStatus.CONFLICT, "EXISTENCIA_INSUFICIENTE",
                        "Anular esta entrada dejaría " + m.getDestino().etiqueta() + " en negativo ("
                        + kg(existencia) + " kg disponibles). Anula antes las salidas que la consumieron.");
            }
        }
        m.anular(s.usuario(), mot);
        movimientos.flush();
        if (cert != null) certificadoServicio.recalcular(cert);
        auditor.anotar(s.usuario(), "ANULACION_MOVIMIENTO", "movimiento", id, resumen(m) + " · " + mot);
    }

    /* ====================================================================
     *  Apoyos
     * ==================================================================*/

    /** Existencia actual (todas las fechas) de un producto en una bodega. */
    double existencia(Long productoId, Long areaId) {
        BigDecimal entra = movimientos.kgHacia(productoId, areaId);
        BigDecimal sale = movimientos.kgDesde(productoId, areaId);
        return CalculoKardex.redondear((entra == null ? 0 : entra.doubleValue()) - (sale == null ? 0 : sale.doubleValue()));
    }

    static void validarLugares(TipoMovimiento tipo, Area origen, Area destino) {
        if (origen == null && destino == null) throw ApiExcepcion.validacion("destinoId", "Indica el origen y el destino");
        if (origen != null && destino != null && origen.getId().equals(destino.getId())) {
            throw ApiExcepcion.validacion("destinoId", "El origen y el destino no pueden ser el mismo centro");
        }
        ClaseCentro co = origen == null ? null : origen.claseCentro();
        ClaseCentro cd = destino == null ? null : destino.claseCentro();
        switch (tipo) {
            case I -> exigir(cd == ClaseCentro.BODEGA, "destinoId", "El saldo inicial entra a una bodega (SEM, DES, PT)");
            case E -> {
                exigir(cd == ClaseCentro.BODEGA, "destinoId", "La entrada de producción va a una bodega (normalmente SEM)");
                exigir(co == ClaseCentro.PLANTA || co == ClaseCentro.ORIGEN, "origenId",
                        "La entrada viene de una planta o de un origen de materia prima (ALA, IMP)");
            }
            case S -> {
                exigir(co == ClaseCentro.BODEGA, "origenId", "La salida sale de una bodega (normalmente SEM)");
                exigir(destino != null, "destinoId", "Indica a qué planta o destino sale");
            }
            case D -> {
                exigir(co == ClaseCentro.PLANTA, "origenId", "La devolución viene de una planta");
                exigir(cd == ClaseCentro.BODEGA, "destinoId", "La devolución vuelve a una bodega (normalmente SEM)");
            }
            case T -> {
                exigir(co == ClaseCentro.PLANTA, "origenId", "El producto terminado viene de una planta");
                exigir(cd == ClaseCentro.BODEGA, "destinoId", "El producto terminado entra a una bodega (PT)");
            }
            case DES -> {
                exigir(co == ClaseCentro.PLANTA || co == ClaseCentro.BODEGA, "origenId", "El desperdicio viene de una planta");
                exigir(destino != null && "DES".equalsIgnoreCase(destino.getAbreviatura()), "destinoId",
                        "El desperdicio va a la bodega de desperdicio (DES)");
            }
            case TR -> exigir(origen != null && destino != null, "destinoId", "Un traslado necesita origen y destino");
            case AJ -> { }
        }
    }

    private static void exigir(boolean ok, String campo, String mensaje) {
        if (!ok) throw ApiExcepcion.validacion(campo, mensaje);
    }

    private static void exigirUbicado(Certificado cert, Area origen, String numero) {
        boolean ok = (cert.getEstado() == EstadoCertificado.EN_BODEGA || cert.getEstado() == EstadoCertificado.EN_PLANTA)
                && mismo(cert.getAreaActual(), origen);
        if (!ok) {
            throw ApiExcepcion.validacion("certificado", "El certificado " + numero + " no está en "
                    + (origen == null ? "el origen" : origen.etiqueta()) + " (" + ubicacion(cert) + ")");
        }
    }

    private static boolean mismo(Area a, Area b) {
        return a != null && b != null && a.getId().equals(b.getId());
    }

    static String ubicacion(Certificado c) {
        return switch (c.getEstado()) {
            case EN_BODEGA -> "en bodega " + c.getAreaActual().etiqueta();
            case EN_PLANTA -> "en planta " + c.getAreaActual().etiqueta();
            case DESPACHADO -> "despachado" + (c.getAreaActual() == null ? "" : " a " + c.getAreaActual().etiqueta());
            case SIN_UBICAR -> "registrado sin movimientos";
            case ANULADO -> "anulado";
        };
    }

    private Area areaActiva(String campo, Long id) {
        Area a = areas.findById(id).orElse(null);
        if (a == null || !a.isActivo()) throw ApiExcepcion.validacion(campo, "El centro elegido no existe o está desactivado");
        if (a.claseCentro() == null) throw ApiExcepcion.validacion(campo, "«" + a.getNombre() + "» no es un centro del KARDEX");
        return a;
    }

    private Maquina maquinaDe(Long id, Area planta) {
        Maquina q = maquinas.findById(id).orElseThrow(() -> ApiExcepcion.validacion("maquinaId", "La máquina no existe"));
        if (planta == null || !q.getArea().getId().equals(planta.getId())) {
            throw ApiExcepcion.validacion("maquinaId", "La máquina " + q.getCodigo() + " es de "
                    + q.getArea().etiqueta() + ", no del origen del movimiento");
        }
        return q;
    }

    private static String turno(String t) {
        String v = Texto.opcional(t);
        if (v == null) return null;
        v = v.toUpperCase(Locale.ROOT);
        if (!v.matches("[AB]")) throw ApiExcepcion.validacion("turno", "El turno es A o B");
        return v;
    }

    private Produccion produccion(Long id, TipoMovimiento tipo) {
        Produccion pr = producciones.findById(id).orElseThrow(() -> ApiExcepcion.validacion("produccionId", "La producción no existe"));
        if (pr.getEstado() == EstadoProduccion.ANULADA) throw ApiExcepcion.validacion("produccionId", "La producción está anulada");
        if (tipo == TipoMovimiento.S && pr.getEstado() != EstadoProduccion.PROCESO) {
            throw ApiExcepcion.validacion("produccionId", "La producción " + pr.getCodigo() + " ya está terminada: no admite más bobinas");
        }
        return pr;
    }

    private Movimiento vigente(Long id) {
        Movimiento m = movimientos.findById(id).orElseThrow(() -> ApiExcepcion.noEncontrado("El movimiento"));
        if (!m.vigente()) throw ApiExcepcion.noEncontrado("El movimiento");
        return m;
    }

    static String resumen(Movimiento m) {
        return m.getTipo().name() + " · " + m.getFecha() + " · " + m.getProducto().etiqueta() + " · "
                + m.getPesoKg().toPlainString() + " kg"
                + (m.getCertificado() == null ? "" : " · cert. " + m.getCertificado().getNumero());
    }

    static String kg(double v) {
        return String.format(Locale.US, "%,.2f", v);
    }

    /** Usado por la importación y los ajustes: guarda sin las validaciones de captura. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Movimiento guardarDirecto(Movimiento m) {
        return movimientos.save(m);
    }

}
