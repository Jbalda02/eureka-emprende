package com.example.eureka.shared.config.security;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Date;


@Slf4j
@Profile(value = {"dev", "qa", "prod"})
@Component
@RequiredArgsConstructor
public class JwtRequestFilter extends OncePerRequestFilter {

    private final JwtUserDetailsService jwtUserDetailsService;
    private final JwtTokenUtil jwtTokenUtil;
    private final InvalidacionSesiones invalidacionSesiones;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        final String header = request.getHeader(HttpHeaders.AUTHORIZATION); //"Authorization"

        String username = null;
        String jwtToken = null;

        //Bearer 11122233344
        if (header != null && header.startsWith("Bearer ")) {
            final int TOKEN_POSITION = 1;
            //jwtToken = header.substring(7);
            jwtToken = header.split(" ")[TOKEN_POSITION];

            try{
                username = jwtTokenUtil.getUsernameFromToken(jwtToken);
            }catch (Exception e){
                request.setAttribute("error", e.getMessage());
            }
        }

        if(username != null && jwtToken != null) {
            UserDetails userDetails;
            try {
                userDetails = jwtUserDetailsService.loadUserByUsername(username);
            } catch (UsernameNotFoundException e) {
                // Token bien firmado de un usuario borrado (o sin rol): la petición sigue sin autenticar y
                // el entry point responde 401 NO_AUTENTICADO. Antes la excepción escapaba del filtro (500)
                log.warn("modulo=auth operacion=validar_token resultado=usuario_no_encontrado userId=-");
                filterChain.doFilter(request, response);
                return;
            }

            // Un usuario desactivado después de iniciar sesión pierde el acceso aunque su token no haya
            // vencido: la petición sigue sin autenticar y JwtAuthenticationEntryPoint responde 401
            // NO_AUTENTICADO, el mismo cuerpo que un token inválido (no revela que la cuenta está desactivada)
            if (!userDetails.isEnabled()) {
                log.warn("modulo=auth operacion=validar_token resultado=usuario_inactivo userId={}", idUsuario(userDetails));
            } else if (!jwtTokenUtil.validateToken(jwtToken, userDetails)) {
                // Token vencido o de otro usuario: sigue sin autenticar
            } else if (emitidoAntesDelUltimoRestablecimiento(jwtToken, userDetails)) {
                // Restablecer la contraseña cierra las sesiones abiertas: mismo 401 NO_AUTENTICADO
                log.warn("modulo=auth operacion=validar_token resultado=sesion_invalidada_por_restablecimiento userId={}",
                        idUsuario(userDetails));
            } else {
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean emitidoAntesDelUltimoRestablecimiento(String jwtToken, UserDetails userDetails) {
        Integer id = idDe(userDetails);
        if (id == null) {
            return false;
        }
        Date emitido = jwtTokenUtil.getIssuedAtDateFromToken(jwtToken);
        return invalidacionSesiones.tokenInvalidado(id, emitido == null ? null : emitido.toInstant());
    }

    private static Integer idDe(UserDetails userDetails) {
        return userDetails instanceof CustomUserDetails detalles && detalles.getUsuario() != null
                ? detalles.getUsuario().getId() : null;
    }

    /** Para el log se usa el id, no el correo (RNF-17) */
    private static Object idUsuario(UserDetails userDetails) {
        Integer id = idDe(userDetails);
        return id == null ? "-" : id;
    }
}
