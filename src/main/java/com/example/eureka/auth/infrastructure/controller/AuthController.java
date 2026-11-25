package com.example.eureka.auth.infrastructure.controller;

import com.example.eureka.auth.infrastructure.dto.UserDTO;
import com.example.eureka.auth.infrastructure.dto.UsuarioEmprendeDTO;
import com.example.eureka.auth.port.in.AuthService;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.shared.jwt.JwtRequest;
import com.example.eureka.shared.jwt.JwtResponse;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenUtil jwtTokenUtil;
    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;

    @PostMapping("/login")
    public ResponseEntity<JwtResponse> login(@RequestBody JwtRequest req) throws Exception {
        // autenticación manual
        authenticate(req.getEmail(), req.getPassword());

        // cargar usuario
        final UserDetails user = userDetailsService.loadUserByUsername(req.getEmail());

        // generar token JWT
        final String token = jwtTokenUtil.generateToken(user);

        return ResponseEntity.ok(new JwtResponse(token));
    }

    /**
     * Registro público: siempre crea un EMPRENDEDOR (el idRol del cliente se ignora). Con datos
     * incompletos responde 400 DATOS_INVALIDOS
     */
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@Valid @RequestBody UsuarioEmprendeDTO usuario) throws Exception {
        Usuarios user = authService.createUser(usuario);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Usuario registrado correctamente");
        response.put("usuario", user);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/validateToken")
    public ResponseEntity<UserDTO> validateToken() {
        return ResponseEntity.ok().build();
    }

    /**
     * Las credenciales inválidas lanzan una AuthenticationException que GlobalExceptionHandler responde
     * con 401 CREDENCIALES_INVALIDAS (antes se envolvían en Exception y salían como 500)
     */
    private void authenticate(String username, String password) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, password));
    }
}
