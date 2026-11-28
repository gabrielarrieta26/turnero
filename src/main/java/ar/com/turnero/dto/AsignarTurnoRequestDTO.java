package ar.com.turnero.dto;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
public record AsignarTurnoRequestDTO(
        @NotNull(message = "El ID del usuario es obligatorio")
        Long usuarioId,

        @NotNull(message = "El ID del tipo de turno es obligatorio")
        Long tipoTurnoId,

        @NotNull(message = "La fecha es obligatoria")
        LocalDate fecha,

        @Size(max = 255, message = "La observación no puede superar los 255 caracteres")
        String observacion
) {
}
