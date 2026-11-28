package ar.com.turnero.controller;

import ar.com.turnero.service.AdminUsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminUsuarioService adminUsuarioService;

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("usuarios", adminUsuarioService.listar());
        return "admin";
    }

    @PostMapping("/usuarios")
    public String crear(@RequestParam String nombre,
                        @RequestParam String email,
                        @RequestParam String password,
                        RedirectAttributes redirect) {
        try {
            var creado = adminUsuarioService.crear(nombre, email, password);
            redirect.addFlashAttribute("mensaje", "Usuario creado: " + creado.getEmail());
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin";
    }

    @PostMapping("/usuarios/{id}/password")
    public String resetear(@PathVariable Long id,
                           @RequestParam String password,
                           RedirectAttributes redirect) {
        try {
            adminUsuarioService.resetearPassword(id, password);
            redirect.addFlashAttribute("mensaje", "Contraseña actualizada");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin";
    }
}
