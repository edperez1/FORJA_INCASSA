package ni.com.incasa.pesaje.kardex;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConsumoContableRepositorio extends JpaRepository<ConsumoContable, Long> {
    @Query("""
           select c from ConsumoContable c join fetch c.area join fetch c.producto
            where c.anio = :anio and c.mes = :mes
           """)
    List<ConsumoContable> delMes(@Param("anio") int anio, @Param("mes") int mes);

    Optional<ConsumoContable> findByAnioAndMesAndAreaIdAndProductoId(int anio, int mes, Long areaId, Long productoId);
}
