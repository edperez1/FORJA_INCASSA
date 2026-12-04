package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import ni.com.incasa.pesaje.auth.SesionActual;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.AreaRepositorio;
import ni.com.incasa.pesaje.catalogo.ClaseCentro;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.catalogo.ProductoRepositorio;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.comun.Texto;
import ni.com.incasa.pesaje.kardex.KardexDtos.CertificadoCorreccion;
import ni.com.incasa.pesaje.kardex.KardexDtos.CertificadoDto;
import ni.com.incasa.pesaje.kardex.KardexDtos.CertificadoPeticion;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoDto;
import ni.com.incasa.pesaje.pesaje.Pesaje;
import ni.com.incasa.pesaje.pesaje.PesajeRepositorio;
import ni.com.incasa.pesaje.usuario.Permiso;
import ni.com.incasa.pesaje.usuario.Usuario;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Certificados de bobina según el procedimiento de INCASA.
 *
 * El sistema NO genera números: se registran tal como los emite la planta,
 * por sí solos o al registrar el movimiento que les da origen (E, I o D).
 * Una salida (S) o traslado (TR) los reutiliza sin pesaje nuevo.
 * Su ubicación se recalcula siempre desde el último movimiento vigente.
 */
@Service
public class CertificadoServicio {

    private final CertificadoRepositorio certificados;
    private final MovimientoRepositorio movimientos;
    private final ProductoRepositorio productos;
    private final AreaRepositorio areas;
    private final PesajeRepositorio pesajes;
    private final Auditor auditor;
    private final EntityManager em;

    public CertificadoServicio(CertificadoRepositorio certificados, MovimientoRepositorio movimientos,
                               ProductoRepositorio productos, AreaRepositorio areas, PesajeRepositorio pesajes,
                               Auditor auditor, EntityManager em) {
        this.certificados = certificados;
        this.movimientos = movimientos;
        this.productos = productos;
        this.areas = areas;
        this.pesajes = pesajes;
        this.auditor = auditor;
        this.em = em;
    }

    /** «217699.0», « 217699 » → «217699». */
    public static String normalizar(String numero) {
        String n = Texto.opcional(numero);
        if (n == null) return null;
        n = n.toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        if (n.matches("\\d+\\.0+")) n = n.substring(0, n.indexOf('.'));
        return n;
    }

    /* ====================================================================
     *  Registro manual
     * ==================================================================*/

    @Transactional
    public CertificadoDto registrar(SesionActual s, CertificadoPeticion p) {
        s.exigir(Permiso.REGISTRAR_MOVIMIENTOS);
        String numero = normalizar(p.numero());
        if (certificados.findByNumero(numero).isPresent()) {
            throw ApiExcepcion.validacion("numero", "El certificado " + numero + " ya está registrado");
        }
        Producto producto = productoActivo(p.productoId());
        Certificado c = new Certificado(numero, producto, p.pesoKg().setScale(2, RoundingMode.HALF_UP), p.fecha(), s.usuario());
        c.setAreaEmisora(p.areaEmisoraId() == null ? null : area("areaEmisoraId", p.areaEmisoraId()));
        if (p.pesajeId() != null) c.setPesajeId(pesajeVigente(p.pesajeId()).getId());
        c.setObservaciones(Texto.opcional(p.observaciones()));
        c = certificados.saveAndFlush(c);
        auditor.anotar(s.usuario(), "ALTA_CERTIFICADO", "certificado", c.getId(),
                numero + " · " + producto.etiqueta() + " · " + c.getPesoKg().toPlainString() + " kg");
        return detalle(c.getId());
    }

