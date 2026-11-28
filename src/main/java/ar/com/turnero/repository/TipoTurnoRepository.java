package ar.com.turnero.repository;
import ar.com.turnero.entities.TipoTurno;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TipoTurnoRepository extends JpaRepository<TipoTurno,Long>{
    List<TipoTurno> findByUsuarioIdOrderByIdAsc(Long usuarioId);

    List<TipoTurno> findByUsuarioIdAndEsLaboralTrue(Long usuarioId);

    Optional<TipoTurno> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<TipoTurno> findByUsuarioIdAndCodigoIgnoreCase(Long usuarioId, String codigo);

    boolean existsByUsuarioIdAndNombreIgnoreCase(Long usuarioId, String nombre);
}
