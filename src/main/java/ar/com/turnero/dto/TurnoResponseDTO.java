package ar.com.turnero.dto;
import ar.com.turnero.entities.TipoTurno;
import java.math.BigDecimal;
import java.time.LocalTime;
public record TurnoResponseDTO(
        Long id,
        String nombre,
        String codigo,
        String colorHex,
        LocalTime horaInicio,
        LocalTime horaFin,
        BigDecimal horasTotales,
        BigDecimal horasNocturnas,
        Boolean esLaboral
) {
    public static TurnoResponseDTO fromEntity(TipoTurno entity) {
        if (entity == null) {
            return null;
        }
        return new TurnoResponseDTO(
                entity.getId(),
                entity.getNombre(),
                entity.getCodigo(),
                entity.getColorHex(),
                entity.getHoraInicio(),
                entity.getHoraFin(),
                entity.getHorasTotales(),
                entity.getHorasNocturnas(),
                entity.getEsLaboral()
        );
    }

}
