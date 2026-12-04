package ni.com.incasa.pesaje.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProductoAliasRepositorio extends JpaRepository<ProductoAlias, String> {

    @Query("select a from ProductoAlias a join fetch a.producto left join fetch a.area")
    List<ProductoAlias> todos();
}
