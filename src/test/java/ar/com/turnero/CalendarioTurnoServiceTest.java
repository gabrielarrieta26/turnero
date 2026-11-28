package ar.com.turnero;

import ar.com.turnero.entities.ConfiguracionBucle;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.entities.Usuario;
import ar.com.turnero.repository.RegistroTurnoRepository;
import ar.com.turnero.repository.TipoTurnoRepository;
import ar.com.turnero.repository.UsuarioRepository;
import ar.com.turnero.service.BucleAutomaticoService;
import ar.com.turnero.service.CalendarioTurnoService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CalendarioTurnoServiceTest {

    private static final Long USUARIO_ID = 1L;
    private static final LocalDate INICIO = LocalDate.of(2026, 11, 15);
    private static final LocalDate FIN_CICLO = INICIO.plusDays(13);
    private static final LocalDate FIN_ANIO = LocalDate.of(2026, 12, 31);

    private final RegistroTurnoRepository registroRepo = mock(RegistroTurnoRepository.class);
    private final TipoTurnoRepository tipoRepo = mock(TipoTurnoRepository.class);
    private final UsuarioRepository usuarioRepo = mock(UsuarioRepository.class);
    private final BucleAutomaticoService bucleService = mock(BucleAutomaticoService.class);
    private final CalendarioTurnoService service =
            new CalendarioTurnoService(registroRepo, tipoRepo, usuarioRepo, bucleService);

    private TipoTurno tipo(String codigo) {
        return TipoTurno.builder().id(1L).codigo(codigo).esLaboral(true).build();
    }

    private RegistroTurno registro(LocalDate fecha, TipoTurno tipo) {
        return RegistroTurno.builder().fecha(fecha).tipoTurno(tipo).build();
    }

    private void prepararMarkados(TipoTurno manana, TipoTurno noche) {
        when(usuarioRepo.findById(USUARIO_ID))
                .thenReturn(Optional.of(Usuario.builder().id(USUARIO_ID).build()));
        when(registroRepo.findByUsuarioIdAndFechaBetweenParaBucle(USUARIO_ID, INICIO, FIN_CICLO))
                .thenReturn(List.of(registro(INICIO, manana), registro(INICIO.plusDays(13), noche)));
    }

    private List<RegistroTurno> capturarGuardados() {
        List<RegistroTurno> guardados = new ArrayList<>();
        when(registroRepo.saveAll(any())).thenAnswer(inv -> {
            Iterable<RegistroTurno> iterable = inv.getArgument(0);
            iterable.forEach(guardados::add);
            return guardados;
        });
        return guardados;
    }

    @Test
    void aplicarBucleConCicloDeSieteDiasYDescansos() {
        TipoTurno manana = tipo("M");
        TipoTurno noche = tipo("N");
        prepararMarkados(manana, noche);
        when(bucleService.obtener(USUARIO_ID)).thenReturn(null);
        when(registroRepo.findByUsuarioIdAndFechaBetweenParaBucle(USUARIO_ID, INICIO, FIN_ANIO))
                .thenReturn(List.of());
        List<RegistroTurno> guardados = capturarGuardados();

        int escritos = service.aplicarBucle(USUARIO_ID, INICIO, FIN_CICLO, 2026);

        List<LocalDate> fechas = guardados.stream().map(RegistroTurno::getFecha).toList();
        assertEquals(7, escritos);
        assertTrue(fechas.contains(INICIO));
        assertTrue(fechas.contains(INICIO.plusDays(13)));
        assertFalse(fechas.contains(INICIO.plusDays(2)), "Dia de descanso del ciclo");
        assertTrue(fechas.contains(INICIO.plusDays(14)), "Siguiente ciclo");
    }

    @Test
    void aplicarBucleRespetaExclusionesYQuitaTurnosEnDiasDeDescanso() {
        TipoTurno manana = tipo("M");
        TipoTurno noche = tipo("N");
        TipoTurno libre = tipo("L");
        prepararMarkados(manana, noche);

        LocalDate excluida = INICIO.plusDays(14);
        ConfiguracionBucle config = ConfiguracionBucle.builder()
                .usuario(Usuario.builder().id(USUARIO_ID).build())
                .fechaInicio(INICIO)
                .patronCodigos("M" + ",".repeat(13) + "N")
                .activo(true)
                .fechasExcluidas(new ArrayList<>(List.of(excluida)))
                .build();
        when(bucleService.obtener(USUARIO_ID)).thenReturn(config);
        when(registroRepo.findByUsuarioIdAndFechaBetweenParaBucle(USUARIO_ID, INICIO, FIN_ANIO))
                .thenReturn(List.of(
                        registro(INICIO.plusDays(2), libre),
                        registro(excluida, manana)));
        List<RegistroTurno> guardados = capturarGuardados();
        List<RegistroTurno> borrados = new ArrayList<>();
        Mockito.doAnswer(inv -> {
            Iterable<RegistroTurno> iterable = inv.getArgument(0);
            iterable.forEach(borrados::add);
            return null;
        }).when(registroRepo).deleteAll(any());

        int escritos = service.aplicarBucle(USUARIO_ID, INICIO, FIN_CICLO, 2026);

        List<LocalDate> fechasGuardadas = guardados.stream().map(RegistroTurno::getFecha).toList();
        List<LocalDate> fechasBorradas = borrados.stream().map(RegistroTurno::getFecha).toList();
        assertEquals(6, escritos);
        assertFalse(fechasGuardadas.contains(excluida), "La fecha excluida no se reescribe");
        assertTrue(fechasBorradas.contains(INICIO.plusDays(2)), "El descanso quita el turno previo");
        assertFalse(fechasBorradas.contains(excluida), "La fecha excluida no se borra");
        verify(registroRepo).deleteAll(any());
    }
}
