package ar.com.turnero.controller;

import ar.com.turnero.security.Seguridad;
import ar.com.turnero.service.FeriadoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/feriados")
@RequiredArgsConstructor
public class FeriadoController {

    private final FeriadoService feriadoService;

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listar(
            @RequestParam LocalDate desde,
            @RequestParam LocalDate hasta
    ) {
        List<Map<String, Object>> datos = feriadoService.listar(desde, hasta).stream()
                .map(f -> Map.<String, Object>of(
                        "fecha", f.getFecha().toString(),
                        "descripcion", f.getDescripcion() == null ? "" : f.getDescripcion(),
                        "trabajado", Boolean.TRUE.equals(f.getTrabajado())))
                .toList();
        return ResponseEntity.ok(datos);
    }

    @PostMapping
    public ResponseEntity<?> marcar(
            @RequestParam LocalDate fecha,
            @RequestParam(required = false) String descripcion,
            @RequestParam(defaultValue = "false") boolean trabajado,
            Authentication authentication
    ) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        var guardado = feriadoService.marcar(fecha, descripcion, trabajado, usuarioId);
        return ResponseEntity.ok(Map.of(
                "mensaje", "Feriado marcado",
                "fecha", guardado.getFecha().toString()
        ));
    }

    @DeleteMapping
    public ResponseEntity<?> desmarcar(@RequestParam LocalDate fecha) {
        feriadoService.desmarcar(fecha);
        return ResponseEntity.ok(Map.of(
                "mensaje", "Feriado quitado",
                "fecha", fecha.toString()
        ));
    }
}
