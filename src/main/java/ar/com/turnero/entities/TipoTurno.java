package ar.com.turnero.entities;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalTime;

@Entity
@Table(name = "tipos_turno")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class TipoTurno {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false, length = 50)
    private String nombre; // Ej: "Mañana", "Tarde", "Noche", "Libre"

    @Column(nullable = false, length = 5)
    private String codigo; // Ej: "M", "T", "N", "L" (para mostrar en celdas chicas)

    @Column(name = "color_hex", nullable = false, length = 7)
    private String colorHex; // Ej: "#3B82F6", "#10B981"

    // --- Campos preparados para el futuro cálculo de sueldos ---
    @Column(name = "hora_inicio")
    private LocalTime horaInicio; // Ej: 22:00

    @Column(name = "hora_fin")
    private LocalTime horaFin; // Ej: 06:00

    @Column(name = "horas_totales", precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal horasTotales = BigDecimal.ZERO; // Ej: 8.00 (0.00 para Libres)

    @Column(name = "horas_nocturnas", precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal horasNocturnas = BigDecimal.ZERO; // Clave para liquidar adicional nocturno

    @Column(name = "es_laboral", nullable = false)
    @Builder.Default
    private Boolean esLaboral = true;
}
