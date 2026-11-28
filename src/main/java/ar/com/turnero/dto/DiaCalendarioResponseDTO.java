package ar.com.turnero.dto;
import ar.com.turnero.service.CalendarioTurnoService.DiaCalendarioDTO;
import java.time.LocalDate;
public record DiaCalendarioResponseDTO(
        LocalDate fecha,
        TurnoResponseDTO turno,
        String observacion
) {
    public static DiaCalendarioResponseDTO fromServiceDTO(DiaCalendarioDTO dto) {
        return new DiaCalendarioResponseDTO(
                dto.fecha(),
                TurnoResponseDTO.fromEntity(dto.turnoAsignado()),
                dto.observacion()
        );
    }
}
