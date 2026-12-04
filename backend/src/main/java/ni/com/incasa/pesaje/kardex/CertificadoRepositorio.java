package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CertificadoRepositorio extends JpaRepository<Certificado, Long> {

    Optional<Certificado> findByNumero(String numero);

    /**
     * El certificado con bloqueo de escritura hasta el fin de la transacción:
     * dos terminales no pueden despachar la misma bobina a la vez.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Certificado c where c.numero = :numero")
    Optional<Certificado> bloquearPorNumero(@Param("numero") String numero);

    @Query("select c from Certificado c where c.numero in :numeros")
    List<Certificado> conNumeros(@Param("numeros") Collection<String> numeros);

    @Query("""
           select c from Certificado c join fetch c.producto p left join fetch p.familia
                  left join fetch c.areaActual left join fetch c.areaEmisora
            where c.id in :ids
           """)
    List<Certificado> conDetalle(@Param("ids") Collection<Long> ids);
}
