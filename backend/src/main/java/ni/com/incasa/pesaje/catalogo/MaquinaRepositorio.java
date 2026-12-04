package ni.com.incasa.pesaje.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MaquinaRepositorio extends JpaRepository<Maquina, Long> {

    @Query("select m from Maquina m join fetch m.area order by m.area.nombre, m.codigo")
    List<Maquina> todas();

    Optional<Maquina> findByAreaIdAndCodigoIgnoreCase(Long areaId, String codigo);

    boolean existsByAreaIdAndCodigoIgnoreCaseAndIdNot(Long areaId, String codigo, Long id);
}
