package ar.com.turnero.controller;

import ar.com.turnero.dto.TurnoResponseDTO;
import ar.com.turnero.dto.AsignarTurnoRequestDTO;
import ar.com.turnero.dto.AplicarBucleRequestDTO;
import ar.com.turnero.dto.DiaCalendarioResponseDTO;
import ar.com.turnero.entities.RegistroTurno;
import ar.com.turnero.security.Seguridad;
import ar.com.turnero.service.BucleAutomaticoService;
import ar.com.turnero.service.CalendarioTurnoService;
import ar.com.turnero.service.TipoTurnoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/calendario")
@RequiredArgsConstructor
public class CalendarioTurnoController {
    private final CalendarioTurnoService calendarioTurnoService;
    private final TipoTurnoService tipoTurnoService;
    private final BucleAutomaticoService bucleAutomaticoService;

    @GetMapping("/tipos")
    public ResponseEntity<List<TurnoResponseDTO>> obtenerTiposTurno(Authentication authentication) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        List<TurnoResponseDTO> tipos = tipoTurnoService.listarPorUsuario(usuarioId)
                .stream()
                .map(TurnoResponseDTO::fromEntity)
                .toList();

        return ResponseEntity.ok(tipos);
    }

    @GetMapping("/mensual")
    public ResponseEntity<List<DiaCalendarioResponseDTO>> obtenerCalendarioMensual(
            Authentication authentication,
            @RequestParam int anio,
            @RequestParam int mes
    ) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        List<DiaCalendarioResponseDTO> dias = calendarioTurnoService
                .consultarCalendarioMensual(usuarioId, anio, mes)
                .stream()
                .map(DiaCalendarioResponseDTO::fromServiceDTO)
                .toList();

        return ResponseEntity.ok(dias);
    }

    @GetMapping("/anual")
    public ResponseEntity<List<DiaCalendarioResponseDTO>> obtenerCalendarioAnual(
            Authentication authentication,
            @RequestParam int anio
    ) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        List<DiaCalendarioResponseDTO> dias = calendarioTurnoService
                .consultarCalendarioAnual(usuarioId, anio)
                .stream()
                .map(DiaCalendarioResponseDTO::fromServiceDTO)
                .toList();

        return ResponseEntity.ok(dias);
    }

    @GetMapping("/bucle/config")
    public ResponseEntity<?> obtenerConfigBucle(Authentication authentication) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        var config = bucleAutomaticoService.obtener(usuarioId);
        if (config == null) {
            return ResponseEntity.ok(java.util.Map.of("activo", false, "configurado", false));
        }
        return ResponseEntity.ok(java.util.Map.of(
                "configurado", true,
                "activo", config.getActivo(),
                "fechaInicio", config.getFechaInicio(),
                "patronCodigos", config.getPatronCodigos(),
                "longitud", config.getPatronCodigos().split(",", -1).length
        ));
    }

    @PostMapping("/bucle/guardar")
    public ResponseEntity<?> guardarBucle(@Valid @RequestBody AplicarBucleRequestDTO request,
                                          Authentication authentication) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        try {
            var config = bucleAutomaticoService.guardarConfiguracion(
                    usuarioId, request.fechaInicio(), request.fechaFin());
            return ResponseEntity.ok(java.util.Map.of(
                    "mensaje", "Bucle guardado. Se regenerará automáticamente.",
                    "longitud", config.getPatronCodigos().split(",", -1).length
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/bucle/config")
    public ResponseEntity<?> eliminarConfigBucle(Authentication authentication,
                                                 @RequestParam(defaultValue = "true") boolean borrarTurnos) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        int turnosBorrados = bucleAutomaticoService.eliminarConfiguracion(usuarioId, borrarTurnos);
        return ResponseEntity.ok(java.util.Map.of(
                "mensaje", borrarTurnos
                        ? "Bucle y turnos generados eliminados"
                        : "Configuración del bucle eliminada",
                "turnosBorrados", turnosBorrados
        ));
    }

    @PostMapping("/bucle/activar")
    public ResponseEntity<?> activarBucle(@RequestParam boolean activo,
                                          Authentication authentication) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        try {
            bucleAutomaticoService.activar(usuarioId, activo);
            return ResponseEntity.ok(java.util.Map.of(
                    "mensaje", activo ? "Bucle activado" : "Bucle desactivado",
                    "activo", activo
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/rango")
    public ResponseEntity<?> borrarRango(Authentication authentication,
                                         @RequestParam java.time.LocalDate fechaInicio,
                                         @RequestParam java.time.LocalDate fechaFin,
                                         @RequestParam(defaultValue = "false") boolean excluir) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        try {
            int borrados = calendarioTurnoService.borrarRango(usuarioId, fechaInicio, fechaFin);
            if (excluir) {
                java.util.List<java.time.LocalDate> fechas = new java.util.ArrayList<>();
                java.time.LocalDate cursor = fechaInicio;
                while (!cursor.isAfter(fechaFin)) {
                    fechas.add(cursor);
                    cursor = cursor.plusDays(1);
                }
                bucleAutomaticoService.excluirFechas(usuarioId, fechas);
            }
            return ResponseEntity.ok(java.util.Map.of(
                    "mensaje", "Rango borrado correctamente",
                    "diasBorrados", borrados
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/patron-626262")
    public ResponseEntity<?> marcarPatron626262(Authentication authentication,
                                                @RequestParam java.time.LocalDate fechaInicio) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        try {
            int dias = calendarioTurnoService.marcarPatron626262(usuarioId, fechaInicio);
            return ResponseEntity.ok(java.util.Map.of(
                    "mensaje", "Patron 6-2-6-2-6-2 marcado",
                    "diasMarcados", dias
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/bucle")
    public ResponseEntity<?> aplicarBucle(@Valid @RequestBody AplicarBucleRequestDTO request,
                                          Authentication authentication) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        try {
            int dias = calendarioTurnoService.aplicarBucle(
                    usuarioId,
                    request.fechaInicio(),
                    request.fechaFin(),
                    request.fechaFin().getYear()
            );
            return ResponseEntity.ok(java.util.Map.of(
                    "mensaje", "Bucle aplicado correctamente",
                    "diasEscritos", dias
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/turnos")
    public ResponseEntity<?> asignarTurno(@Valid @RequestBody AsignarTurnoRequestDTO request,
                                          Authentication authentication) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        try {
            RegistroTurno guardado = calendarioTurnoService.asignarOActualizarTurno(
                    usuarioId,
                    request.tipoTurnoId(),
                    request.fecha(),
                    request.observacion()
            );
            bucleAutomaticoService.incluirFecha(usuarioId, request.fecha());

            DiaCalendarioResponseDTO respuesta = new DiaCalendarioResponseDTO(
                    guardado.getFecha(),
                    TurnoResponseDTO.fromEntity(guardado.getTipoTurno()),
                    guardado.getObservacion()
            );

            return ResponseEntity.ok(respuesta);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }
}
