package ar.com.turnero.service;

import ar.com.turnero.dto.CalcularSueldoRequestDTO;
import ar.com.turnero.dto.CalcularSueldoResponseDTO;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.entities.TipoTurno;
import ar.com.turnero.repository.FeriadoRepository;
import ar.com.turnero.repository.RegistroTurnoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SueldoService {

    private final RegistroTurnoRepository registroTurnoRepository;
    private final FeriadoRepository feriadoRepository;

    private static final BigDecimal CIEN = new BigDecimal("100");
    private static final BigDecimal UNO = BigDecimal.ONE;

    // Franja nocturna convencional en fábricas: 21:00 -> 06:00
    private static final LocalTime INICIO_NOCHE = LocalTime.of(21, 0);
    private static final LocalTime FIN_NOCHE = LocalTime.of(6, 0);

    @Transactional(readOnly = true)
    public CalcularSueldoResponseDTO calcular(CalcularSueldoRequestDTO req) {
        if (req.fechaInicio().isAfter(req.fechaFin())) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la de fin");
        }

        // Valor hora nocturno = valor hora + el porcentaje de recargo configurado (13% por defecto)
        BigDecimal valorHoraNocturno = redondear(req.valorHora().multiply(
                UNO.add(req.porcentajeNocturnidad().divide(CIEN, 6, RoundingMode.HALF_UP))));

        int diasFeriados = feriadoRepository
                .findAllByFechaBetweenOrderByFechaAsc(req.fechaInicio(), req.fechaFin()).size();

        List<RegistroTurno> registros = registroTurnoRepository
                .findByUsuarioIdAndFechaBetweenWithTipoTurno(
                        req.usuarioId(), req.fechaInicio(), req.fechaFin());

        BigDecimal horasTotales = BigDecimal.ZERO;
        BigDecimal horasNocturnas = BigDecimal.ZERO;
        BigDecimal subtotalTurnos = BigDecimal.ZERO;
        int diasLaborales = 0;

        Map<String, CalcularSueldoResponseDTO.DetalleTurnoDTO> acumulado = new LinkedHashMap<>();

        for (RegistroTurno r : registros) {
            TipoTurno tipo = r.getTipoTurno();
            if (tipo == null || !Boolean.TRUE.equals(tipo.getEsLaboral())) {
                continue; // Libre no se paga (así queda el feriado que no se trabajó)
            }

            BigDecimal horasTurno = tipo.getHorasTotales() != null ? tipo.getHorasTotales() : BigDecimal.ZERO;
            BigDecimal nocturnasDelTurno = calcularHorasNocturnas(tipo);

            horasTotales = horasTotales.add(horasTurno);
            horasNocturnas = horasNocturnas.add(nocturnasDelTurno);
            diasLaborales++;

            // Las horas nocturnas se pagan al valor nocturno; el resto al valor normal.
            BigDecimal horasDiurnas = horasTurno.subtract(nocturnasDelTurno);
            if (horasDiurnas.signum() < 0) {
                horasDiurnas = BigDecimal.ZERO;
            }
            subtotalTurnos = subtotalTurnos
                    .add(horasDiurnas.multiply(req.valorHora()))
                    .add(nocturnasDelTurno.multiply(valorHoraNocturno));

            String codigo = tipo.getCodigo();
            var previo = acumulado.get(codigo);
            if (previo == null) {
                acumulado.put(codigo, new CalcularSueldoResponseDTO.DetalleTurnoDTO(
                        codigo, tipo.getNombre(), 1, horasTurno));
            } else {
                acumulado.put(codigo, new CalcularSueldoResponseDTO.DetalleTurnoDTO(
                        codigo, previo.nombre(), previo.dias() + 1, previo.horas().add(horasTurno)));
            }
        }
        subtotalTurnos = redondear(subtotalTurnos);

        // Horas feriado: el usuario carga cuántas horas le pagaron, al valor/hora normal (diurno).
        // Se suman aparte y no se descuentan de los turnos trabajados.
        BigDecimal pagoFeriado = redondear(req.horasFeriado().multiply(req.valorHora()));
        BigDecimal subtotalConFeriado = redondear(subtotalTurnos.add(pagoFeriado));

        // Antigüedad: 1% del sueldo por cada año trabajado.
        BigDecimal porcentajeAntiguedad = BigDecimal.valueOf(req.antiguedadAnios());
        BigDecimal adicionalAntiguedad = redondear(
                subtotalConFeriado.multiply(porcentajeAntiguedad).divide(CIEN, 2, RoundingMode.HALF_UP));

        BigDecimal bruto = redondear(
                subtotalConFeriado.add(adicionalAntiguedad).add(req.bonoAdicional()));
        BigDecimal descuento = redondear(bruto.multiply(req.descuentoPorcentaje())
                .divide(CIEN, 2, RoundingMode.HALF_UP));
        BigDecimal neto = redondear(bruto.subtract(descuento));

        long diasRango = java.time.temporal.ChronoUnit.DAYS.between(
                req.fechaInicio(), req.fechaFin()) + 1;

        return new CalcularSueldoResponseDTO(
                (int) diasRango,
                diasLaborales,
                diasFeriados,
                redondear(horasTotales),
                redondear(horasNocturnas),
                redondear(req.valorHora()),
                valorHoraNocturno,
                subtotalTurnos,
                redondear(req.horasFeriado()),
                pagoFeriado,
                subtotalConFeriado,
                BigDecimal.ZERO, // recargo ya incluido en el valor hora nocturno
                adicionalAntiguedad,
                req.bonoAdicional(),
                bruto,
                descuento,
                neto,
                new ArrayList<>(acumulado.values())
        );
    }

    /**
     * Calcula cuántas horas de un turno caen dentro de la franja 21:00 - 06:00.
     * Soporta turnos que cruzan la medianoche (ej. 22:00 -> 06:00).
     */
    private BigDecimal calcularHorasNocturnas(TipoTurno tipo) {
        LocalTime inicio = tipo.getHoraInicio();
        LocalTime fin = tipo.getHoraFin();
        if (inicio == null || fin == null) {
            // Si no hay horario, usamos el campo guardado como fallback.
            return tipo.getHorasNocturnas() != null ? tipo.getHorasNocturnas() : BigDecimal.ZERO;
        }

        BigDecimal totalHoras = tipo.getHorasTotales() != null ? tipo.getHorasTotales() : BigDecimal.ZERO;
        long minutosNocturnos = 0;

        long inicioMin = inicio.toSecondOfDay() / 60L;
        long finMin = fin.toSecondOfDay() / 60L;
        if (finMin <= inicioMin) {
            finMin += 24 * 60;
        }
        long duracionMin = finMin - inicioMin;

        long inicioNocheMin = INICIO_NOCHE.toSecondOfDay() / 60L;
        long finNocheMin = FIN_NOCHE.toSecondOfDay() / 60L;
        for (long minuto = inicioMin; minuto < finMin; minuto++) {
            long minutoDelDia = minuto % (24 * 60);
            if (minutoDelDia >= inicioNocheMin || minutoDelDia < finNocheMin) {
                minutosNocturnos++;
            }
        }

        if (duracionMin == 0 || totalHoras.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return redondear(totalHoras.multiply(BigDecimal.valueOf(minutosNocturnos))
                .divide(BigDecimal.valueOf(duracionMin), 2, RoundingMode.HALF_UP));
    }

    private BigDecimal redondear(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
