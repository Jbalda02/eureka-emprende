package com.example.eureka.entrepreneurship.infrastructure.controller;

import com.example.eureka.auth.aplication.services.InvalidacionSesiones;
import com.example.eureka.auth.aplication.services.LimiteSolicitudesRecuperacion;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.entrepreneurship.aplication.service.AccesoEmprendimientos;
import com.example.eureka.entrepreneurship.aplication.service.EmprendimientoQrServiceImpl;
import com.example.eureka.entrepreneurship.domain.model.EmprendimientoQr;
import com.example.eureka.entrepreneurship.domain.model.Emprendimientos;
import com.example.eureka.entrepreneurship.domain.model.EstadoQr;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientoQrRepository;
import com.example.eureka.entrepreneurship.port.out.IEmprendimientosRepository;
import com.example.eureka.formulario.infrastructure.controller.FormularioController;
import com.example.eureka.formulario.port.in.FormularioService;
import com.example.eureka.formulario.port.in.OpcionRespuestaService;
import com.example.eureka.shared.config.WebSecurityConfig;
import com.example.eureka.shared.config.security.JwtAuthenticationEntryPoint;
import com.example.eureka.shared.config.security.JwtRequestFilter;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import com.example.eureka.shared.jwt.JwtUserDetailsService;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import com.example.eureka.solicitudes.port.out.ISolicitudAprobacionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static com.example.eureka.soporte.SesionesDePrueba.como;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasLength;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Endpoints del QR con la cadena de seguridad real, el servicio real y el control de propiedad real
 * (RF-06, RF-07, RNF-03, RNF-13); solo los repositorios son simulados. El emprendimiento 3 es del
 * usuario 7; el 9 es otro emprendedor y el 2, un administrador.
 */
@ExtendWith(OutputCaptureExtension.class)
@WebMvcTest(controllers = {EmprendimientoQrController.class, FormularioController.class})
@Import({WebSecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtRequestFilter.class, CorrelationIdFilter.class,
        AccesoEmprendimientos.class, EmprendimientoQrServiceImpl.class})
class EmprendimientoQrControllerSeguridadTest {

    private static final String TOKEN = "3f0c2a8e-5b1d-4c7e-9a2f-6d8e1b4c7a90";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IEmprendimientoQrRepository qrRepository;
    @MockitoBean
    private IEmprendimientosRepository emprendimientosRepository;
    @MockitoBean
    private ISolicitudAprobacionRepository solicitudRepository;
    @MockitoBean
    private FormularioService formularioService;
    @MockitoBean
    private OpcionRespuestaService opcionRespuestaService;
    @MockitoBean
    private JwtUserDetailsService jwtUserDetailsService;
    @MockitoBean
    private JwtTokenUtil jwtTokenUtil;
    @MockitoBean
    private InvalidacionSesiones invalidacionSesiones;
    @MockitoBean
    private LimiteSolicitudesRecuperacion limiteSolicitudesRecuperacion;

    // ------------------------------------------------------- GET /v1/qr/emprendimiento/{id}

    @Test
    void elDuenoObtieneElToken() throws Exception {
        publicadoConQr(EstadoQr.ACTIVO);

        mockMvc.perform(get("/v1/qr/emprendimiento/3").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(TOKEN));
    }

