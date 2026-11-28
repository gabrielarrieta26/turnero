package ar.com.turnero.controller;

import ar.com.turnero.dto.CalcularSueldoRequestDTO;
import ar.com.turnero.dto.CalcularSueldoResponseDTO;
import ar.com.turnero.security.Seguridad;
import ar.com.turnero.service.SueldoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sueldo")
@RequiredArgsConstructor
public class SueldoController {

    private final SueldoService sueldoService;

    @PostMapping("/calcular")
    public ResponseEntity<?> calcular(@Valid @RequestBody CalcularSueldoRequestDTO request,
                                      Authentication authentication) {
        Long usuarioId = Seguridad.usuarioId(authentication);
        CalcularSueldoRequestDTO seguro = new CalcularSueldoRequestDTO(
                usuarioId,
                request.fechaInicio(),
                request.fechaFin(),
                request.valorHora(),
                request.antiguedadAnios(),
                request.porcentajeNocturnidad(),
                request.descuentoPorcentaje(),
                request.bonoAdicional(),
                request.horasFeriado()
        );
        try {
            CalcularSueldoResponseDTO resultado = sueldoService.calcular(seguro);
            return ResponseEntity.ok(resultado);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }
}
