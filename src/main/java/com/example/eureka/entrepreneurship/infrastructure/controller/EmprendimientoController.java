package com.example.eureka.entrepreneurship.infrastructure.controller;

import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.infrastructure.dto.publico.EmprendimientoListaPublicoDTO;
import com.example.eureka.auth.aplication.services.UsuariosServiceImpl;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.EmprendimientoListadoResponseDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.response.EmprendimientoPublicoDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.shared.EmprendimientoPorCategoriaDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.request.EmprendimientoRequestDTO;
import com.example.eureka.entrepreneurship.infrastructure.dto.shared.EmprendimientoResponseDTO;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.entrepreneurship.port.in.EmprendimientoService;
import com.example.eureka.solicitudes.domain.model.SolicitudAprobacion;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.CodigoError;
import com.example.eureka.shared.exception.NoAutenticadoException;
import com.example.eureka.shared.util.CustomUserDetails;
import com.example.eureka.shared.util.PageResponseDTO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.StringToClassMapItem;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/v1/emprendimientos")
@RequiredArgsConstructor
public class EmprendimientoController {

    private final EmprendimientoService emprendimientoService;
    private final UsuariosServiceImpl usuariosServiceImpl;
    private final ObjectMapper objectMapper;
    private final AccesoEmprendimientos accesoEmprendimientos;

    /**
     * Obtener emprendimiento completo por ID (incluye datos del representante): solo el dueño o un
     * ADMINISTRADOR (RNF-03). La vista pública es GET /{id}/publico
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> obtenerEmprendimientoXid(@PathVariable Integer id,
                                                      @AuthenticationPrincipal CustomUserDetails userDetails) {
        accesoEmprendimientos.exigirDuenoOAdmin(id, userDetails);
        EmprendimientoResponseDTO emprendimiento = emprendimientoService.obtenerEmprendimientoCompletoPorId(id);
        return ResponseEntity.ok(emprendimiento);
    }

    @GetMapping("{id}/publico")
    public ResponseEntity<EmprendimientoPublicoDTO> obtenerEmprendimientoPublico(@PathVariable Integer id,
                                                                                @AuthenticationPrincipal CustomUserDetails userDetails) {
        // Público (sin sesión). Si llega con sesión, el dueño o un administrador también ven los no publicados
        Integer idSolicitante = userDetails == null || userDetails.getUsuario() == null ? null : userDetails.getUsuario().getId();
        EmprendimientoPublicoDTO dto = emprendimientoService.obtenerEmprendimientoPublicoPorId(id, idSolicitante,
                AccesoEmprendimientos.esAdministrador(userDetails));
        return ResponseEntity.ok(dto);
    }
    /**
     * Obtener todos los emprendimientos por nombre
     */
    @GetMapping("/lista")
    public ResponseEntity<?> obtenerListaDeEmprendimientos(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        Usuarios usuario = usuariosServiceImpl.findByEmail(authentication.getName());
        List<EmprendimientoListaPublicoDTO> emprendimientos =
                emprendimientoService.obtenesListaDeEmprendimientos(usuario);
        return ResponseEntity.ok(emprendimientos);
    }

    /**
     * Obtener todos los emprendimientos con filtros opcionales
     */
    @GetMapping()
    public ResponseEntity<PageResponseDTO<EmprendimientoListadoResponseDTO>> obtenerEmprendimientosFiltrado(
            @RequestParam(value = "nombre", required = false) String nombre,
            @RequestParam(value = "tipo", required = false) String tipo,
            @RequestParam(value = "subtipo",  required = false) String subtipo,   // Servicio / Producto
            @RequestParam(value = "categoria", required = false) String categoria,
            @RequestParam(value = "ciudad", required = false) String ciudad,
            @RequestParam(value = "page", required = false, defaultValue = "0") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size) {
        var pageable = PageRequest.of(page, size);
        var pageResult = emprendimientoService.obtenerEmprendimientosFiltrado(nombre, tipo, subtipo, categoria, ciudad, pageable);
        return ResponseEntity.ok(PageResponseDTO.fromPage(pageResult));
    }

    /**
     * Obtener emprendimientos por categoría
     */
    @GetMapping("/categoria/{categoriaId}")
    public ResponseEntity<?> obtenerPorCategoria(@PathVariable Integer categoriaId) {
        EmprendimientoPorCategoriaDTO resultado = emprendimientoService.obtenerEmprendimientosPorCategoria(categoriaId);
        return ResponseEntity.ok(resultado);
    }

