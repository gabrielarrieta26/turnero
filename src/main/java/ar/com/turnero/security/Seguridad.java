package ar.com.turnero.security;

import org.springframework.security.core.Authentication;

/** Accesos rápidos para obtener el usuario autenticado en los controllers. */
public final class Seguridad {

    private Seguridad() {
    }

    public static Long usuarioId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UsuarioPrincipal principal)) {
            throw new IllegalStateException("No hay un usuario autenticado");
        }
        return principal.getId();
    }

    public static boolean esAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
