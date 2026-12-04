package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.comun.ApiExcepcion;
import ni.com.incasa.pesaje.comun.Texto;
import ni.com.incasa.pesaje.kardex.KardexDtos.MovimientoDto;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Listado filtrado y paginado del libro de movimientos. */
@Component
public class MovimientoConsulta {

    public record Filtro(String buscar, String tipo, Long productoId, Long areaId, Long origenId, Long destinoId,
                         String certificado, String turno, Long maquinaId, Long produccionId, Long familiaId,
                         LocalDate desde, LocalDate hasta, boolean anulados, String seccion) { }

    private final EntityManager em;

    public MovimientoConsulta(EntityManager em) {
        this.em = em;
    }

    @Transactional(readOnly = true)
    public KardexDtos.Pagina<MovimientoDto> buscar(Filtro f, int pagina, Integer porPagina) {
        CriteriaBuilder cb = em.getCriteriaBuilder();

        CriteriaQuery<Object[]> agg = cb.createQuery(Object[].class);
        Root<Movimiento> ra = agg.from(Movimiento.class);
        agg.multiselect(ra.get("tipo"), cb.count(ra), cb.sum(ra.<BigDecimal>get("pesoKg")))
                .where(predicados(cb, ra, f)).groupBy(ra.get("tipo"));
        long total = 0;
        Map<String, Object> porTipo = new LinkedHashMap<>();
        double kg = 0;
        for (Object[] r : em.createQuery(agg).getResultList()) {
            long n = ((Number) r[1]).longValue();
            double k = r[2] == null ? 0 : ((BigDecimal) r[2]).doubleValue();
            total += n;
            kg += k;
            porTipo.put(((TipoMovimiento) r[0]).name(), Map.of("movimientos", n, "kg", CalculoKardex.redondear(k)));
        }

        CriteriaQuery<Movimiento> q = cb.createQuery(Movimiento.class);
        Root<Movimiento> r = q.from(Movimiento.class);
        r.fetch("producto");
        r.fetch("origen", JoinType.LEFT);
        r.fetch("destino", JoinType.LEFT);
        r.fetch("certificado", JoinType.LEFT);
        r.fetch("maquina", JoinType.LEFT);
        r.fetch("unidad", JoinType.LEFT);
        q.select(r).where(predicados(cb, r, f)).orderBy(cb.desc(r.get("fecha")), cb.desc(r.get("id")));
        var consulta = em.createQuery(q);
        int tam = porPagina == null ? Integer.MAX_VALUE : porPagina;
        if (porPagina != null) consulta.setFirstResult((pagina - 1) * porPagina).setMaxResults(porPagina);
        List<MovimientoDto> datos = consulta.getResultList().stream().map(MovimientoDto::de).toList();

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("pagina", porPagina == null ? 1 : pagina);
        meta.put("porPagina", porPagina == null ? datos.size() : tam);
        meta.put("total", total);
        meta.put("kg", CalculoKardex.redondear(kg));
        meta.put("porTipo", porTipo);
        return new KardexDtos.Pagina<>(datos, meta);
    }

    private static Predicate[] predicados(CriteriaBuilder cb, Root<Movimiento> r, Filtro f) {
        List<Predicate> p = new ArrayList<>();
        if (!f.anulados()) p.add(cb.isNull(r.get("anuladoEn")));
        else p.add(cb.isNotNull(r.get("anuladoEn")));
        if (f.tipo() != null && !f.tipo().isBlank()) {
            TipoMovimiento t = TipoMovimiento.desde(f.tipo());
            if (t == null) throw ApiExcepcion.validacion("tipo", "Tipo de movimiento desconocido");
            p.add(cb.equal(r.get("tipo"), t));
        }
        Join<Movimiento, Producto> pr = r.join("producto");
        Join<Movimiento, Area> o = r.join("origen", JoinType.LEFT);
        Join<Movimiento, Area> d = r.join("destino", JoinType.LEFT);
        if (f.productoId() != null) p.add(cb.equal(pr.get("id"), f.productoId()));
        if (f.familiaId() != null) p.add(cb.equal(pr.get("familia").get("id"), f.familiaId()));
        if (f.seccion() != null && !f.seccion().isBlank()) {
            var codigos = SeccionesKardex.codigos(f.seccion());
            if (codigos == null) throw ApiExcepcion.validacion("seccion", "Sección desconocida: " + f.seccion());
            var deLaHoja = pr.get("codigoContable").in(codigos);
            // DES: además, todo lo que entra a la bodega de desperdicio.
            p.add("DES".equalsIgnoreCase(f.seccion().trim()) ? cb.or(deLaHoja, cb.equal(d.get("abreviatura"), "DES")) : deLaHoja);
        }
        if (f.origenId() != null) p.add(cb.equal(o.get("id"), f.origenId()));
        if (f.destinoId() != null) p.add(cb.equal(d.get("id"), f.destinoId()));
        if (f.areaId() != null) p.add(cb.or(cb.equal(o.get("id"), f.areaId()), cb.equal(d.get("id"), f.areaId())));
        if (f.turno() != null && !f.turno().isBlank()) {
            if ("-".equals(f.turno())) p.add(cb.isNull(r.get("turno")));
            else p.add(cb.equal(r.get("turno"), f.turno().toUpperCase()));
        }
        if (f.maquinaId() != null) p.add(cb.equal(r.get("maquina").get("id"), f.maquinaId()));
        if (f.produccionId() != null) p.add(cb.equal(r.get("produccionId"), f.produccionId()));
        if (f.desde() != null) p.add(cb.greaterThanOrEqualTo(r.get("fecha"), f.desde()));
        if (f.hasta() != null) p.add(cb.lessThanOrEqualTo(r.get("fecha"), f.hasta()));
        if (f.certificado() != null && !f.certificado().isBlank()) {
            if ("-".equals(f.certificado().trim())) {
                p.add(cb.isNull(r.get("certificado")));
            } else {
                Join<Movimiento, Certificado> c = r.join("certificado", JoinType.LEFT);
                p.add(cb.equal(c.get("numero"), CertificadoServicio.normalizar(f.certificado())));
            }
        }
        if (f.buscar() != null && !f.buscar().isBlank()) {
            String patron = Texto.patronLike(f.buscar());
            Join<Movimiento, Certificado> c = r.join("certificado", JoinType.LEFT);
            p.add(cb.or(
                    cb.like(cb.lower(pr.get("nombre")), patron, '\\'),
                    cb.like(cb.lower(pr.get("codigoContable")), patron, '\\'),
                    cb.like(cb.lower(pr.get("idKardex")), patron, '\\'),
                    cb.like(cb.lower(c.get("numero")), patron, '\\'),
                    cb.like(cb.lower(r.get("documento")), patron, '\\'),
                    cb.like(cb.lower(r.get("observaciones")), patron, '\\'),
                    cb.like(cb.lower(r.get("creadoPor")), patron, '\\')));
        }
        return p.toArray(Predicate[]::new);
    }
}
