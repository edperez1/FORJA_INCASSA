package ni.com.incasa.pesaje.kardex;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PeriodoRepositorio extends JpaRepository<Periodo, Long> {
    Optional<Periodo> findByAnioAndMes(int anio, int mes);

    @Query("select p from Periodo p order by p.anio desc, p.mes desc")
    List<Periodo> todos();

    @Query("select p from Periodo p where p.estado = 'CERRADO'")
    List<Periodo> cerrados();
}
