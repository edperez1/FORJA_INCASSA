package ni.com.incasa.pesaje.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TipoProductoRepositorio extends JpaRepository<TipoProducto, String> {
    List<TipoProducto> findAllByOrderByCodigoAsc();
}
