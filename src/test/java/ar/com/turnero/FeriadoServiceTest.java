package ar.com.turnero;

import ar.com.turnero.entities.Feriado;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.repository.FeriadoRepository;
import ar.com.turnero.repository.RegistroTurnoRepository;
import ar.com.turnero.repository.TipoTurnoRepository;
import ar.com.turnero.service.FeriadoService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FeriadoServiceTest {

    private static final Long USUARIO_ID = 1L;
    private static final LocalDate FECHA = LocalDate.of(2026, 12, 25);

    private final FeriadoRepository feriadoRepo = mock(FeriadoRepository.class);
    private final RegistroTurnoRepository registroRepo = mock(RegistroTurnoRepository.class);
    private final TipoTurnoRepository tipoRepo = mock(TipoTurnoRepository.class);
    private final FeriadoService service = new FeriadoService(feriadoRepo, registroRepo, tipoRepo);

    private TipoTurno turno(Long id, String codigo, boolean laboral) {
        return TipoTurno.builder().id(id).codigo(codigo).esLaboral(laboral).build();
    }

    @Test
    void feriadoNoTrabajadoCambiaElTurnoALibreYGuardaElOriginal() {
        TipoTurno manana = turno(10L, "M", true);
        TipoTurno libre = turno(40L, "L", false);
        RegistroTurno registro = RegistroTurno.builder().fecha(FECHA).tipoTurno(manana).build();

        when(feriadoRepo.findByFecha(FECHA)).thenReturn(Optional.empty());
        when(feriadoRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(registroRepo.findByUsuarioIdAndFecha(USUARIO_ID, FECHA)).thenReturn(Optional.of(registro));
        when(tipoRepo.findByUsuarioIdAndCodigoIgnoreCase(USUARIO_ID, "L")).thenReturn(Optional.of(libre));

        Feriado feriado = service.marcar(FECHA, "Navidad", false, USUARIO_ID);

        assertEquals(false, feriado.getTrabajado());
        assertEquals(10L, feriado.getTurnoOriginalId());
        assertEquals("L", registro.getTipoTurno().getCodigo());
        assertEquals("Feriado - no trabajado", registro.getObservacion());
        verify(registroRepo).save(registro);
    }

    @Test
    void feriadoTrabajadoMantieneElTurnoYRestauraElOriginalSiEstabaLibre() {
        TipoTurno manana = turno(10L, "M", true);
        TipoTurno libre = turno(40L, "L", false);
        Feriado existente = Feriado.builder()
                .fecha(FECHA).trabajado(false).turnoOriginalId(10L).build();
        RegistroTurno registro = RegistroTurno.builder().fecha(FECHA).tipoTurno(libre).build();

        when(feriadoRepo.findByFecha(FECHA)).thenReturn(Optional.of(existente));
        when(feriadoRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(registroRepo.findByUsuarioIdAndFecha(USUARIO_ID, FECHA)).thenReturn(Optional.of(registro));
        when(tipoRepo.findByIdAndUsuarioId(10L, USUARIO_ID)).thenReturn(Optional.of(manana));

        Feriado feriado = service.marcar(FECHA, null, true, USUARIO_ID);

        assertEquals(true, feriado.getTrabajado());
        assertNull(feriado.getTurnoOriginalId());
        assertEquals("M", registro.getTipoTurno().getCodigo());
        assertNull(registro.getObservacion());
        verify(registroRepo).save(registro);
    }

    @Test
    void feriadoTrabajadoSobreUnTurnoLaboralNoLoModifica() {
        TipoTurno manana = turno(10L, "M", true);
        RegistroTurno registro = RegistroTurno.builder().fecha(FECHA).tipoTurno(manana).build();

        when(feriadoRepo.findByFecha(FECHA)).thenReturn(Optional.empty());
        when(feriadoRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(registroRepo.findByUsuarioIdAndFecha(USUARIO_ID, FECHA)).thenReturn(Optional.of(registro));

        Feriado feriado = service.marcar(FECHA, null, true, USUARIO_ID);

        assertEquals(true, feriado.getTrabajado());
        assertEquals("M", registro.getTipoTurno().getCodigo());
        assertNull(feriado.getTurnoOriginalId());
    }
}
