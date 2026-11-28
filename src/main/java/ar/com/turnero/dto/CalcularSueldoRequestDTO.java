package ar.com.turnero.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CalcularSueldoRequestDTO(
        @NotNull(message = "El ID del usuario es obligatorio")
        Long usuarioId,

        @NotNull(message = "La fecha de inicio es obligatoria")
        LocalDate fechaInicio,

        @NotNull(message = "La fecha de fin es obligatoria")
        LocalDate fechaFin,

        @NotNull(message = "El valor por hora es obligatorio")
        @DecimalMin(value = "0", message = "El valor por hora no puede ser negativo")
        BigDecimal valorHora,

        @NotNull(message = "La antigüedad es obligatoria")
        @DecimalMin(value = "0", message = "La antigüedad no puede ser negativa")
        Integer antiguedadAnios,

        @NotNull(message = "El porcentaje de nocturnidad es obligatorio")
        @DecimalMin(value = "0", message = "El porcentaje no puede ser negativo")
        BigDecimal porcentajeNocturnidad,

        @NotNull(message = "El descuento es obligatorio")
        @DecimalMin(value = "0", message = "El descuento no puede ser negativo")
        BigDecimal descuentoPorcentaje,

        @NotNull(message = "El bono adicional es obligatorio")
        @DecimalMin(value = "0", message = "El bono no puede ser negativo")
        BigDecimal bonoAdicional,

        @NotNull(message = "Las horas feriado son obligatorias")
        @DecimalMin(value = "0", message = "Las horas feriado no pueden ser negativas")
        BigDecimal horasFeriado
) {
}
