package ar.com.turnero.service;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ar.com.turnero.entities.ConfiguracionBucle;
import ar.com.turnero.entities.Usuario;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.repository.TipoTurnoRepository;
import ar.com.turnero.repository.UsuarioRepository;
import ar.com.turnero.repository.RegistroTurnoRepository;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CalendarioTurnoService {
    private final RegistroTurnoRepository registroTurnoRepository;
    private final TipoTurnoRepository tipoTurnoRepository;
    private final UsuarioRepository usuarioRepository;
    private final BucleAutomaticoService bucleAutomaticoService;

    // DTO interno simple para representar cada día del calendario
    public record DiaCalendarioDTO(
            LocalDate fecha,
            TipoTurno turnoAsignado,
            String observacion
    ) {}

    @Transactional
    public RegistroTurno asignarOActualizarTurno(
            Long usuarioId,
            Long tipoTurnoId,
            LocalDate fecha,
            String observacion
    ) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado: " + usuarioId));

        // Verifica que el tipo de turno exista y pertenezca al usuario
        TipoTurno tipoTurno = tipoTurnoRepository.findByIdAndUsuarioId(tipoTurnoId, usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Tipo de turno no válido para el usuario"));

        RegistroTurno registro = registroTurnoRepository.findByUsuarioIdAndFecha(usuarioId, fecha)
                .orElseGet(() -> RegistroTurno.builder()
                        .usuario(usuario)
                        .fecha(fecha)
                        .build());

        registro.setTipoTurno(tipoTurno);
        if (observacion != null) {
            registro.setObservacion(observacion);
        }

        return registroTurnoRepository.save(registro);
    }

    /**
     * Borra todas las asignaciones del usuario en un rango de fechas.
     *
     * @return cantidad de registros borrados.
     */
    @Transactional
    public int borrarRango(Long usuarioId, LocalDate fechaInicio, LocalDate fechaFin) {
        if (fechaInicio.isAfter(fechaFin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la de fin");
        }
        return registroTurnoRepository.deleteByUsuarioIdAndFechaBetweenBulk(
                usuarioId, fechaInicio, fechaFin);
    }

    /**
     * Marca el patron clasico 6M-2L-6T-2L-6N-2L (24 dias) desde una fecha dada.
     * Busca los tipos por codigo para no depender de IDs hardcodeados.
     *
     * @return cantidad de dias marcados.
     */
    @Transactional
    public int marcarPatron626262(Long usuarioId, LocalDate fechaInicio) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado: " + usuarioId));

        Map<String, TipoTurno> tiposPorCodigo = tipoTurnoRepository.findByUsuarioIdOrderByIdAsc(usuarioId)
                .stream()
                .collect(Collectors.toMap(t -> t.getCodigo().toUpperCase(), t -> t));

        String[] codigos = new String[24];
        llenar(codigos, 0, 6, "M");
        llenar(codigos, 6, 2, "L");
        llenar(codigos, 8, 6, "T");
        llenar(codigos, 14, 2, "L");
        llenar(codigos, 16, 6, "N");
        llenar(codigos, 22, 2, "L");

        LocalDate fin = fechaInicio.plusDays(23);
        Map<LocalDate, RegistroTurno> existentes = registroTurnoRepository
                .findByUsuarioIdAndFechaBetweenParaBucle(usuarioId, fechaInicio, fin)
                .stream()
                .collect(Collectors.toMap(RegistroTurno::getFecha, r -> r));

        List<RegistroTurno> aGuardar = new ArrayList<>();
        for (int i = 0; i < codigos.length; i++) {
            TipoTurno tipo = tiposPorCodigo.get(codigos[i]);
            if (tipo == null) {
                throw new IllegalArgumentException("Falta el tipo de turno con codigo " + codigos[i]);
            }
            LocalDate fecha = fechaInicio.plusDays(i);
            RegistroTurno registro = existentes.get(fecha);
            if (registro == null) {
                registro = RegistroTurno.builder()
                        .usuario(usuario)
                        .fecha(fecha)
                        .build();
            }
            registro.setTipoTurno(tipo);
            aGuardar.add(registro);
        }

        registroTurnoRepository.saveAll(aGuardar);
        bucleAutomaticoService.limpiarExclusiones(usuarioId);
        return aGuardar.size();
    }

    private void llenar(String[] destino, int desde, int cantidad, String codigo) {
        for (int i = 0; i < cantidad; i++) {
            destino[desde + i] = codigo;
        }
    }

    /**
     * Aplica un bucle: detecta automaticamente el patron que el usuario marco
     * dentro del rango pedido (desde la primera hasta la ultima fecha marcada)
     * y lo replica hasta el 31 de diciembre del anio indicado.
     * Requiere 2 semanas marcadas si hay 1 o 2 turnos, o 3 semanas si hay 3.
     * Los dias sin marcar dentro del patron quedan libres. Respeta las fechas
     * que el usuario excluyo a proposito.
     *
     * @return cantidad de dias con turno escritos.
     */
    @Transactional
    public int aplicarBucle(Long usuarioId, LocalDate fechaInicio, LocalDate fechaFin, int anioFin) {
        if (fechaInicio.isAfter(fechaFin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la de fin");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado: " + usuarioId));

        // 1) Leemos el patron marcado (fecha -> tipo de turno) y detectamos su ciclo.
        List<RegistroTurno> marcados = registroTurnoRepository
                .findByUsuarioIdAndFechaBetweenParaBucle(usuarioId, fechaInicio, fechaFin);
        BucleCicloDetector.Ciclo ciclo = BucleCicloDetector.detectar(marcados);
        LocalDate inicioCiclo = ciclo.inicio();
        int longitudCiclo = ciclo.longitud();

        List<TipoTurno> patron = new ArrayList<>();
        for (int i = 0; i < longitudCiclo; i++) {
            patron.add(null);
        }
        for (RegistroTurno r : marcados) {
            int indice = (int) java.time.temporal.ChronoUnit.DAYS.between(inicioCiclo, r.getFecha());
            if (indice >= 0 && indice < longitudCiclo) {
                patron.set(indice, r.getTipoTurno());
            }
        }

        // Los dias sin marcar del ciclo son dias de descanso: quedan sin turno.
        // Aplicar el bucle a mano reconstruye todo el patron desde la fecha marcada,
        // por eso se limpian las exclusiones que hubiera de bucle anterior.
        bucleAutomaticoService.limpiarExclusiones(usuarioId);
        ConfiguracionBucle config = bucleAutomaticoService.obtener(usuarioId);
        List<LocalDate> excluidas = config != null && config.getFechasExcluidas() != null
                ? config.getFechasExcluidas() : List.of();

        // 2) Construimos todos los registros destino en memoria.
        LocalDate fin = LocalDate.of(anioFin, 12, 31);
        LocalDate cursor = inicioCiclo;
        Map<LocalDate, RegistroTurno> existentes = registroTurnoRepository
                .findByUsuarioIdAndFechaBetweenParaBucle(usuarioId, inicioCiclo, fin)
                .stream()
                .collect(Collectors.toMap(RegistroTurno::getFecha, r -> r));

        List<RegistroTurno> aGuardar = new ArrayList<>();
        List<RegistroTurno> aBorrar = new ArrayList<>();
        while (!cursor.isAfter(fin)) {
            if (!excluidas.contains(cursor)) {
                long offset = java.time.temporal.ChronoUnit.DAYS.between(inicioCiclo, cursor);
                int indice = (int) (offset % longitudCiclo);
                TipoTurno tipo = patron.get(indice);

                RegistroTurno registro = existentes.get(cursor);
                if (tipo == null) {
                    // Dia de descanso del ciclo: si tenia turno, lo quitamos.
                    if (registro != null) {
                        aBorrar.add(registro);
                    }
                } else {
                    if (registro == null) {
                        registro = RegistroTurno.builder()
                                .usuario(usuario)
                                .fecha(cursor)
                                .build();
                    }
                    registro.setTipoTurno(tipo);
                    aGuardar.add(registro);
                }
            }
            cursor = cursor.plusDays(1);
        }

        if (!aBorrar.isEmpty()) {
            registroTurnoRepository.deleteAll(aBorrar);
        }
        registroTurnoRepository.saveAll(aGuardar);
        return aGuardar.size();
    }

    public List<DiaCalendarioDTO> consultarCalendarioMensual(Long usuarioId, int anio, int mes) {
        YearMonth yearMonth = YearMonth.of(anio, mes);
        LocalDate inicio = yearMonth.atDay(1);
        LocalDate fin = yearMonth.atEndOfMonth();

        bucleAutomaticoService.regenerarVacios(usuarioId, inicio, fin);
        return construirDiasEnRango(usuarioId, inicio, fin);
    }

    public List<DiaCalendarioDTO> consultarCalendarioAnual(Long usuarioId, int anio) {
        Year year = Year.of(anio);
        LocalDate inicio = year.atDay(1);
        LocalDate fin = year.atMonth(12).atEndOfMonth();

        bucleAutomaticoService.regenerarVacios(usuarioId, inicio, fin);
        return construirDiasEnRango(usuarioId, inicio, fin);
    }

    private List<DiaCalendarioDTO> construirDiasEnRango(Long usuarioId, LocalDate inicio, LocalDate fin) {
        Map<LocalDate, RegistroTurno> registrosPorFecha = registroTurnoRepository
                .findByUsuarioIdAndFechaBetweenWithTipoTurno(usuarioId, inicio, fin)
                .stream()
                .collect(Collectors.toMap(RegistroTurno::getFecha, r -> r));

        List<DiaCalendarioDTO> dias = new ArrayList<>();
        LocalDate cursor = inicio;
        while (!cursor.isAfter(fin)) {
            RegistroTurno reg = registrosPorFecha.get(cursor);
            dias.add(new DiaCalendarioDTO(
                    cursor,
                    reg != null ? reg.getTipoTurno() : null,
                    reg != null ? reg.getObservacion() : null
            ));
            cursor = cursor.plusDays(1);
        }

        return dias;
    }
}
