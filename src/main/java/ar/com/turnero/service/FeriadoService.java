package ar.com.turnero.service;

import ar.com.turnero.entities.Feriado;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.repository.FeriadoRepository;
import ar.com.turnero.repository.RegistroTurnoRepository;
import ar.com.turnero.repository.TipoTurnoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FeriadoService {

    private final FeriadoRepository feriadoRepository;
    private final RegistroTurnoRepository registroTurnoRepository;
    private final TipoTurnoRepository tipoTurnoRepository;

    @Transactional(readOnly = true)
    public List<Feriado> listar(LocalDate desde, LocalDate hasta) {
        return feriadoRepository.findAllByFechaBetweenOrderByFechaAsc(desde, hasta);
    }

    /**
     * Marca el feriado (global) en alguna de sus dos variantes:
     * - trabajado: mantiene el turno original.
     * - no trabajado: guarda el turno original y lo reemplaza por Libre.
     * Al volver a marcarlo como trabajado, se intenta restaurar el turno guardado.
     */
    @Transactional
    public Feriado marcar(LocalDate fecha, String descripcion, boolean trabajado, Long usuarioId) {
        Feriado feriado = feriadoRepository.findByFecha(fecha)
                .map(existente -> {
                    if (descripcion != null && !descripcion.isBlank()) {
                        existente.setDescripcion(descripcion.trim());
                    }
                    return existente;
                })
                .orElseGet(() -> Feriado.builder()
                        .fecha(fecha)
                        .descripcion(descripcion == null || descripcion.isBlank() ? null : descripcion.trim())
                        .build());
        feriado.setTrabajado(trabajado);

        if (usuarioId != null) {
            RegistroTurno registro = registroTurnoRepository.findByUsuarioIdAndFecha(usuarioId, fecha)
                    .orElse(null);
            TipoTurno libre = tipoTurnoRepository.findByUsuarioIdAndCodigoIgnoreCase(usuarioId, "L")
                    .orElse(null);

            if (!trabajado) {
                if (registro != null && libre != null && registro.getTipoTurno() != null
                        && Boolean.TRUE.equals(registro.getTipoTurno().getEsLaboral())) {
                    feriado.setTurnoOriginalId(registro.getTipoTurno().getId());
                    registro.setTipoTurno(libre);
                    registro.setObservacion("Feriado - no trabajado");
                    registroTurnoRepository.save(registro);
                }
            } else {
                Long original = feriado.getTurnoOriginalId();
                TipoTurno actual = registro != null ? registro.getTipoTurno() : null;
                boolean estaLibre = actual == null || !Boolean.TRUE.equals(actual.getEsLaboral());
                if (registro != null && original != null && estaLibre) {
                    Optional<TipoTurno> tipoOriginal = tipoTurnoRepository.findByIdAndUsuarioId(original, usuarioId);
                    if (tipoOriginal.isPresent()) {
                        registro.setTipoTurno(tipoOriginal.get());
                        registro.setObservacion(null);
                        registroTurnoRepository.save(registro);
                    }
                }
                feriado.setTurnoOriginalId(null);
            }
        }

        return feriadoRepository.save(feriado);
    }

    @Transactional
    public void desmarcar(LocalDate fecha) {
        feriadoRepository.deleteByFecha(fecha);
    }
}
