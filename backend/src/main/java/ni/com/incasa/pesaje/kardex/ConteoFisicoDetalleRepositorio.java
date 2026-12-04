package ni.com.incasa.pesaje.kardex;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConteoFisicoDetalleRepositorio extends JpaRepository<ConteoFisicoDetalle, Long> {
    @Query("select d from ConteoFisicoDetalle d join fetch d.producto where d.conteoId = :id order by d.producto.codigoContable")
    List<ConteoFisicoDetalle> deConteo(@Param("id") Long conteoId);

    Optional<ConteoFisicoDetalle> findByConteoIdAndProductoId(Long conteoId, Long productoId);
}
