package ni.com.incasa.pesaje.catalogo;

import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductoRepositorio extends CatalogoRepositorio<Producto> {

    /** Todos los productos con su familia y unidad, sin N+1. */
    @Query("""
           select p from Producto p left join fetch p.familia left join fetch p.unidad
            order by p.codigoContable, p.nombre
           """)
    List<Producto> todosConFamilia();

    Optional<Producto> findFirstByIdKardexIgnoreCase(String idKardex);

    Optional<Producto> findFirstByCodigoContableOrderByIdAsc(String codigoContable);

    boolean existsByIdKardexIgnoreCase(String idKardex);

    boolean existsByIdKardexIgnoreCaseAndIdNot(String idKardex, Long id);
}
