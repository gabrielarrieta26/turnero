package ar.com.turnero.repository;

import ar.com.turnero.entities.ConfiguracionBucle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConfiguracionBucleRepository extends JpaRepository<ConfiguracionBucle, Long> {
    Optional<ConfiguracionBucle> findByUsuarioId(Long usuarioId);
}