    /** Usado por movimientos e importación: crea el certificado que nace con un movimiento. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Certificado crear(String numero, Producto producto, BigDecimal pesoKg, LocalDate fecha, Area emisora,
                             Long pesajeId, String registro, Usuario quien) {
        Certificado c = new Certificado(numero, producto, pesoKg, fecha, quien);
        c.setAreaEmisora(emisora);
        c.setPesajeId(pesajeId);
        c.setRegistro(registro);
        return certificados.save(c);
    }

    @Transactional
    public CertificadoDto corregir(SesionActual s, Long id, CertificadoCorreccion p) {
        s.exigir(Permiso.REGISTRAR_MOVIMIENTOS);
        Certificado c = certificados.findById(id).orElseThrow(() -> ApiExcepcion.noEncontrado("El certificado"));
        if (!c.vigente()) throw new ApiExcepcion(HttpStatus.CONFLICT, "CERTIFICADO_ANULADO", "El certificado está anulado");
        StringBuilder det = new StringBuilder(c.getNumero());
        if (Boolean.TRUE.equals(p.quitarPesaje())) {
            c.setPesajeId(null);
            det.append(" · sin pesaje");
        } else if (p.pesajeId() != null) {
            Pesaje pe = pesajeVigente(p.pesajeId());
            c.setPesajeId(pe.getId());
            det.append(" · pesaje ").append(pe.getFolio());
        }
        if (p.observaciones() != null) c.setObservaciones(Texto.opcional(p.observaciones()));
        c.marcarModificado(s.usuario());
        auditor.anotar(s.usuario(), "EDICION_CERTIFICADO", "certificado", id, det.toString());
        return detalle(id);
    }

    @Transactional
    public void anular(SesionActual s, Long id, String motivo) {
        s.exigir(Permiso.CORREGIR);
        Certificado c = certificados.findById(id).orElseThrow(() -> ApiExcepcion.noEncontrado("El certificado"));
        if (!c.vigente()) return;
        boolean conMovimientos = movimientos.historialCertificado(id).stream().anyMatch(Movimiento::vigente);
        if (conMovimientos) {
            throw new ApiExcepcion(HttpStatus.CONFLICT, "CERTIFICADO_CON_MOVIMIENTOS",
                    "El certificado tiene movimientos vigentes: anúlalos primero");
        }
        String m = Texto.obligatorio("motivo", motivo, "Indica el motivo de la anulación");
        c.anular(s.usuario(), m.length() > 300 ? m.substring(0, 300) : m);
        auditor.anotar(s.usuario(), "ANULACION_CERTIFICADO", "certificado", id, c.getNumero() + " · " + m);
    }

    /* ====================================================================
     *  Ubicación
     * ==================================================================*/

    /** Recalcula estado y ubicación con el último movimiento vigente (fecha, id). */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void recalcular(Certificado c) {
        if (!c.vigente()) return;
        Movimiento ultimo = null;
        for (Movimiento m : movimientos.historialCertificado(c.getId())) {
            if (!m.vigente()) continue;
            if (ultimo == null || m.getFecha().isAfter(ultimo.getFecha())
                    || (m.getFecha().equals(ultimo.getFecha()) && m.getId() > ultimo.getId())) ultimo = m;
        }
        if (ultimo == null) { c.ubicar(EstadoCertificado.SIN_UBICAR, null); return; }
        Area d = ultimo.getDestino();
        if (d == null) { c.ubicar(EstadoCertificado.DESPACHADO, null); return; }
        ClaseCentro clase = d.claseCentro();
        if (clase == ClaseCentro.BODEGA) c.ubicar(EstadoCertificado.EN_BODEGA, d);
        else if (clase == ClaseCentro.PLANTA) c.ubicar(EstadoCertificado.EN_PLANTA, d);
        else c.ubicar(EstadoCertificado.DESPACHADO, d);
    }

