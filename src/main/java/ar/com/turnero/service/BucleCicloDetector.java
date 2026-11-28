package ar.com.turnero.service;

import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.entities.TipoTurno;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/**
 * Detecta el ciclo que el usuario armo marcando dias en el calendario.
 * Con 1 o 2 turnos distintos hace falta un minimo de 2 semanas marcadas;
 * con 3 turnos distintos hace falta un minimo de 3 semanas.
 */
public final class BucleCicloDetector {

    private BucleCicloDetector() {
    }

    public record Ciclo(LocalDate inicio, LocalDate fin, int longitud, int turnosDistintos) {
    }

    public static Ciclo detectar(List<RegistroTurno> marcados) {
        if (marcados == null || marcados.isEmpty()) {
            throw new IllegalArgumentException("Marcá tu patron en el calendario antes de aplicar el bucle");
        }

        LocalDate inicio = marcados.stream()
                .map(RegistroTurno::getFecha)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElseThrow(() -> new IllegalArgumentException("No hay fechas marcadas validas"));
        LocalDate fin = marcados.stream()
                .map(RegistroTurno::getFecha)
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElseThrow(() -> new IllegalArgumentException("No hay fechas marcadas validas"));

        long longitud = ChronoUnit.DAYS.between(inicio, fin) + 1;
        long turnos = marcados.stream()
                .map(RegistroTurno::getTipoTurno)
                .filter(Objects::nonNull)
                .filter(t -> Boolean.TRUE.equals(t.getEsLaboral()))
                .map(TipoTurno::getCodigo)
                .filter(Objects::nonNull)
                .distinct()
                .count();

        int minimo = turnos >= 3 ? 21 : 14;
        if (longitud < minimo) {
            throw new IllegalArgumentException(
                    "Marcá al menos " + (minimo / 7) + " semanas completas de tu patron ("
                            + minimo + " dias) antes de aplicar el bucle. Marcaste " + longitud + " dias.");
        }

        return new Ciclo(inicio, fin, (int) longitud, (int) turnos);
    }
}