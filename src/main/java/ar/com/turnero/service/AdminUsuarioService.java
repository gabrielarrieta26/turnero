package ar.com.turnero.service;

import ar.com.turnero.entities.Usuario;
import ar.com.turnero.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Alta y mantenimiento de usuarios: solo lo puede llamar un ADMIN. */
@Service
@RequiredArgsConstructor
public class AdminUsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final TipoTurnoService tipoTurnoService;

    public List<Usuario> listar() {
        return usuarioRepository.findAll();
    }

    @Transactional
    public Usuario crear(String nombre, String email, String password) {
        String nombreLimpio = nombre == null ? "" : nombre.trim();
        String emailLimpio = email == null ? "" : email.trim().toLowerCase();
        if (nombreLimpio.isEmpty()) {
            throw new IllegalArgumentException("El nombre es obligatorio");
        }
        if (emailLimpio.isEmpty() || !emailLimpio.contains("@")) {
            throw new IllegalArgumentException("El email no es válido");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 6 caracteres");
        }
        if (usuarioRepository.existsByEmail(emailLimpio)) {
            throw new IllegalArgumentException("Ya existe un usuario con ese email");
        }

        Usuario usuario = Usuario.builder()
                .nombre(nombreLimpio)
                .email(emailLimpio)
                .password(passwordEncoder.encode(password))
                .rol("ROLE_USER")
                .activo(true)
                .build();
        usuario = usuarioRepository.save(usuario);
        tipoTurnoService.inicializarTurnosPorDefecto(usuario);
        return usuario;
    }

    @Transactional
    public void resetearPassword(Long usuarioId, String password) {
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 6 caracteres");
        }
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setActivo(true);
        usuarioRepository.save(usuario);
    }
}
