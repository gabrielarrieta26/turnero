package ar.com.turnero.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * Feriado global: alcanza a todos los usuarios.
 * trabajado = false -> se convirtió el turno en Libre (no se trabajó).
 * trabajado = true  -> se mantuvo el turno (se trabajó).
 * En ambos casos el día se paga como feriado.
 */
@Entity
@Table(
        name = "feriados",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_feriado_fecha", columnNames = {"fecha"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Feriado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private LocalDate fecha;

    @Column(length = 120)
    private String descripcion;

    @Column(name = "trabajado", nullable = false)
    @Builder.Default
    private Boolean trabajado = false;

    // Turno que tenía el usuario antes de convertirlo en Libre, para poder restaurarlo.
    @Column(name = "turno_original_id")
    private Long turnoOriginalId;
}