    /**
     * Recalcula de una vez la ubicación de muchos certificados (importación),
     * con la misma regla que {@link #recalcular}: el último movimiento vigente.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void recalcularVarios(java.util.Collection<Certificado> certs, KardexConsultas consultas,
                                 CatalogoKardexServicio.Vista v) {
        java.util.Map<Long, Certificado> porId = new java.util.HashMap<>();
        certs.forEach(c -> porId.put(c.getId(), c));
        java.util.Map<Long, CalculoKardex.Mov> ultimo = new java.util.HashMap<>();
        for (CalculoKardex.Mov m : consultas.deCertificados(porId.keySet())) {
            ultimo.merge(m.certificadoId(), m, (a, b) ->
                    b.fecha().isAfter(a.fecha()) || (b.fecha().equals(a.fecha()) && b.id() > a.id()) ? b : a);
        }
        for (Certificado c : porId.values()) {
            if (!c.vigente()) continue;
            CalculoKardex.Mov u = ultimo.get(c.getId());
            if (u == null) { c.ubicar(EstadoCertificado.SIN_UBICAR, null); continue; }
            Area d = u.destinoId() == null ? null : v.areas().get(u.destinoId());
            if (d == null) c.ubicar(EstadoCertificado.DESPACHADO, null);
            else if (d.claseCentro() == ClaseCentro.BODEGA) c.ubicar(EstadoCertificado.EN_BODEGA, d);
            else if (d.claseCentro() == ClaseCentro.PLANTA) c.ubicar(EstadoCertificado.EN_PLANTA, d);
            else c.ubicar(EstadoCertificado.DESPACHADO, d);
        }
    }

    /* ====================================================================
     *  Consulta
     * ==================================================================*/

    public record Filtro(String buscar, String estado, Long productoId, Long areaId, LocalDate desde, LocalDate hasta) { }

    @Transactional(readOnly = true)
    public KardexDtos.Pagina<CertificadoDto> buscar(Filtro f, int pagina, int porPagina) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<Certificado> rc = cq.from(Certificado.class);
        cq.select(cb.count(rc)).where(predicados(cb, rc, f));
        long total = em.createQuery(cq).getSingleResult();

        CriteriaQuery<Object[]> sq = cb.createQuery(Object[].class);
        Root<Certificado> rs = sq.from(Certificado.class);
        sq.multiselect(cb.count(rs), cb.sum(rs.<BigDecimal>get("pesoKg"))).where(predicados(cb, rs, f));
        Object[] tot = em.createQuery(sq).getSingleResult();