    /**
     * Crear estructura de emprendimiento (BORRADOR o enviar directamente)
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Crear emprendimiento",
            description = "Crea un emprendimiento con datos JSON y múltiples imágenes",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schema = @Schema(
                                    type = "object",
                                    requiredProperties = { "data" },
                                    properties = {
                                            @StringToClassMapItem(
                                                    key = "data",
                                                    value = EmprendimientoRequestDTO.class
                                            )
                                    }
                            )
                    )
            )
    )
    public ResponseEntity<?> crearEmprendimiento(
            @RequestPart("data") String data,
            @Parameter(
                    description = "Imágenes del emprendimiento",
                    content = @Content(
                            array = @ArraySchema(
                                    schema = @Schema(type = "string", format = "binary")
                            )
                    )
            )
            @RequestPart(value = "imagenes", required = false) List<MultipartFile> imagenes,
            @AuthenticationPrincipal CustomUserDetails userDetails)
            throws Exception {

        // RNF-03: el dueño es siempre el usuario autenticado (se exige ANTES de leer el cuerpo: sin sesión, 401).
        // El usuarioId del cuerpo se ignora (el frontend envía el suyo); antes se confiaba en él y cualquiera
        // creaba emprendimientos a nombre de otro
        Integer idAutenticado = AccesoEmprendimientos.idDe(userDetails);
        EmprendimientoRequestDTO request = leerData(data);
        if (request.getUsuarioId() != null && !request.getUsuarioId().equals(idAutenticado)) {
            log.warn("modulo=emprendimientos operacion=crear resultado=usuario_solicitado_ignorado userId={} usuarioIdSolicitado={}",
                    idAutenticado, request.getUsuarioId());
        }
        request.setUsuarioId(idAutenticado);
        request.setImagenes(imagenes);
        Integer id = emprendimientoService.estructuraEmprendimiento(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "mensaje", "Emprendimiento creado exitosamente",
                        "id", id
                ));
    }

    /**
     * Actualizar emprendimiento (guarda cambios en borrador o crea solicitud)
     */
    @PutMapping( path = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Actualizar emprendimiento",
            description = "Actualiza emprendimiento con datos JSON y múltiples imágenes",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schema = @Schema(
                                    type = "object",
                                    requiredProperties = { "data" },
                                    properties = {
                                            @StringToClassMapItem(
                                                    key = "data",
                                                    value = EmprendimientoRequestDTO.class
                                            )
                                    }
                            )
                    )
            )
    )
    public ResponseEntity<?> actualizarEmprendimiento(
            @PathVariable Integer id,
            @RequestPart("data") String data,
            @Parameter(
                    description = "Imágenes del emprendimiento",
                    content = @Content(
                            array = @ArraySchema(
                                    schema = @Schema(type = "string", format = "binary")
                            )
                    )
            )
            @RequestPart(value = "imagenes", required = false) List<MultipartFile> imagenes,
            @AuthenticationPrincipal CustomUserDetails userDetails)
            throws Exception {
        // RNF-03: solo el dueño o un ADMINISTRADOR (antes, cualquier sesión editaba cualquier emprendimiento)
        accesoEmprendimientos.exigirDuenoOAdmin(id, userDetails);
        EmprendimientoRequestDTO request = leerData(data);
        if (null != imagenes) {
            request.setImagenes(imagenes);
        }
        EmprendimientoResponseDTO actualizado = emprendimientoService.actualizarEmprendimiento(id, request);
        return ResponseEntity.ok(Map.of(
                "mensaje", "Emprendimiento actualizado exitosamente",
                "emprendimiento", actualizado
        ));
    }


    /**
     * Enviar emprendimiento para aprobación
     */
    @PostMapping("/{id}/enviar-aprobacion")
    public ResponseEntity<?> enviarParaAprobacion(
            @PathVariable Integer id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        accesoEmprendimientos.exigirDuenoOAdmin(id, userDetails);
        SolicitudAprobacion solicitud = emprendimientoService.enviarParaAprobacion(id, usuarioDe(userDetails));
        return ResponseEntity.ok(Map.of(
                "mensaje", "Emprendimiento enviado para aprobación",
                "solicitudId", solicitud.getId(),
                "estado", solicitud.getEstadoSolicitud()
        ));
    }


    @PutMapping("/{id}/activar")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?> activarEmprendimiento(@PathVariable Integer id) throws Exception {
        emprendimientoService.activarEmprendimiento(id);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?> eliminarEmprendimiento(@PathVariable Integer id) throws Exception {
        emprendimientoService.inactivarEmprendimiento(id);
        return ResponseEntity.ok().build();
    }

    /**
     * La parte "data" del multipart es JSON en texto: si está mal formada responde 400 DATOS_INVALIDOS
     * (antes, 500)
     */
    private EmprendimientoRequestDTO leerData(String data) {
        try {
            return objectMapper.readValue(data, EmprendimientoRequestDTO.class);
        } catch (JsonProcessingException e) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, CodigoError.DATOS_INVALIDOS,
                    "La parte 'data' no es un JSON válido");
        }
    }

    private static Usuarios usuarioDe(CustomUserDetails userDetails) {
        if (userDetails == null || userDetails.getUsuario() == null) {
            throw new NoAutenticadoException("Usuario no autenticado");
        }
        return userDetails.getUsuario();
    }
}
