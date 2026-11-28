package ar.com.turnero.entities;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(
        name = "registro_turnos",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_usuario_fecha", columnNames = {"usuario_id", "fecha"})
        },
        indexes = {
                @Index(name = "idx_registro_usuario_fecha", columnList = "usuario_id, fecha")
        }
)
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class RegistroTurno {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "tipo_turno_id", nullable = false)
    private TipoTurno tipoTurno;

    @Column(nullable = false)
    private LocalDate fecha; // Maneja sin problemas cualquier año (2026, 2027, bisiestos...)

    @Column(length = 255)
    private String observacion; // Ej: "Cambio con compañero", "Feriado trabajado"

    // --- Campos opcionales a futuro para liquidación exacta ---
    @Column(name = "es_feriado", nullable = false)
    @Builder.Default
    private Boolean esFeriado = false;

    @Column(name = "horas_extras", precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal horasExtras = BigDecimal.ZERO;
}
