package com.example.eureka.shared.util;

import com.example.eureka.auth.domain.Usuarios;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** isEnabled() refleja usuarios.activo; un valor nulo se trata como inactivo */
class CustomUserDetailsTest {

    @Test
    void unUsuarioActivoEstaHabilitado() {
        assertThat(detalles(true).isEnabled()).isTrue();
    }

    @Test
    void unUsuarioInactivoNoEstaHabilitado() {
        assertThat(detalles(false).isEnabled()).isFalse();
    }

    @Test
    void sinValorDeActivoNoEstaHabilitado() {
        assertThat(detalles(null).isEnabled()).isFalse();
    }

    private static CustomUserDetails detalles(Boolean activo) {
        Usuarios usuario = new Usuarios();
        usuario.setActivo(activo);
        return new CustomUserDetails(usuario, List.of());
    }
}
