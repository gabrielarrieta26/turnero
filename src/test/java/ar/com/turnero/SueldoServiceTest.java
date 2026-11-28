package ar.com.turnero;

import ar.com.turnero.dto.CalcularSueldoRequestDTO;
import ar.com.turnero.dto.CalcularSueldoResponseDTO;
import ar.com.turnero.entities.Feriado;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.repository.FeriadoRepository;
import ar.com.turnero.repository.RegistroTurnoRepository;
import ar.com.turnero.service.SueldoService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SueldoServiceTest {

    private static final LocalDate DESDE = LocalDate.of(2026, 11, 1);
    private static final LocalDate HASTA = LocalDate.of(2026, 11, 30);

    private TipoTurno turno(String codigo, String nombre, LocalTime inicio, LocalTime fin, boolean laboral) {
        return TipoTurno.builder().codigo(codigo).nombre(nombre).esLaboral(laboral)
                .horaInicio(inicio).horaFin(fin)
                .horasTotales(laboral ? new BigDecimal("8.00") : BigDecimal.ZERO)
                .build();
    }

    private CalcularSueldoRequestDTO request(BigDecimal horasFeriado) {
        return new CalcularSueldoRequestDTO(
                1L, DESDE, HASTA,
                new BigDecimal("1000"), 5, new BigDecimal("13"),
                new BigDecimal("10"), new BigDecimal("5000"), horasFeriado);
    }

    @Test
    void calculaSueldoConAntiguedadYNocturnidadPorFranja() {
        RegistroTurnoRepository repo = mock(RegistroTurnoRepository.class);
        FeriadoRepository feriados = mock(FeriadoRepository.class);
        SueldoService service = new SueldoService(repo, feriados);

        TipoTurno manana = turno("M", "Mañana", LocalTime.of(6, 0), LocalTime.of(14, 0), true);
        TipoTurno tarde = turno("T", "Tarde", LocalTime.of(14, 0), LocalTime.of(22, 0), true);
        TipoTurno noche = turno("N", "Noche", LocalTime.of(22, 0), LocalTime.of(6, 0), true);

        List<RegistroTurno> registros = new ArrayList<>();
        for (int i = 0; i < 12; i++) registros.add(RegistroTurno.builder().tipoTurno(manana).build());
        for (int i = 0; i < 6; i++) registros.add(RegistroTurno.builder().tipoTurno(tarde).build());
        for (int i = 0; i < 6; i++) registros.add(RegistroTurno.builder().tipoTurno(noche).build());
        when(repo.findByUsuarioIdAndFechaBetweenWithTipoTurno(eq(1L), any(), any()))
                .thenReturn(registros);

        CalcularSueldoResponseDTO r = service.calcular(request(BigDecimal.ZERO));

        assertEquals(new BigDecimal("192.00"), r.horasTotales());
        assertEquals(new BigDecimal("54.00"), r.horasNocturnas());
        assertEquals(new BigDecimal("1130.00"), r.valorHoraNocturno());
        assertEquals(new BigDecimal("199020.00"), r.subtotalTurnos());
        assertEquals(BigDecimal.ZERO.setScale(2), r.pagoFeriado());
        assertEquals(new BigDecimal("9951.00"), r.adicionalAntiguedad());
        assertEquals(new BigDecimal("213971.00"), r.sueldoBruto());
        assertEquals(new BigDecimal("192573.90"), r.sueldoNeto());
    }

    @Test
    void sumaLasHorasFeriadoCargadasAlValorHoraNormal() {
        RegistroTurnoRepository repo = mock(RegistroTurnoRepository.class);
        FeriadoRepository feriados = mock(FeriadoRepository.class);
        SueldoService service = new SueldoService(repo, feriados);

        TipoTurno manana = turno("M", "Mañana", LocalTime.of(6, 0), LocalTime.of(14, 0), true);
        List<RegistroTurno> registros = new ArrayList<>();
        for (int i = 0; i < 12; i++) registros.add(RegistroTurno.builder().tipoTurno(manana).build());
        when(repo.findByUsuarioIdAndFechaBetweenWithTipoTurno(eq(1L), any(), any()))
                .thenReturn(registros);
        when(feriados.findAllByFechaBetweenOrderByFechaAsc(DESDE, HASTA))
                .thenReturn(List.of(Feriado.builder().fecha(LocalDate.of(2026, 11, 25)).build()));

        CalcularSueldoResponseDTO r = service.calcular(request(new BigDecimal("8")));

        assertEquals(1, r.diasFeriados());
        assertEquals(new BigDecimal("96000.00"), r.subtotalTurnos());
        assertEquals(new BigDecimal("8000.00"), r.pagoFeriado());
        assertEquals(new BigDecimal("104000.00"), r.subtotalConFeriado());
        assertEquals(new BigDecimal("5200.00"), r.adicionalAntiguedad());
        assertEquals(new BigDecimal("114200.00"), r.sueldoBruto()); // 104000 + 5200 antigüedad + 5000 bono
        assertEquals(new BigDecimal("102780.00"), r.sueldoNeto());
    }

    @Test
    void elFeriadoNoTrabajadoQuedaComoLibreYNoGeneraHorasLaborales() {
        RegistroTurnoRepository repo = mock(RegistroTurnoRepository.class);
        FeriadoRepository feriados = mock(FeriadoRepository.class);
        SueldoService service = new SueldoService(repo, feriados);

        LocalDate fechaFeriado = LocalDate.of(2026, 11, 25);
        TipoTurno libre = turno("L", "Libre", null, null, false);
        TipoTurno manana = turno("M", "Mañana", LocalTime.of(6, 0), LocalTime.of(14, 0), true);
        when(feriados.findAllByFechaBetweenOrderByFechaAsc(DESDE, HASTA))
                .thenReturn(List.of(Feriado.builder().fecha(fechaFeriado).build()));
        when(repo.findByUsuarioIdAndFechaBetweenWithTipoTurno(eq(1L), any(), any()))
                .thenReturn(List.of(
                        RegistroTurno.builder().fecha(fechaFeriado).tipoTurno(libre).build(),
                        RegistroTurno.builder().fecha(fechaFeriado.plusDays(1)).tipoTurno(manana).build()));

        CalcularSueldoResponseDTO r = service.calcular(request(new BigDecimal("8")));

        assertEquals(1, r.diasLaborales()); // el día del feriado cuenta como Libre
        assertEquals(1, r.diasFeriados());
        assertEquals(new BigDecimal("8.00"), r.horasTotales());
        assertEquals(new BigDecimal("8000.00"), r.subtotalTurnos());
        assertEquals(new BigDecimal("8000.00"), r.pagoFeriado());
        assertEquals(new BigDecimal("21800.00"), r.sueldoBruto());
        assertEquals(new BigDecimal("19620.00"), r.sueldoNeto());
        assertEquals(1, r.detalle().size());
        assertEquals("M", r.detalle().get(0).codigo());
    }
}
