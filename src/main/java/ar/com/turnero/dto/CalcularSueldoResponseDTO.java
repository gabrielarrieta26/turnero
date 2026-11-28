package ar.com.turnero.dto;

import java.math.BigDecimal;
import java.util.List;

public record CalcularSueldoResponseDTO(
        int diasCalculados,
        int diasLaborales,
        int diasFeriados,
        BigDecimal horasTotales,
        BigDecimal horasNocturnas,
        BigDecimal valorHoraFinal,
        BigDecimal valorHoraNocturno,
        BigDecimal subtotalTurnos,
        BigDecimal horasFeriado,
        BigDecimal pagoFeriado,
        BigDecimal subtotalConFeriado,
        BigDecimal recargoNocturno,
        BigDecimal adicionalAntiguedad,
        BigDecimal bonoAdicional,
        BigDecimal sueldoBruto,
        BigDecimal descuento,
        BigDecimal sueldoNeto,
        List<DetalleTurnoDTO> detalle
) {
    public record DetalleTurnoDTO(
            String codigo,
            String nombre,
            int dias,
            BigDecimal horas
    ) {
    }
}
