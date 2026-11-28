package ar.com.turnero.service;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.entities.Usuario;
import ar.com.turnero.repository.TipoTurnoRepository;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TipoTurnoService {
    private final TipoTurnoRepository tipoTurnoRepository;

    @Transactional
    public List<TipoTurno> inicializarTurnosPorDefecto(Usuario usuario) {
        List<TipoTurno> turnosBase = List.of(
                TipoTurno.builder()
                        .usuario(usuario)
                        .nombre("Mañana")
                        .codigo("M")
                        .colorHex("#F59E0B") // Ámbar
                        .horaInicio(LocalTime.of(6, 0))
                        .horaFin(LocalTime.of(14, 0))
                        .horasTotales(new BigDecimal("8.00"))
                        .horasNocturnas(BigDecimal.ZERO)
                        .esLaboral(true)
                        .build(),
                TipoTurno.builder()
                        .usuario(usuario)
                        .nombre("Tarde")
                        .codigo("T")
                        .colorHex("#0EA5E9") // Celeste / Azul
                        .horaInicio(LocalTime.of(14, 0))
                        .horaFin(LocalTime.of(22, 0))
                        .horasTotales(new BigDecimal("8.00"))
                        .horasNocturnas(new BigDecimal("1.00")) // 21:00 - 22:00
                        .esLaboral(true)
                        .build(),
                TipoTurno.builder()
                        .usuario(usuario)
                        .nombre("Noche")
                        .codigo("N")
                        .colorHex("#6366F1") // Índigo
                        .horaInicio(LocalTime.of(22, 0))
                        .horaFin(LocalTime.of(6, 0))
                        .horasTotales(new BigDecimal("8.00"))
                        .horasNocturnas(new BigDecimal("8.00"))
                        .esLaboral(true)
                        .build(),
                TipoTurno.builder()
                        .usuario(usuario)
                        .nombre("Libre")
                        .codigo("L")
                        .colorHex("#10B981") // Verde
                        .horaInicio(null)
                        .horaFin(null)
                        .horasTotales(BigDecimal.ZERO)
                        .horasNocturnas(BigDecimal.ZERO)
                        .esLaboral(false)
                        .build()
        );

        return tipoTurnoRepository.saveAll(turnosBase);
    }

    @Transactional(readOnly = true)
    public List<TipoTurno> listarPorUsuario(Long usuarioId) {
        return tipoTurnoRepository.findByUsuarioIdOrderByIdAsc(usuarioId);
    }
}
