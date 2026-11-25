package com.example.eureka.perfil.application.service;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.general.domain.model.Ciudades;
import com.example.eureka.general.port.out.ICiudadesRepository;
import com.example.eureka.perfil.domain.ReglasPerfil;
import com.example.eureka.perfil.domain.model.CatalogoPerfil;
import com.example.eureka.perfil.domain.model.PerfilEmprendedor;
import com.example.eureka.perfil.domain.model.TipoCatalogo;
import com.example.eureka.perfil.infrastructure.dto.request.ActualizarPerfilRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.FotoPerfilDTO;
import com.example.eureka.perfil.infrastructure.dto.response.PerfilEmprendedorDTO;
import com.example.eureka.perfil.infrastructure.dto.response.PerfilUsuarioResponseDTO;
import com.example.eureka.perfil.port.in.FotoPerfilService;
import com.example.eureka.perfil.port.in.PerfilService;
import com.example.eureka.perfil.port.out.CatalogoPerfilRepository;
import com.example.eureka.perfil.port.out.IEtapaEmprendimientoRepository;
import com.example.eureka.perfil.port.out.IObjetivoEmprendimientoRepository;
import com.example.eureka.perfil.port.out.IPerfilEmprendedorRepository;
import com.example.eureka.perfil.port.out.ISectorEmprendimientoRepository;
import com.example.eureka.shared.enums.Genero;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.logging.RegistroOperacion;
import com.example.eureka.shared.util.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class PerfilServiceImpl implements PerfilService {

    private static final String MODULO = "perfil";

    private final IUserRepository usuarios;
    private final IPerfilEmprendedorRepository perfiles;
    private final ISectorEmprendimientoRepository sectores;
    private final IEtapaEmprendimientoRepository etapas;
    private final IObjetivoEmprendimientoRepository objetivos;
    private final ICiudadesRepository ciudades;
    private final FotoPerfilService fotoPerfilService;
    private final JwtTokenUtil jwtTokenUtil;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PerfilUsuarioResponseDTO obtener(Integer idUsuario) {
        Usuarios usuario = usuario(idUsuario);
        PerfilEmprendedor perfil = esEmprendedor(usuario) ? perfiles.findByUsuario_Id(idUsuario).orElse(null) : null;
        return respuesta(usuario, perfil);
    }

    @Override
    @Transactional
    public PerfilUsuarioResponseDTO actualizar(Integer idUsuario, ActualizarPerfilRequestDTO datos, String tokenActual) {
        Usuarios usuario = usuario(idUsuario);
        boolean emprendedor = esEmprendedor(usuario);
        try {
            if (!emprendedor && datos.tieneAtributosDeEmprendedor()) {
                throw new AccesoDenegadoException("Solo los emprendedores pueden registrar atributos de emprendedor");
            }
            ReglasPerfil.validarFechaNacimiento(datos.getFechaNacimiento());
            ReglasPerfil.validarFechaInicioActividades(datos.getFechaInicioActividades());

            // El correo no distingue mayúsculas (login y búsqueda): si solo cambian las mayúsculas se conserva
            // el guardado, así el token actual sigue valiendo y no se emite otro
            String correo = datos.getCorreo().trim();
            boolean cambioCorreo = usuario.getCorreo() == null || !correo.equalsIgnoreCase(usuario.getCorreo().trim());
            if (!cambioCorreo) {
                correo = usuario.getCorreo();
            } else {
                Usuarios otro = usuarios.findByCorreo(correo);
                if (otro != null && !Objects.equals(otro.getId(), usuario.getId())) {
                    throw new BusinessException("El correo " + correo + " ya está en uso");
                }
            }

            usuario.setNombre(datos.getNombre().trim());
            usuario.setApellido(datos.getApellido().trim());
            usuario.setGenero(Genero.fromString(datos.getGenero().trim()));
            usuario.setCorreo(correo);
            usuario.setFechaNacimiento(ReglasPerfil.soloFecha(datos.getFechaNacimiento()));

            PerfilEmprendedor perfil = null;
            if (emprendedor) {
                perfil = perfiles.findByUsuario_Id(idUsuario).orElseGet(() -> {
                    PerfilEmprendedor nuevo = new PerfilEmprendedor();
                    nuevo.setUsuario(usuario);
                    return nuevo;
                });
                aplicarAtributos(perfil, datos);
            }

            Usuarios guardado = usuarios.save(usuario);
            if (perfil != null) {
                perfil = perfiles.save(perfil);
            }

            PerfilUsuarioResponseDTO respuesta = respuesta(guardado, perfil);
            if (cambioCorreo) {
                respuesta.setJwtToken(tokenConNuevoCorreo(guardado, tokenActual));
            }
            RegistroOperacion.info(log, MODULO, "actualizar_perfil", cambioCorreo ? "exito_correo_cambiado" : "exito",
                    idUsuario);
            return respuesta;
        } catch (BusinessException e) {
            RegistroOperacion.warn(log, MODULO, "actualizar_perfil", "rechazado", idUsuario);
            throw e;
        }
    }

    /**
     * El JWT identifica al usuario por su correo: al cambiarlo, el anterior deja de valer y se entrega uno
     * nuevo que CONSERVA el inicio de sesión y el vencimiento del token actual (RF-39). Así cambiar el
     * correo no reinicia la duración máxima de la sesión ni alarga la vida de un token robado
     */
    private String tokenConNuevoCorreo(Usuarios guardado, String tokenActual) {
        if (tokenActual == null || tokenActual.isBlank()) {
            throw new NoAutenticadoException("Debes iniciar sesión para acceder a este recurso");
        }
        Instant ahora = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Instant inicio = jwtTokenUtil.getInicioSesion(tokenActual);
        Instant expira = jwtTokenUtil.getExpirationDateFromToken(tokenActual).toInstant();
        CustomUserDetails detalles = new CustomUserDetails(guardado,
                List.of(new SimpleGrantedAuthority("ROLE_" + guardado.getRol().getNombre())));
        return jwtTokenUtil.generarTokenRenovado(detalles, inicio == null ? ahora : inicio, ahora, expira);
    }

    // ---------------------------------------------------------------- atributos de emprendedor

    private void aplicarAtributos(PerfilEmprendedor perfil, ActualizarPerfilRequestDTO datos) {
        perfil.setSector(resolver(sectores, TipoCatalogo.SECTORES, datos.getSectorId(), perfil.getSector()));
        perfil.setEtapa(resolver(etapas, TipoCatalogo.ETAPAS, datos.getEtapaId(), perfil.getEtapa()));
        perfil.setObjetivo(resolver(objetivos, TipoCatalogo.OBJETIVOS, datos.getObjetivoId(), perfil.getObjetivo()));
        perfil.setFechaInicioActividades(datos.getFechaInicioActividades());
        perfil.setTamanoEquipo(datos.getTamanoEquipo());
        perfil.setCiudad(datos.getCiudadId() == null ? null : ciudades.findById(datos.getCiudadId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la ciudad con id " + datos.getCiudadId())));
        perfil.setFechaActualizacion(Instant.now(clock));
    }

    /**
     * Un valor desactivado solo se acepta si ya era el guardado: el usuario puede guardar el resto del
     * formulario sin verse obligado a cambiarlo
     */
    private static <T extends CatalogoPerfil> T resolver(CatalogoPerfilRepository<T> repositorio, TipoCatalogo tipo,
                                                         Integer id, T actual) {
        if (id == null) {
            return null;
        }
        if (actual != null && id.equals(actual.getId())) {
            return actual;
        }
        T elemento = repositorio.findById(id).orElseThrow(() -> new RecursoNoEncontradoException(tipo.noExiste(id)));
        if (!Boolean.TRUE.equals(elemento.getActivo())) {
            throw new BusinessException(tipo.inactivo());
        }
        return elemento;
    }

    // ---------------------------------------------------------------- respuesta

    private PerfilUsuarioResponseDTO respuesta(Usuarios usuario, PerfilEmprendedor perfil) {
        PerfilUsuarioResponseDTO dto = new PerfilUsuarioResponseDTO();
        dto.setId(usuario.getId());
        dto.setNombre(usuario.getNombre());
        dto.setApellido(usuario.getApellido());
        dto.setGenero(usuario.getGenero());
        dto.setCorreo(usuario.getCorreo());
        dto.setFechaRegistro(usuario.getFechaRegistro());
        dto.setFechaNacimiento(usuario.getFechaNacimiento());
        dto.setActivo(usuario.getActivo());
        if (usuario.getRol() != null) {
            dto.setNombreRol(usuario.getRol().getNombre());
            dto.setIdRol(usuario.getRol().getId());
        }

        FotoPerfilDTO foto = fotoPerfilService.urlsDe(usuario);
        dto.setFotoUrl(foto.getFotoUrl());
        dto.setFotoMiniaturaUrl(foto.getFotoMiniaturaUrl());
        dto.setFotoActualizada(foto.getFotoActualizada());
        dto.setFotoUrlExpiraEn(foto.getFotoUrlExpiraEn());

        if (esEmprendedor(usuario)) {
            dto.setPerfilEmprendedor(atributos(perfil));
        }
        return dto;
    }

    private PerfilEmprendedorDTO atributos(PerfilEmprendedor perfil) {
        PerfilEmprendedorDTO dto = new PerfilEmprendedorDTO();
        if (perfil == null) {
            return dto;
        }
        dto.setSector(valor(perfil.getSector()));
        dto.setEtapa(valor(perfil.getEtapa()));
        dto.setObjetivo(valor(perfil.getObjetivo()));
        dto.setFechaInicioActividades(perfil.getFechaInicioActividades());
        dto.setAntiguedadMeses(ReglasPerfil.antiguedadMeses(perfil.getFechaInicioActividades(), LocalDate.now(clock)));
        dto.setTamanoEquipo(perfil.getTamanoEquipo());
        Ciudades ciudad = perfil.getCiudad();
        if (ciudad != null) {
            dto.setUbicacion(new PerfilEmprendedorDTO.Ubicacion(ciudad.getId(), ciudad.getNombreCiudad(),
                    ciudad.getProvincias() == null ? null : ciudad.getProvincias().getId(),
                    ciudad.getProvincias() == null ? null : ciudad.getProvincias().getNombre()));
        }
        return dto;
    }

    private static PerfilEmprendedorDTO.ValorCatalogo valor(CatalogoPerfil elemento) {
        return elemento == null ? null : new PerfilEmprendedorDTO.ValorCatalogo(elemento.getId(), elemento.getNombre());
    }

    private Usuarios usuario(Integer idUsuario) {
        if (idUsuario == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return usuarios.findById(idUsuario).orElseThrow(() -> new NoAutenticadoException("Usuario no autenticado"));
    }

    private static boolean esEmprendedor(Usuarios usuario) {
        return usuario.getRol() != null && ReglasPerfil.ROL_EMPRENDEDOR.equals(usuario.getRol().getNombre());
    }
}
