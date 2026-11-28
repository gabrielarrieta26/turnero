package ar.com.turnero;

import ar.com.turnero.entities.ConfiguracionBucle;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.entities.Usuario;
import ar.com.turnero.repository.ConfiguracionBucleRepository;
import ar.com.turnero.repository.RegistroTurnoRepository;
import ar.com.turnero.repository.TipoTurnoRepository;
import ar.com.turnero.repository.UsuarioRepository;
import ar.com.turnero.service.BucleAutomaticoService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BucleAutomaticoServiceTest {

    private static final Long USUARIO_ID = 1L;

    private final ConfiguracionBucleRepository configRepo = mock(ConfiguracionBucleRepository.class);
    private final RegistroTurnoRepository registroRepo = mock(RegistroTurnoRepository.class);
    private final TipoTurnoRepository tipoRepo = mock(TipoTurnoRepository.class);
    private final UsuarioRepository usuarioRepo = mock(UsuarioRepository.class);
    private final BucleAutomaticoService service =
            new BucleAutomaticoService(configRepo, registroRepo, tipoRepo, usuarioRepo);

    private TipoTurno tipo(String codigo) {
        return TipoTurno.builder().id(1L).codigo(codigo).esLaboral(true).build();
    }

    private RegistroTurno registro(LocalDate fecha, TipoTurno tipo) {
        return RegistroTurno.builder().fecha(fecha).tipoTurno(tipo).build();
    }

    private void prepararUsuario() {
        when(usuarioRepo.findById(USUARIO_ID))
                .thenReturn(Optional.of(Usuario.builder().id(USUARIO_ID).build()));
    }

    @Test
    void guardarConfiguracionDetectaElCicloDeDosSemanas() {
        LocalDate inicio = LocalDate.of(2026, 11, 15);
        LocalDate fin = inicio.plusDays(13);
        TipoTurno manana = tipo("M");
        TipoTurno noche = tipo("N");
        prepararUsuario();
        when(registroRepo.findByUsuarioIdAndFechaBetweenParaBucle(USUARIO_ID, inicio, fin))
                .thenReturn(List.of(registro(inicio, manana), registro(fin, noche)));
        when(configRepo.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.empty());
        when(configRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ConfiguracionBucle config = service.guardarConfiguracion(USUARIO_ID, inicio, fin);

        assertEquals(inicio, config.getFechaInicio());
        assertEquals("M" + ",".repeat(13) + "N", config.getPatronCodigos());
        assertEquals(14, config.getPatronCodigos().split(",", -1).length);
    }

    @Test
    void guardarConfiguracionRechazaMenosDeDosSemanas() {
        LocalDate inicio = LocalDate.of(2026, 11, 15);
        LocalDate fin = inicio.plusDays(6);
        prepararUsuario();
        when(registroRepo.findByUsuarioIdAndFechaBetweenParaBucle(USUARIO_ID, inicio, fin))
                .thenReturn(List.of(registro(inicio, tipo("M")),
                        registro(inicio.plusDays(1), tipo("N"))));

        assertThrows(IllegalArgumentException.class,
                () -> service.guardarConfiguracion(USUARIO_ID, inicio, fin));
    }

    @Test
    void regenerarVaciosNoTocaFechasAnterioresAlInicioNiLosDiasDeDescanso() {
        LocalDate inicio = LocalDate.of(2026, 11, 15);
        LocalDate desde = inicio.minusDays(14);
        LocalDate hasta = inicio.plusDays(15);
        ConfiguracionBucle config = ConfiguracionBucle.builder()
                .usuario(Usuario.builder().id(USUARIO_ID).build())
                .fechaInicio(inicio)
                .patronCodigos("M,,N")
                .activo(true)
                .fechasExcluidas(new ArrayList<>())
                .build();
        List<RegistroTurno> guardados = new ArrayList<>();
        prepararUsuario();
        when(configRepo.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.of(config));
        when(tipoRepo.findByUsuarioIdOrderByIdAsc(USUARIO_ID)).thenReturn(List.of(
                tipo("M"), tipo("N"), tipo("L")));
        when(registroRepo.findByUsuarioIdAndFechaBetweenParaBucle(USUARIO_ID, desde, hasta))
                .thenReturn(List.of());
        when(registroRepo.saveAll(any())).thenAnswer(inv -> {
            Iterable<RegistroTurno> iterable = inv.getArgument(0);
            iterable.forEach(guardados::add);
            return guardados;
        });

        int generados = service.regenerarVacios(USUARIO_ID, desde, hasta);

        List<LocalDate> fechas = guardados.stream().map(RegistroTurno::getFecha).toList();
        assertEquals(11, generados);
        assertFalse(fechas.contains(inicio.minusDays(1)));
        assertFalse(fechas.contains(inicio.plusDays(1)));
        assertTrue(fechas.contains(inicio));
        assertTrue(fechas.contains(inicio.plusDays(2)));
    }

    @Test
    void eliminarConfiguracionBorraElBucleYLosTurnosDesdeElInicio() {
        LocalDate inicio = LocalDate.of(2026, 11, 15);
        ConfiguracionBucle config = ConfiguracionBucle.builder()
                .usuario(Usuario.builder().id(USUARIO_ID).build())
                .fechaInicio(inicio)
                .patronCodigos("M,N")
                .activo(true)
                .build();
        when(configRepo.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.of(config));
        when(registroRepo.deleteByUsuarioIdAndFechaBetweenBulk(USUARIO_ID, inicio, LocalDate.MAX))
                .thenReturn(37);

        int borrados = service.eliminarConfiguracion(USUARIO_ID, true);

        assertEquals(37, borrados);
        verify(registroRepo).deleteByUsuarioIdAndFechaBetweenBulk(USUARIO_ID, inicio, LocalDate.MAX);
        verify(configRepo).delete(config);
    }
}