    @Test
    void unAdministradorObtieneElTokenDeCualquierEmprendimiento() throws Exception {
        publicadoConQr(EstadoQr.ACTIVO);

        mockMvc.perform(get("/v1/qr/emprendimiento/3").with(como(2, "ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(TOKEN));
    }

    @Test
    void sinSesionObtenerElTokenDa401() throws Exception {
        mockMvc.perform(get("/v1/qr/emprendimiento/3"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        verify(emprendimientosRepository, never()).findById(any());
    }

    @Test
    void otroEmprendedorNoObtieneElToken() throws Exception {
        publicadoConQr(EstadoQr.ACTIVO);

        mockMvc.perform(get("/v1/qr/emprendimiento/3").with(como(9, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"))
                .andExpect(jsonPath("$.token").doesNotExist());
        verify(qrRepository, never()).findByEmprendimientoId(any());
    }

    @Test
    void obtenerElTokenDeUnEmprendimientoInexistenteDa404() throws Exception {
        when(emprendimientosRepository.findById(404)).thenReturn(Optional.empty());

        mockMvc.perform(get("/v1/qr/emprendimiento/404").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"));
    }

    @Test
    void obtenerElTokenDeUnBorradorDa410() throws Exception {
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento("BORRADOR")));

        mockMvc.perform(get("/v1/qr/emprendimiento/3").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.status").value(410))
                .andExpect(jsonPath("$.codigo").value("QR_NO_DISPONIBLE"));
    }

    @Test
    void obtenerUnQrSuspendidoDa410() throws Exception {
        publicadoConQr(EstadoQr.SUSPENDIDO);

        mockMvc.perform(get("/v1/qr/emprendimiento/3").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.codigo").value("QR_NO_DISPONIBLE"));
    }

    // ------------------------------------------------------- GET /v1/qr/{token}

    @Test
    void cualquieraSinSesionResuelveUnTokenActivo() throws Exception {
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.of(qr(emprendimiento("PUBLICADO"),
                EstadoQr.ACTIVO)));

        mockMvc.perform(get("/v1/qr/" + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idEmprendimiento").value(3))
                .andExpect(jsonPath("$.tipoFormulario").value("EVALUACION_SERVICIO"))
                .andExpect(jsonPath("$.nombreComercial").value("Emprendimiento 3"));
    }

    @Test
    void elTokenDeUnEmprendimientoDeProductoResuelveAlFormularioDeProducto() throws Exception {
        Emprendimientos producto = emprendimiento("PUBLICADO");
        com.example.eureka.general.domain.model.TiposEmprendimientos tipo =
                new com.example.eureka.general.domain.model.TiposEmprendimientos();
        tipo.setSubTipo("Producto");
        producto.setTiposEmprendimientos(tipo);
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.of(qr(producto, EstadoQr.ACTIVO)));

        mockMvc.perform(get("/v1/qr/" + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoFormulario").value("EVALUACION_PRODUCTO"));
    }

    @Test
    void resolverUnTokenInexistenteDa404() throws Exception {
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.empty());

        mockMvc.perform(get("/v1/qr/" + TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"));
    }

    @Test
    void resolverUnTokenQueNoEsUuidDa404SinConsultarLaBase() throws Exception {
        mockMvc.perform(get("/v1/qr/no-es-un-uuid"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("RECURSO_NO_ENCONTRADO"));
        verify(qrRepository, never()).findByTokenPublico(any());
    }

    @Test
    void resolverUnQrRevocadoODeUnEmprendimientoNoPublicadoDa410() throws Exception {
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(
                Optional.of(qr(emprendimiento("PUBLICADO"), EstadoQr.REVOCADO)),
                Optional.of(qr(emprendimiento("PENDIENTE_APROBACION"), EstadoQr.ACTIVO)));

        mockMvc.perform(get("/v1/qr/" + TOKEN))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.codigo").value("QR_NO_DISPONIBLE"));
        mockMvc.perform(get("/v1/qr/" + TOKEN))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.codigo").value("QR_NO_DISPONIBLE"));
    }

    @Test
    void elLogDeErrorNoEscribeElTokenDelQr(CapturedOutput salida) throws Exception {
        when(qrRepository.findByTokenPublico(TOKEN)).thenReturn(Optional.empty(),
                Optional.of(qr(emprendimiento("PUBLICADO"), EstadoQr.REVOCADO)));

        mockMvc.perform(get("/v1/qr/" + TOKEN)).andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/qr/" + TOKEN)).andExpect(status().isGone());
        mockMvc.perform(get("/v1/qr/" + TOKEN.toUpperCase())).andExpect(status().isGone());

        assertThat(salida.getAll()).contains("peticion=GET /v1/qr/****")
                .doesNotContain(TOKEN).doesNotContain(TOKEN.toUpperCase());
    }

    // ------------------------------------------------------- POST /v1/qr/emprendimiento/{id}/regenerar

    @Test
    void elDuenoRegeneraYRecibeUnTokenNuevo() throws Exception {
        EmprendimientoQr qr = publicadoConQr(EstadoQr.ACTIVO);
        when(qrRepository.save(qr)).thenReturn(qr);

        mockMvc.perform(post("/v1/qr/emprendimiento/3/regenerar").with(como(7, "EMPRENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", hasLength(36)))
                .andExpect(jsonPath("$.token", not(TOKEN)));
        verify(qrRepository).save(qr);
    }

    @Test
    void otroEmprendedorNoRegeneraElQr() throws Exception {
        publicadoConQr(EstadoQr.ACTIVO);

        mockMvc.perform(post("/v1/qr/emprendimiento/3/regenerar").with(como(9, "EMPRENDEDOR")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        verify(qrRepository, never()).save(any());
    }

    @Test
    void sinSesionRegenerarDa401() throws Exception {
        mockMvc.perform(post("/v1/qr/emprendimiento/3/regenerar"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
        verify(qrRepository, never()).save(any());
    }

    // ------------------------------------------------------- formularios (barra inicial corregida)

    @Test
    void laValoracionYElFormularioSiguenSiendoPublicos() throws Exception {
        when(opcionRespuestaService.save(any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(post("/v1/formularios/save-opcion-respuesta")
                        .contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v1/formularios/tipo/EVALUACION_SERVICIO"))
                .andExpect(status().isOk());
        // Sin sesión el servicio recibe usuario null (y solo admite valoraciones públicas)
        verify(opcionRespuestaService).save(any(), isNull(), eq("127.0.0.1"));
    }

    @Test
    void conSesionElServicioRecibeAlUsuarioParaLaAutoevaluacion() throws Exception {
        when(opcionRespuestaService.save(any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(post("/v1/formularios/save-opcion-respuesta").with(como(7, "EMPRENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isOk());
        verify(opcionRespuestaService).save(any(), argThat(u -> u != null && u.getUsuario().getId() == 7), any());
    }

    @Test
    void laAutoevaluacionSinSesionLlegaAlServicioQueResponde401() throws Exception {
        when(opcionRespuestaService.save(any(), isNull(), any()))
                .thenThrow(new com.example.eureka.shared.exception.NoAutenticadoException("Usuario no autenticado"));

        mockMvc.perform(post("/v1/formularios/save-opcion-respuesta")
                        .contentType(MediaType.APPLICATION_JSON).content("[{\"tipoFormulario\":\"AUTOEVALUACION\"}]"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NO_AUTENTICADO"));
    }

    @Test
    void alSuperarElLimiteDeValoracionesResponde429ConSuCodigo() throws Exception {
        when(opcionRespuestaService.save(any(), any(), any())).thenThrow(new com.example.eureka.shared.exception
                .BusinessException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "DEMASIADAS_SOLICITUDES",
                "Se recibieron demasiadas valoraciones en poco tiempo. Intenta nuevamente en unos minutos."));

        mockMvc.perform(post("/v1/formularios/save-opcion-respuesta")
                        .contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.codigo").value("DEMASIADAS_SOLICITUDES"));
    }

    // ------------------------------------------------------- utilidades

    private EmprendimientoQr publicadoConQr(EstadoQr estado) {
        Emprendimientos emprendimiento = emprendimiento("PUBLICADO");
        EmprendimientoQr qr = qr(emprendimiento, estado);
        when(emprendimientosRepository.findById(3)).thenReturn(Optional.of(emprendimiento));
        when(qrRepository.findByEmprendimientoId(3)).thenReturn(Optional.of(qr));
        return qr;
    }

    private static Emprendimientos emprendimiento(String estado) {
        Usuarios dueno = new Usuarios();
        dueno.setId(7);
        Emprendimientos emprendimiento = new Emprendimientos();
        emprendimiento.setId(3);
        emprendimiento.setUsuarios(dueno);
        emprendimiento.setEstadoEmprendimiento(estado);
        emprendimiento.setNombreComercial("Emprendimiento 3");
        return emprendimiento;
    }

    private static EmprendimientoQr qr(Emprendimientos emprendimiento, EstadoQr estado) {
        EmprendimientoQr qr = new EmprendimientoQr();
        qr.setEmprendimiento(emprendimiento);
        qr.setTokenPublico(TOKEN);
        qr.setEstadoQr(estado);
        return qr;
    }
}
