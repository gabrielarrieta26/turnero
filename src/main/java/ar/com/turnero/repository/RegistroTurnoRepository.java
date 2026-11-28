package ar.com.turnero.repository;
import ar.com.turnero.entities.RegistroTurno;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RegistroTurnoRepository extends JpaRepository<RegistroTurno,Long> {
    // Consulta de un día específico para un usuario
    Optional<RegistroTurno> findByUsuarioIdAndFecha(Long usuarioId, LocalDate fecha);

    // Consulta por rango de fechas (ej: todo un mes, un año entero o una quincena del 1 al 15)
    List<RegistroTurno> findByUsuarioIdAndFechaBetweenOrderByFechaAsc(
            Long usuarioId,
            LocalDate fechaInicio,
            LocalDate fechaFin
    );

    // Misma consulta trayendo TipoTurno en un solo JOIN FETCH para evitar problemas N+1
    @Query("""
            SELECT r FROM RegistroTurno r
            JOIN FETCH r.tipoTurno t
            WHERE r.usuario.id = :usuarioId
              AND r.fecha BETWEEN :fechaInicio AND :fechaFin
            ORDER BY r.fecha ASC
            """)
    List<RegistroTurno> findByUsuarioIdAndFechaBetweenWithTipoTurno(
            @Param("usuarioId") Long usuarioId,
            @Param("fechaInicio") LocalDate fechaInicio,
            @Param("fechaFin") LocalDate fechaFin
    );

    // Verificar si ya existe un registro en una fecha puntual
    boolean existsByUsuarioIdAndFecha(Long usuarioId, LocalDate fecha);

    // Trae todas las asignaciones del usuario en un rango (para detectar el ciclo a copiar).
    @Query("""
            SELECT r FROM RegistroTurno r
            JOIN FETCH r.tipoTurno t
            WHERE r.usuario.id = :usuarioId
              AND r.fecha BETWEEN :fechaInicio AND :fechaFin
            ORDER BY r.fecha ASC
            """)
    List<RegistroTurno> findByUsuarioIdAndFechaBetweenParaBucle(
            @Param("usuarioId") Long usuarioId,
            @Param("fechaInicio") LocalDate fechaInicio,
            @Param("fechaFin") LocalDate fechaFin
    );

    // Contar cuántos días de un determinado TipoTurno tiene en un rango (útil para resúmenes y sueldos)
    long countByUsuarioIdAndTipoTurnoIdAndFechaBetween(
            Long usuarioId,
            Long tipoTurnoId,
            LocalDate fechaInicio,
            LocalDate fechaFin
    );

    // Eliminar registros dentro de un rango (útil al regenerar un patrón rotativo)
    void deleteByUsuarioIdAndFechaBetween(
            Long usuarioId,
            LocalDate fechaInicio,
            LocalDate fechaFin
    );

    /**
     * Borra en bloque las asignaciones de un usuario en un rango.
     * Se usa al "borrar año" o al corregir un patron marcado mal.
     */
    @Modifying
    @Query("DELETE FROM RegistroTurno r WHERE r.usuario.id = :usuarioId AND r.fecha BETWEEN :fechaInicio AND :fechaFin")
    int deleteByUsuarioIdAndFechaBetweenBulk(
            @Param("usuarioId") Long usuarioId,
            @Param("fechaInicio") LocalDate fechaInicio,
            @Param("fechaFin") LocalDate fechaFin
    );
}
