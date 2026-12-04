package ni.com.incasa.pesaje.kardex;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ConteoFisicoRepositorio extends JpaRepository<ConteoFisico, Long> {
    @Query("select c from ConteoFisico c join fetch c.area order by c.fechaCorte desc, c.id desc")
    List<ConteoFisico> todos();
}