        CriteriaQuery<Certificado> q = cb.createQuery(Certificado.class);
        Root<Certificado> r = q.from(Certificado.class);
        r.fetch("producto");
        r.fetch("areaActual", JoinType.LEFT);
        r.fetch("areaEmisora", JoinType.LEFT);
        q.select(r).where(predicados(cb, r, f)).orderBy(cb.desc(r.get("fecha")), cb.desc(r.get("id")));
        TypedQuery<Certificado> tq = em.createQuery(q).setFirstResult((pagina - 1) * porPagina).setMaxResults(porPagina);
        List<CertificadoDto> datos = tq.getResultList().stream().map(c -> CertificadoDto.de(c, null, null)).toList();
        java.util.Map<String, Object> meta = new java.util.LinkedHashMap<>();
        meta.put("pagina", pagina);
        meta.put("porPagina", porPagina);
        meta.put("total", total);
        meta.put("kg", tot[1] == null ? 0 : ((BigDecimal) tot[1]).doubleValue());
        return new KardexDtos.Pagina<>(datos, meta);
    }

    private Predicate[] predicados(CriteriaBuilder cb, Root<Certificado> r, Filtro f) {
        List<Predicate> p = new ArrayList<>();
        if (f.estado() != null && !f.estado().isBlank()) {
            try {
                p.add(cb.equal(r.get("estado"), EstadoCertificado.valueOf(f.estado())));
            } catch (IllegalArgumentException e) {
                throw ApiExcepcion.validacion("estado", "Estado de certificado desconocido");
            }
        } else {
            p.add(cb.isNull(r.get("anuladoEn")));
        }
        if (f.productoId() != null) p.add(cb.equal(r.get("producto").get("id"), f.productoId()));
        if (f.areaId() != null) {
            Join<Certificado, Area> a = r.join("areaActual", JoinType.LEFT);
            p.add(cb.equal(a.get("id"), f.areaId()));
        }
        if (f.desde() != null) p.add(cb.greaterThanOrEqualTo(r.get("fecha"), f.desde()));
        if (f.hasta() != null) p.add(cb.lessThanOrEqualTo(r.get("fecha"), f.hasta()));
        if (f.buscar() != null && !f.buscar().isBlank()) {
            String patron = Texto.patronLike(f.buscar());
            Join<Certificado, Producto> pr = r.join("producto");
            p.add(cb.or(
                    cb.like(cb.lower(r.get("numero")), patron, '\\'),
                    cb.like(cb.lower(pr.get("nombre")), patron, '\\'),
                    cb.like(cb.lower(pr.get("codigoContable")), patron, '\\'),
                    cb.like(cb.lower(pr.get("idKardex")), patron, '\\')));
        }
        return p.toArray(Predicate[]::new);
    }

    @Transactional(readOnly = true)
    public CertificadoDto detalle(Long id) {
        Certificado c = certificados.conDetalle(List.of(id)).stream().findFirst()
                .orElseThrow(() -> ApiExcepcion.noEncontrado("El certificado"));
        return conTrazabilidad(c);
    }

    @Transactional(readOnly = true)
    public CertificadoDto porNumero(String numero) {
        Certificado c = certificados.findByNumero(normalizar(numero))
                .orElseThrow(() -> ApiExcepcion.noEncontrado("El certificado " + normalizar(numero)));
        return detalle(c.getId());
    }

    private CertificadoDto conTrazabilidad(Certificado c) {
        List<Movimiento> movs = movimientos.historialCertificado(c.getId());
        List<MovimientoDto> dtos = movs.stream().map(MovimientoDto::de).toList();
        List<String> alertas = new ArrayList<>();
        List<CalculoKardex.Mov> vig = new ArrayList<>();
        for (Movimiento m : movs) {
            if (!m.vigente()) continue;
            vig.add(new CalculoKardex.Mov(m.getId(), m.getTipo(), m.getFecha(), m.getProducto().getId(),
                    m.getOrigen() == null ? null : m.getOrigen().getId(),
                    m.getDestino() == null ? null : m.getDestino().getId(), m.getPesoKg().doubleValue(),
                    c.getId(), m.getTurno(), null, m.getProduccionId()));
            if (m.getPesoKg().compareTo(c.getPesoKg()) != 0) {
                alertas.add("El movimiento " + m.getTipo().name() + " del " + m.getFecha() + " pesa "
                        + m.getPesoKg().toPlainString() + " kg y el certificado " + c.getPesoKg().toPlainString() + " kg");
            }
        }
        for (CalculoKardex.ControlCertificado k : CalculoKardex.controlCertificados(vig)) {
            if (k.productoDistinto()) alertas.add("Los movimientos no tienen todos el mismo producto");
            if (k.salidaAntesDeEntrada()) alertas.add("La salida tiene fecha anterior a la entrada");
        }
        return CertificadoDto.de(c, dtos, alertas);
    }

    /* ====================================================================
     *  Apoyos
     * ==================================================================*/

    private Producto productoActivo(Long id) {
        Producto p = productos.findById(id).orElse(null);
        if (p == null || !p.isActivo()) throw ApiExcepcion.validacion("productoId", "El producto no existe o está desactivado");
        return p;
    }

    private Area area(String campo, Long id) {
        return areas.findById(id).orElseThrow(() -> ApiExcepcion.validacion(campo, "El centro elegido no existe"));
    }

    Pesaje pesajeVigente(Long id) {
        return pesajes.vigente(id).orElseThrow(() -> ApiExcepcion.validacion("pesajeId", "El pesaje no existe o está anulado"));
    }
}
