package ni.com.incasa.pesaje.kardex;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SaldoPeriodoRepositorio extends JpaRepository<SaldoPeriodo, SaldoPeriodo.Clave> {
    List<SaldoPeriodo> findByPeriodoId(Long periodoId);

    /** La foto se rehace al volver a cerrar un periodo reabierto (es un dato derivado). */
    @Modifying
    @Query("delete from SaldoPeriodo s where s.periodoId = :periodoId")
    void borrarDe(@Param("periodoId") Long periodoId);
}
