package ar.com.turnero.config;

import ar.com.turnero.entities.Usuario;
import ar.com.turnero.repository.UsuarioRepository;
import ar.com.turnero.service.TipoTurnoService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class DatosIniciales implements ApplicationRunner {

    private final UsuarioRepository usuarioRepository;
    private final TipoTurnoService tipoTurnoService;
    private final PasswordEncoder passwordEncoder;

    @Value("${turnero.admin.email:admin@turnero.local}")
    private String adminEmail;

    @Value("${turnero.admin.password:admin123}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Usuario admin = usuarioRepository.findById(1L).orElse(null);
        boolean credencialesNuevas = false;

        if (admin == null) {
            admin = Usuario.builder()
                    .nombre("Administrador")
                    .email(adminEmail)
                    .password(passwordEncoder.encode(adminPassword))
                    .rol("ROLE_ADMIN")
                    .activo(true)
                    .build();
            admin = usuarioRepository.save(admin);
            credencialesNuevas = true;
        } else {
            if (!"ROLE_ADMIN".equals(admin.getRol())) {
                admin.setRol("ROLE_ADMIN");
                credencialesNuevas = true;
            }
            // El usuario demo viejo guardaba la clave en texto plano.
            if (admin.getPassword() == null || !admin.getPassword().startsWith("$2")) {
                admin.setPassword(passwordEncoder.encode(adminPassword));
                credencialesNuevas = true;
            }
            if (adminEmail != null && !adminEmail.isBlank()
                    && !adminEmail.equals(admin.getEmail())
                    && !usuarioRepository.existsByEmail(adminEmail)) {
                admin.setEmail(adminEmail);
                credencialesNuevas = true;
            }
            admin.setActivo(true);
            admin = usuarioRepository.save(admin);
        }

        if (tipoTurnoService.listarPorUsuario(admin.getId()).isEmpty()) {
            tipoTurnoService.inicializarTurnosPorDefecto(admin);
        }

        if (credencialesNuevas) {
            System.out.println("=== TURNERO · usuario ADMIN ===");
            System.out.println("Email: " + admin.getEmail());
            System.out.println("Contraseña inicial: " + adminPassword);
            System.out.println("Cambiala desde Usuarios -> Resetear contraseña.");
            System.out.println("=================================");
        }
    }
}
