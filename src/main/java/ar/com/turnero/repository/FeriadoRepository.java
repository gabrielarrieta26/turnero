package ar.com.turnero.repository;

import ar.com.turnero.entities.Feriado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface FeriadoRepository extends JpaRepository<Feriado, Long> {

    Optional<Feriado> findByFecha(LocalDate fecha);

    List<Feriado> findAllByFechaBetweenOrderByFechaAsc(LocalDate desde, LocalDate hasta);

    void deleteByFecha(LocalDate fecha);
}
