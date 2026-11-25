package com.example.eureka.soporte;

import com.example.eureka.auth.domain.Roles;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.shared.util.CustomUserDetails;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/**
 * Sesiones simuladas para pruebas MockMvc: el principal es un {@link CustomUserDetails} (como en
 * producción), así funcionan los {@code @AuthenticationPrincipal CustomUserDetails}
 */
public final class SesionesDePrueba {

    private SesionesDePrueba() {
    }

    /** Petición autenticada como el usuario {@code id} con el rol indicado (EMPRENDEDOR o ADMINISTRADOR) */
    public static RequestPostProcessor como(int id, String rol) {
        Usuarios usuario = new Usuarios();
        usuario.setId(id);
        usuario.setCorreo("usuario" + id + "@uees.edu.ec");
        usuario.setActivo(true);
        usuario.setRol(new Roles(rol.equals("ADMINISTRADOR") ? 1 : 2, rol));
        return user(new CustomUserDetails(usuario, List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }
}
