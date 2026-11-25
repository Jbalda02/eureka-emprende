package com.example.eureka.auth.aplication.services;

import com.example.eureka.auth.domain.PoliticaContrasena;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import org.springframework.http.HttpStatus;
import com.example.eureka.auth.infrastructure.dto.UsuarioEmprendeDTO;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.auth.port.in.AuthService;
import com.example.eureka.entrepreneurship.port.out.IRepresentanteInformacionRepository;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoService;
import com.example.eureka.shared.enums.Genero;
import com.example.eureka.general.port.out.IRolesRepository;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.InformacionRepresentante;
import com.example.eureka.auth.domain.Roles;
import com.example.eureka.auth.domain.Usuarios;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {

    /** Único rol que puede obtenerse sin sesión */
    static final String ROL_REGISTRO_PUBLICO = "EMPRENDEDOR";

    private final IUserRepository userRepository;
    private final IRolesRepository rolesRepository;
    private final EmprendimientoService emprendimientoService;
    private final IRepresentanteInformacionRepository informacionRepresentanteRepository;

    /**
     * Registro público (POST /v1/auth/register, sin sesión): SIEMPRE crea un EMPRENDEDOR. El idRol que
     * envía el cliente se ignora; antes se confiaba en él y con "idRol":1 cualquiera creaba una cuenta
     * ADMINISTRADOR (RNF-03). Se ignora en lugar de rechazarlo porque el frontend envía 2.
     */
    @Override
    public Usuarios createUser(@Valid UsuarioEmprendeDTO usuario) {
        String correo = usuario.getCorreo() == null ? null : usuario.getCorreo().trim();

        // Misma política que la recuperación de contraseña (RF-03, T3.6): al menos 8 caracteres, una letra y
        // un número, y como máximo 72 bytes (lo que pase de ahí BCrypt lo ignora)
        PoliticaContrasena.incumplimiento(usuario.getContrasena()).ifPresent(motivo -> {
            throw new BusinessException(HttpStatus.BAD_REQUEST, CodigoError.CONTRASENA_DEBIL, motivo);
        });

        // Validar correo duplicado (sin distinguir mayúsculas: Ana@x y ana@x son la misma cuenta)
        Usuarios existingUser = userRepository.findByCorreo(correo);
        if (existingUser != null) {
            throw new BusinessException("El correo " + correo + " ya está en uso");
        }

        Roles rol = rolesRepository.findByNombre(ROL_REGISTRO_PUBLICO)
                .orElseThrow(() -> new IllegalStateException("No existe el rol " + ROL_REGISTRO_PUBLICO));
        if (usuario.getIdRol() != null && !usuario.getIdRol().equals(rol.getId())) {
            log.warn("modulo=auth operacion=registro resultado=rol_solicitado_ignorado idRolSolicitado={}",
                    usuario.getIdRol());
        }

        // Crear nuevo usuario
        Usuarios newUsuario = new Usuarios();
        newUsuario.setNombre(usuario.getNombre());
        newUsuario.setApellido(usuario.getApellido());
        newUsuario.setCorreo(correo);
        newUsuario.setContrasena(BCrypt.hashpw(usuario.getContrasena(), BCrypt.gensalt()));
        newUsuario.setGenero(Genero.fromString(usuario.getGenero().trim()));
        newUsuario.setFechaRegistro(LocalDateTime.now());
        newUsuario.setFechaNacimiento(usuario.getFechaNacimiento());
        newUsuario.setActivo(true);
        newUsuario.setRol(rol);

        Usuarios modelUsuario = userRepository.save(newUsuario);

        // Crear borrador de emprendimiento asociado al usuario
        Emprendimientos modelEmprendimiento =
                emprendimientoService.crearBorradorEmprendimiento(usuario.getEmprendimiento(), modelUsuario);

        // Crear información del representante
        InformacionRepresentante info = getInformacionRepresentante(usuario, modelEmprendimiento);
        informacionRepresentanteRepository.save(info);

        return modelUsuario;
    }

    private static InformacionRepresentante getInformacionRepresentante(UsuarioEmprendeDTO usuario, Emprendimientos modelEmprendimiento) {
        InformacionRepresentante info = new InformacionRepresentante();
        info.setNombre(usuario.getNombre());
        info.setApellido(usuario.getApellido());
        info.setCorreoPersonal(usuario.getCorreo());
        info.setCorreoCorporativo(usuario.getCorreo());
        info.setIdentificacion(usuario.getIdentificacion());
        info.setCarrera(usuario.getCarrera());
        info.setSemestre(usuario.getSemestre());
        info.setFechaGraduacion(usuario.getFechaGraduacion());
        info.setTieneParientesUees(usuario.getParienteDirecto());
        info.setNombrePariente(usuario.getNombrePariente());
        info.setAreaPariente(usuario.getAreaPariente());
        info.setEmprendimiento(modelEmprendimiento);
        return info;
    }
}
