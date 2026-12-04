package ni.com.incasa.pesaje.kardex;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface MovimientoRepositorio extends JpaRepository<Movimiento, Long> {

    /** Proyección para {@link CalculoKardex.Mov}: movimientos vigentes de un rango de fechas. */
    @Query("""
           select m.id, m.tipo, m.fecha, p.id, o.id, d.id, m.pesoKg, c.id, m.turno, q.id, m.produccionId
             from Movimiento m join m.producto p left join m.origen o left join m.destino d
                  left join m.certificado c left join m.maquina q
            where m.anuladoEn is null and m.fecha >= :desde and m.fecha <= :hasta
           """)
    List<Object[]> proyeccion(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    /** Saldos acumulados ANTES de una fecha, agrupados: [productoId, origenId, destinoId, kg]. */
    @Query("""
           select p.id, o.id, d.id, sum(m.pesoKg)
             from Movimiento m join m.producto p left join m.origen o left join m.destino d
            where m.anuladoEn is null and m.fecha < :antes
            group by p.id, o.id, d.id
           """)
    List<Object[]> acumuladoAntes(@Param("antes") LocalDate antes);

    /** Movimientos vigentes de unos certificados (proyección). */
    @Query("""
           select m.id, m.tipo, m.fecha, p.id, o.id, d.id, m.pesoKg, c.id, m.turno, q.id, m.produccionId
             from Movimiento m join m.producto p left join m.origen o left join m.destino d
                  join m.certificado c left join m.maquina q
            where m.anuladoEn is null and c.id in :ids
           """)
    List<Object[]> proyeccionCertificados(@Param("ids") Collection<Long> ids);

    @Query("""
           select m from Movimiento m join fetch m.producto left join fetch m.origen left join fetch m.destino
                  left join fetch m.certificado left join fetch m.maquina
            where m.certificado.id = :id
            order by m.fecha, m.id
           """)
    List<Movimiento> historialCertificado(@Param("id") Long certificadoId);

    @Query("""
           select count(m) from Movimiento m
            where m.anuladoEn is null and m.pesajeId = :pesajeId
           """)
    long vigentesConPesaje(@Param("pesajeId") Long pesajeId);

    /** kg de bobinas consumidas por producción (salidas de bodega asociadas): [produccionId, kg, n]. */
    @Query("""
           select m.produccionId, coalesce(sum(m.pesoKg), 0), count(m)
             from Movimiento m
            where m.anuladoEn is null and m.tipo = ni.com.incasa.pesaje.kardex.TipoMovimiento.S
              and m.produccionId in :ids
            group by m.produccionId
           """)
    List<Object[]> consumoPorProduccion(@Param("ids") Collection<Long> ids);

    /** Certificados consumidos por producción: [produccionId, numero]. */
    @Query("""
           select m.produccionId, c.numero from Movimiento m join m.certificado c
            where m.anuladoEn is null and m.tipo = ni.com.incasa.pesaje.kardex.TipoMovimiento.S
              and m.produccionId in :ids
           """)
    List<Object[]> certificadosPorProduccion(@Param("ids") Collection<Long> ids);

    @Query("select count(m) from Movimiento m where m.anuladoEn is null and m.fecha >= :desde and m.fecha <= :hasta")
    long contarEnRango(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("select min(m.fecha), max(m.fecha) from Movimiento m where m.anuladoEn is null")
    List<Object[]> rangoFechas();

    @Query("select sum(m.pesoKg) from Movimiento m where m.anuladoEn is null and m.producto.id = :p and m.destino.id = :a")
    java.math.BigDecimal kgHacia(@Param("p") Long productoId, @Param("a") Long areaId);

    @Query("select sum(m.pesoKg) from Movimiento m where m.anuladoEn is null and m.producto.id = :p and m.origen.id = :a")
    java.math.BigDecimal kgDesde(@Param("p") Long productoId, @Param("a") Long areaId);

    /** Movimientos vigentes de un producto que entran o salen de un centro, en orden cronológico. */
    @Query("""
           select m from Movimiento m join fetch m.producto left join fetch m.origen o left join fetch m.destino d
                  left join fetch m.certificado left join fetch m.maquina
            where m.anuladoEn is null and m.producto.id = :p and (o.id = :a or d.id = :a)
              and m.fecha >= :desde and m.fecha <= :hasta
            order by m.fecha, m.id
           """)
    List<Movimiento> deProductoEnArea(@Param("p") Long productoId, @Param("a") Long areaId,
                                      @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("""
           select m from Movimiento m join fetch m.producto left join fetch m.origen left join fetch m.destino
            where m.id in :ids
           """)
    List<Movimiento> conDetalle(@Param("ids") Collection<Long> ids);

    /** Movimientos vigentes de un periodo con todo lo que necesita la exportación en formato KARDEX. */
    @Query("""
           select m from Movimiento m join fetch m.producto p left join fetch p.familia
                  left join fetch m.origen left join fetch m.destino left join fetch m.maquina
                  left join fetch m.certificado
            where m.anuladoEn is null and m.fecha >= :desde and m.fecha <= :hasta
            order by m.fecha, m.id
           """)
    List<Movimiento> paraExportar(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    long countByCertificadoId(Long certificadoId);
}
