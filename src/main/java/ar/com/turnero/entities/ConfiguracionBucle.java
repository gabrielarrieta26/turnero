package ar.com.turnero.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "configuracion_bucle",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_bucle_usuario", columnNames = {"usuario_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfiguracionBucle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    // Codigos de turno separados por coma, en orden: M,M,M,M,M,M,L,T,...
    @Column(name = "patron_codigos", nullable = false, length = 1000)
    private String patronCodigos;

    @Column(name = "activo", nullable = false)
    @Builder.Default
    private Boolean activo = true;

    // Dias que el usuario quito a proposito: el bucle no los vuelve a rellenar.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "bucle_dias_excluidos",
            joinColumns = @JoinColumn(name = "configuracion_id")
    )
    @Column(name = "fecha")
    @Builder.Default
    private List<LocalDate> fechasExcluidas = new ArrayList<>();
}
