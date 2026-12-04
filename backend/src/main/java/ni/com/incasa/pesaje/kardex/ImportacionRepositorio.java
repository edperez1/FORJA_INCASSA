package ni.com.incasa.pesaje.kardex;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImportacionRepositorio extends JpaRepository<Importacion, Long> {
    boolean existsByHuella(String huella);
    List<Importacion> findAllByOrderByIdDesc();
}
