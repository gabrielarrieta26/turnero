package ar.com.turnero.controller;

import ar.com.turnero.security.Seguridad;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import java.time.LocalDate;

@Controller
public class VistaController {

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/")
    public String mostrarCalendario(Authentication authentication, Model model) {
        LocalDate hoy = LocalDate.now();
        model.addAttribute("usuarioId", Seguridad.usuarioId(authentication));
        model.addAttribute("esAdmin", Seguridad.esAdmin(authentication));
        model.addAttribute("anioActual", hoy.getYear());
        model.addAttribute("mesActual", hoy.getMonthValue());
        return "calendario";
    }

    @GetMapping("/calcular")
    public String mostrarCalculadora(Authentication authentication, Model model) {
        LocalDate hoy = LocalDate.now();
        model.addAttribute("usuarioId", Seguridad.usuarioId(authentication));
        model.addAttribute("esAdmin", Seguridad.esAdmin(authentication));
        model.addAttribute("fechaInicio", hoy.withDayOfMonth(1).toString());
        model.addAttribute("fechaFin", hoy.withDayOfMonth(hoy.lengthOfMonth()).toString());
        return "calcular";
    }
}
