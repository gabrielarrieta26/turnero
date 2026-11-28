package ar.com.turnero.service;

import ar.com.turnero.entities.ConfiguracionBucle;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.entities.Usuario;
import ar.com.turnero.repository.ConfiguracionBucleRepository;
import ar.com.turnero.repository.RegistroTurnoRepository;
import ar.com.turnero.repository.TipoTurnoRepository;
import ar.com.turnero.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BucleAutomaticoService {

    private final ConfiguracionBucleRepository configuracionRepository;
    private final RegistroTurnoRepository registroTurnoRepository;
    private final TipoTurnoRepository tipoTurnoRepository;
    private final UsuarioRepository usuarioRepository;

    /**
     * Guarda (o actualiza) el patron que el usuario marco en el calendario.
     * Los dias del ciclo que queden sin marcar se guardan como vacios: se
     * respetan como dias de descanso y el bucle no los rellena.
     */
    @Transactional
    public ConfiguracionBucle guardarConfiguracion(Long usuarioId, LocalDate fechaInicio, LocalDate fechaFin) {
        if (fechaInicio.isAfter(fechaFin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la de fin");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado: " + usuarioId));

        List<RegistroTurno> marcados = registroTurnoRepository
                .findByUsuarioIdAndFechaBetweenParaBucle(usuarioId, fechaInicio, fechaFin);
        BucleCicloDetector.Ciclo ciclo = BucleCicloDetector.detectar(marcados);
        LocalDate inicioCiclo = ciclo.inicio();
        int longitud = ciclo.longitud();

        String[] codigos = new String[longitud];
        Arrays.fill(codigos, "");
        for (RegistroTurno r : marcados) {
            int i = (int) ChronoUnit.DAYS.between(inicioCiclo, r.getFecha());
            if (i >= 0 && i < longitud && r.getTipoTurno() != null) {
                codigos[i] = r.getTipoTurno().getCodigo();
            }
        }

        ConfiguracionBucle config = configuracionRepository.findByUsuarioId(usuarioId)
                .orElseGet(() -> ConfiguracionBucle.builder().usuario(usuario).build());
        config.setFechaInicio(inicioCiclo);
        config.setPatronCodigos(String.join(",", codigos));
        config.setActivo(true);
        return configuracionRepository.save(config);
    }

    /** Marca dias para que el bucle automatico no los rellene nunca mas. */
    @Transactional
    public void excluirFechas(Long usuarioId, List<LocalDate> fechas) {
        ConfiguracionBucle config = configuracionRepository.findByUsuarioId(usuarioId).orElse(null);
        if (config == null || fechas == null || fechas.isEmpty()) {
            return;
        }
        if (config.getFechasExcluidas() == null) {
            config.setFechasExcluidas(new ArrayList<>());
        }
        for (LocalDate fecha : fechas) {
            if (!config.getFechasExcluidas().contains(fecha)) {
                config.getFechasExcluidas().add(fecha);
            }
        }
        configuracionRepository.save(config);
    }

    /** Limpia todas las exclusiones: se usa cuando el usuario reaplica el bucle desde cero. */
    @Transactional
    public void limpiarExclusiones(Long usuarioId) {
        ConfiguracionBucle config = configuracionRepository.findByUsuarioId(usuarioId).orElse(null);
        if (config == null || config.getFechasExcluidas() == null) {
            return;
        }
        config.getFechasExcluidas().clear();
        configuracionRepository.save(config);
    }

    /** Quita la exclusion de un dia (para volver a permitir el bucle ahi). */
    @Transactional
    public void incluirFecha(Long usuarioId, LocalDate fecha) {
        ConfiguracionBucle config = configuracionRepository.findByUsuarioId(usuarioId).orElse(null);
        if (config == null) {
            return;
        }
        if (config.getFechasExcluidas() != null) {
            config.getFechasExcluidas().remove(fecha);
        }
        configuracionRepository.save(config);
    }

    /** Activa o desactiva el bucle sin borrar el patron guardado. */
    @Transactional
    public void activar(Long usuarioId, boolean activo) {
        ConfiguracionBucle config = configuracionRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("No hay un bucle guardado para este usuario"));
        config.setActivo(activo);
        configuracionRepository.save(config);
    }

    public ConfiguracionBucle obtener(Long usuarioId) {
        return configuracionRepository.findByUsuarioId(usuarioId).orElse(null);
    }

    /**
     * Borra por completo el bucle guardado: patrón, estado y fechas excluidas.
     * Si borrarTurnos es true, también elimina las asignaciones desde el inicio
     * del ciclo en adelante, para dejar limpio el terreno antes de cambiar el patrón.
     *
     * @return cantidad de turnos eliminados.
     */
    @Transactional
    public int eliminarConfiguracion(Long usuarioId, boolean borrarTurnos) {
        ConfiguracionBucle config = configuracionRepository.findByUsuarioId(usuarioId).orElse(null);
        if (config == null) {
            return 0;
        }

        int turnosBorrados = 0;
        if (borrarTurnos && config.getFechaInicio() != null) {
            turnosBorrados = registroTurnoRepository.deleteByUsuarioIdAndFechaBetweenBulk(
                    usuarioId, config.getFechaInicio(), LocalDate.MAX);
        }
        configuracionRepository.delete(config);
        return turnosBorrados;
    }

    private String[] codigosDelPatron(ConfiguracionBucle config) {
        String patron = config.getPatronCodigos();
        if (patron == null || patron.isBlank()) {
            return new String[0];
        }
        return patron.split(",", -1);
    }

    /**
     * Rellena con el patron guardado SOLO los dias vacios del rango pedido.
     * Los dias que el usuario marco manualmente no se tocan.
     *
     * @return cantidad de dias generados automaticamente.
     */
    @Transactional
    public int regenerarVacios(Long usuarioId, LocalDate desde, LocalDate hasta) {
        ConfiguracionBucle config = configuracionRepository.findByUsuarioId(usuarioId).orElse(null);
        if (config == null || !Boolean.TRUE.equals(config.getActivo())) {
            return 0;
        }

        String[] codigos = codigosDelPatron(config);
        if (codigos.length == 0) {
            return 0;
        }
        List<LocalDate> excluidas = config.getFechasExcluidas() == null
                ? List.of() : config.getFechasExcluidas();

        Map<String, TipoTurno> tiposPorCodigo = tipoTurnoRepository.findByUsuarioIdOrderByIdAsc(usuarioId)
                .stream()
                .collect(Collectors.toMap(t -> t.getCodigo().toUpperCase(), t -> t));

        // Traemos los registros existentes para no sobrescribirlos.
        Map<LocalDate, RegistroTurno> existentes = registroTurnoRepository
                .findByUsuarioIdAndFechaBetweenParaBucle(usuarioId, desde, hasta)
                .stream()
                .collect(Collectors.toMap(RegistroTurno::getFecha, r -> r));

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado: " + usuarioId));

        List<RegistroTurno> aGuardar = new ArrayList<>();
        LocalDate cursor = desde;
        while (!cursor.isAfter(hasta)) {
            if (!cursor.isBefore(config.getFechaInicio())
                    && !existentes.containsKey(cursor)
                    && !excluidas.contains(cursor)) {
                long offset = ChronoUnit.DAYS.between(config.getFechaInicio(), cursor);
                int indice = (int) Math.floorMod(offset, codigos.length);
                TipoTurno tipo = tiposPorCodigo.get(codigos[indice].toUpperCase());
                if (tipo != null) {
                    aGuardar.add(RegistroTurno.builder()
                            .usuario(usuario)
                            .fecha(cursor)
                            .tipoTurno(tipo)
                            .build());
                }
            }
            cursor = cursor.plusDays(1);
        }

        registroTurnoRepository.saveAll(aGuardar);
        return aGuardar.size();
    }
}
