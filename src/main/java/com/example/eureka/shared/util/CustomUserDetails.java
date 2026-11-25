package com.example.eureka.shared.util;

import com.example.eureka.auth.domain.Usuarios;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;

@Getter
public class CustomUserDetails implements UserDetails {

    private final Usuarios usuario;
    private final Collection<? extends GrantedAuthority> authorities;

    public CustomUserDetails(Usuarios usuario, Collection<? extends GrantedAuthority> authorities) {
        this.usuario = usuario;
        this.authorities = authorities;
    }

    @Override
    public String getPassword() {
        return usuario.getContrasena();
    }

    @Override
    public String getUsername() {
        return usuario.getCorreo();
    }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return true; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    /**
     * Un usuario desactivado por el administrador no puede iniciar sesión: Spring Security lanza
     * DisabledException antes de comprobar la contraseña y el login responde 401 CREDENCIALES_INVALIDAS
     * con el mismo mensaje que una contraseña incorrecta (no revela que la cuenta existe)
     */
    @Override
    public boolean isEnabled() { return Boolean.TRUE.equals(usuario.getActivo()); }
}