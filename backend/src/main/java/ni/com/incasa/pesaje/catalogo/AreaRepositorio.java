package ni.com.incasa.pesaje.catalogo;

import java.util.Optional;

public interface AreaRepositorio extends CatalogoRepositorio<Area> {

    Optional<Area> findFirstByAbreviaturaIgnoreCase(String abreviatura);

    boolean existsByAbreviaturaIgnoreCaseAndIdNot(String abreviatura, Long id);

    boolean existsByAbreviaturaIgnoreCase(String abreviatura);
}
