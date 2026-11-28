package ar.com.turnero.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record AplicarBucleRequestDTO(
        @NotNull(message = "El ID del usuario es obligatorio")
        Long usuarioId,

        @NotNull(message = "La fecha de inicio del ciclo es obligatoria")
        LocalDate fechaInicio,

        @NotNull(message = "La fecha de fin del ciclo es obligatoria")
        LocalDate fechaFin
) {
}
