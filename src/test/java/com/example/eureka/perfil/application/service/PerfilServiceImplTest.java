package com.example.eureka.perfil.application.service;

import com.example.eureka.auth.domain.Roles;
import com.example.eureka.auth.domain.Usuarios;
import com.example.eureka.auth.port.out.IUserRepository;
import com.example.eureka.general.domain.model.Ciudades;
import com.example.eureka.general.domain.model.Provincias;
import com.example.eureka.general.port.out.ICiudadesRepository;
import com.example.eureka.perfil.domain.model.EtapaEmprendimiento;
import com.example.eureka.perfil.domain.model.ObjetivoEmprendimiento;
import com.example.eureka.perfil.domain.model.PerfilEmprendedor;
import com.example.eureka.perfil.domain.model.SectorEmprendimiento;
import com.example.eureka.perfil.infrastructure.dto.request.ActualizarPerfilRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.FotoPerfilDTO;
import com.example.eureka.perfil.infrastructure.dto.response.PerfilUsuarioResponseDTO;
import com.example.eureka.perfil.port.in.FotoPerfilService;
import com.example.eureka.perfil.port.out.IEtapaEmprendimientoRepository;
import com.example.eureka.perfil.port.out.IObjetivoEmprendimientoRepository;
import com.example.eureka.perfil.port.out.IPerfilEmprendedorRepository;
import com.example.eureka.perfil.port.out.ISectorEmprendimientoRepository;
import com.example.eureka.shared.enums.Genero;
import com.example.eureka.shared.exception.AccesoDenegadoException;
import com.example.eureka.shared.exception.BusinessException;
import com.example.eureka.shared.exception.RecursoNoEncontradoException;
import com.example.eureka.shared.jwt.JwtTokenUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Perfil extendido del emprendedor (RF-02, RF-03): una sola llamada guarda los datos básicos y los
 * atributos; solo un EMPRENDEDOR tiene atributos; los catálogos se validan en el servidor.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PerfilServiceImplTest {

    private static final Instant AHORA = Instant.parse("2026-11-24T15:00:00Z");
    private static final String TOKEN = "token-actual";

    @Mock
    private IUserRepository usuarios;
    @Mock
    private IPerfilEmprendedorRepository perfiles;
    @Mock
    private ISectorEmprendimientoRepository sectores;
    @Mock
    private IEtapaEmprendimientoRepository etapas;
    @Mock
    private IObjetivoEmprendimientoRepository objetivos;
    @Mock
    private ICiudadesRepository ciudades;
    @Mock
    private FotoPerfilService fotoPerfilService;
    @Mock
    private JwtTokenUtil jwtTokenUtil;

    private PerfilServiceImpl servicio;
    private Usuarios emprendedor;

    @BeforeEach
    void setUp() {
        servicio = new PerfilServiceImpl(usuarios, perfiles, sectores, etapas, objetivos, ciudades, fotoPerfilService,
                jwtTokenUtil, Clock.fixed(AHORA, ZoneOffset.UTC));
        emprendedor = usuario(7, "EMPRENDEDOR");
        when(usuarios.findById(7)).thenReturn(Optional.of(emprendedor));
        when(usuarios.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(perfiles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(fotoPerfilService.urlsDe(any())).thenReturn(FotoPerfilDTO.sinFoto());
        when(sectores.findById(11)).thenReturn(Optional.of(catalogo(new SectorEmprendimiento(), 11, "Tecnología y software", true)));
        when(etapas.findById(2)).thenReturn(Optional.of(catalogo(new EtapaEmprendimiento(), 2, "Validación", true)));
        when(objetivos.findById(1)).thenReturn(Optional.of(catalogo(new ObjetivoEmprendimiento(), 1, "Conseguir mis primeros clientes", true)));
        when(ciudades.findById(33)).thenReturn(Optional.of(guayaquil()));
    }

    // ---------------------------------------------------------------- obtener

    @Test
    void unEmprendedorSinPerfilRecibeElObjetoConCamposNulos() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());

        PerfilUsuarioResponseDTO dto = servicio.obtener(7);

        assertThat(dto.getNombreRol()).isEqualTo("EMPRENDEDOR");
        assertThat(dto.getPerfilEmprendedor()).isNotNull();
        assertThat(dto.getPerfilEmprendedor().getSector()).isNull();
        assertThat(dto.getPerfilEmprendedor().getAntiguedadMeses()).isNull();
        assertThat(dto.getJwtToken()).isNull();
    }

    @Test
    void unAdministradorNoTienePerfilDeEmprendedor() {
        when(usuarios.findById(2)).thenReturn(Optional.of(usuario(2, "ADMINISTRADOR")));

        assertThat(servicio.obtener(2).getPerfilEmprendedor()).isNull();
        verify(perfiles, never()).findByUsuario_Id(any());
    }

    // ---------------------------------------------------------------- actualizar

    @Test
    void guardarElPerfilCompletoCreaLosAtributosYCalculaLaAntiguedad() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());

        PerfilUsuarioResponseDTO dto = servicio.actualizar(7, datosCompletos(), TOKEN);

        ArgumentCaptor<PerfilEmprendedor> guardado = ArgumentCaptor.forClass(PerfilEmprendedor.class);
        verify(perfiles).save(guardado.capture());
        assertThat(guardado.getValue().getUsuario()).isSameAs(emprendedor);
        assertThat(guardado.getValue().getTamanoEquipo()).isEqualTo(3);
        assertThat(dto.getNombre()).isEqualTo("Ana");
        assertThat(dto.getGenero()).isEqualTo(Genero.Femenino);
        assertThat(dto.getPerfilEmprendedor().getSector().nombre()).isEqualTo("Tecnología y software");
        assertThat(dto.getPerfilEmprendedor().getEtapa().id()).isEqualTo(2);
        assertThat(dto.getPerfilEmprendedor().getUbicacion().provincia()).isEqualTo("Guayas");
        // 2024-03-01 a 2026-11-24: 32 meses completos
        assertThat(dto.getPerfilEmprendedor().getAntiguedadMeses()).isEqualTo(32L);
        // El correo no cambió: no hay token nuevo
        assertThat(dto.getJwtToken()).isNull();
    }

    @Test
    void losAtributosNulosBorranLosGuardados() {
        PerfilEmprendedor existente = new PerfilEmprendedor();
        existente.setTamanoEquipo(5);
        existente.setSector(catalogo(new SectorEmprendimiento(), 11, "Tecnología y software", true));
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.of(existente));
        ActualizarPerfilRequestDTO datos = datosBasicos();

        servicio.actualizar(7, datos, TOKEN);

        assertThat(existente.getTamanoEquipo()).isNull();
        assertThat(existente.getSector()).isNull();
    }

    @Test
    void unAdministradorQueEnviaAtributosDeEmprendedorRecibe403() {
        when(usuarios.findById(2)).thenReturn(Optional.of(usuario(2, "ADMINISTRADOR")));

        assertThatThrownBy(() -> servicio.actualizar(2, datosCompletos(), TOKEN))
                .isInstanceOf(AccesoDenegadoException.class)
                .hasMessage("Solo los emprendedores pueden registrar atributos de emprendedor");
        verify(usuarios, never()).save(any());
    }

    @Test
    void unAdministradorPuedeGuardarSusDatosBasicos() {
        Usuarios admin = usuario(2, "ADMINISTRADOR");
        when(usuarios.findById(2)).thenReturn(Optional.of(admin));

        assertThat(servicio.actualizar(2, datosBasicos(), TOKEN).getPerfilEmprendedor()).isNull();
        verify(usuarios).save(admin);
        verify(perfiles, never()).save(any());
    }

    @Test
    void unSectorInexistenteDevuelve404() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());
        ActualizarPerfilRequestDTO datos = datosCompletos();
        datos.setSectorId(99);

        assertThatThrownBy(() -> servicio.actualizar(7, datos, TOKEN))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("No existe el sector con id 99");
        verify(perfiles, never()).save(any());
    }

    @Test
    void unaCiudadInexistenteDevuelve404() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());
        ActualizarPerfilRequestDTO datos = datosCompletos();
        datos.setCiudadId(999);

        assertThatThrownBy(() -> servicio.actualizar(7, datos, TOKEN))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("No existe la ciudad con id 999");
    }

    @Test
    void elegirUnaEtapaDesactivadaDevuelve400() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());
        when(etapas.findById(5)).thenReturn(Optional.of(catalogo(new EtapaEmprendimiento(), 5, "Consolidación", false)));
        ActualizarPerfilRequestDTO datos = datosCompletos();
        datos.setEtapaId(5);

        assertThatThrownBy(() -> servicio.actualizar(7, datos, TOKEN))
                .isInstanceOf(BusinessException.class)
                .hasMessage("La etapa seleccionada ya no está disponible");
    }

    @Test
    void conservarUnValorDesactivadoQueYaEstabaGuardadoSePermite() {
        EtapaEmprendimiento desactivada = catalogo(new EtapaEmprendimiento(), 5, "Consolidación", false);
        PerfilEmprendedor existente = new PerfilEmprendedor();
        existente.setEtapa(desactivada);
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.of(existente));
        ActualizarPerfilRequestDTO datos = datosCompletos();
        datos.setEtapaId(5);

        PerfilUsuarioResponseDTO dto = servicio.actualizar(7, datos, TOKEN);

        assertThat(dto.getPerfilEmprendedor().getEtapa().nombre()).isEqualTo("Consolidación");
    }

    @Test
    void unCorreoDeOtraCuentaDevuelve400() {
        ActualizarPerfilRequestDTO datos = datosBasicos();
        datos.setCorreo("otra@uees.edu.ec");
        when(usuarios.findByCorreo("otra@uees.edu.ec")).thenReturn(usuario(9, "EMPRENDEDOR"));

        assertThatThrownBy(() -> servicio.actualizar(7, datos, TOKEN))
                .isInstanceOf(BusinessException.class)
                .hasMessage("El correo otra@uees.edu.ec ya está en uso");
        verify(usuarios, never()).save(any());
    }

    @Test
    void cambiarElCorreoDevuelveUnTokenQueConservaElInicioYElVencimientoDelActual() {
        Instant inicio = AHORA.minus(java.time.Duration.ofHours(11));
        Instant vence = AHORA.plus(java.time.Duration.ofMinutes(50));
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());
        when(jwtTokenUtil.getInicioSesion(TOKEN)).thenReturn(inicio);
        when(jwtTokenUtil.getExpirationDateFromToken(TOKEN)).thenReturn(java.util.Date.from(vence));
        when(jwtTokenUtil.generarTokenRenovado(any(), eq(inicio), eq(AHORA), eq(vence))).thenReturn("token-nuevo");
        ActualizarPerfilRequestDTO datos = datosBasicos();
        datos.setCorreo("ana.nueva@uees.edu.ec");

        PerfilUsuarioResponseDTO dto = servicio.actualizar(7, datos, TOKEN);

        assertThat(dto.getCorreo()).isEqualTo("ana.nueva@uees.edu.ec");
        assertThat(dto.getJwtToken()).isEqualTo("token-nuevo");
        // RF-39: nunca un token con inicio de sesión nuevo (reiniciaría el máximo de 12 h)
        verify(jwtTokenUtil, never()).generateToken(any());
    }

    @Test
    void cambiarSoloLasMayusculasDelCorreoNoLoCambiaNiReemiteElToken() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());
        ActualizarPerfilRequestDTO datos = datosBasicos();
        datos.setCorreo(" ANA@UEES.EDU.EC ");

        PerfilUsuarioResponseDTO dto = servicio.actualizar(7, datos, TOKEN);

        assertThat(emprendedor.getCorreo()).isEqualTo("ana@uees.edu.ec");
        assertThat(dto.getJwtToken()).isNull();
        verify(usuarios, never()).findByCorreo(any());
        verify(jwtTokenUtil, never()).generarTokenRenovado(any(), any(), any(), any());
        verify(jwtTokenUtil, never()).generateToken(any());
    }

    @Test
    void cambiarElCorreoSinTokenActualDevuelve401() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());
        ActualizarPerfilRequestDTO datos = datosBasicos();
        datos.setCorreo("ana.nueva@uees.edu.ec");

        assertThatThrownBy(() -> servicio.actualizar(7, datos, null))
                .isInstanceOf(com.example.eureka.shared.exception.NoAutenticadoException.class);
    }

    @Test
    void laFechaDeNacimientoSeGuardaYDevuelveSinHoraComoEnElGet() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());

        // El frontend envía toISOString(): medianoche de Ecuador = 05:00 UTC
        PerfilUsuarioResponseDTO dto = servicio.actualizar(7, datosBasicos(), TOKEN);

        assertThat(dto.getFechaNacimiento()).isEqualTo(LocalDateTime.of(2001, 5, 10, 0, 0));
        assertThat(emprendedor.getFechaNacimiento()).isEqualTo(LocalDateTime.of(2001, 5, 10, 0, 0));
    }

    /** Valores límite de la fecha mínima (1900-01-01) */
    @Test
    void unaFechaDeInicioAnteriorA1900Devuelve400YDesde1900SeAcepta() {
        when(perfiles.findByUsuario_Id(7)).thenReturn(Optional.empty());
        ActualizarPerfilRequestDTO datos = datosCompletos();
        datos.setFechaInicioActividades(LocalDate.of(1899, 12, 31));

        assertThatThrownBy(() -> servicio.actualizar(7, datos, TOKEN))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getCodigo()).isEqualTo("DATOS_INVALIDOS");
                    assertThat(e.getMessage()).isEqualTo("La fecha de inicio de actividades no puede ser anterior a 1900-01-01");
                });

        datos.setFechaInicioActividades(LocalDate.of(1900, 1, 1));
        assertThat(servicio.actualizar(7, datos, TOKEN).getPerfilEmprendedor().getFechaInicioActividades())
                .isEqualTo(LocalDate.of(1900, 1, 1));
    }

    @Test
    void unaFechaDeNacimientoAnteriorA1900Devuelve400() {
        ActualizarPerfilRequestDTO datos = datosBasicos();
        datos.setFechaNacimiento(LocalDateTime.of(1899, 12, 31, 0, 0));

        assertThatThrownBy(() -> servicio.actualizar(7, datos, TOKEN))
                .isInstanceOf(BusinessException.class)
                .hasMessage("La fecha de nacimiento no puede ser anterior a 1900-01-01");
    }

    // ---------------------------------------------------------------- utilidades

    static ActualizarPerfilRequestDTO datosBasicos() {
        ActualizarPerfilRequestDTO datos = new ActualizarPerfilRequestDTO();
        datos.setNombre(" Ana ");
        datos.setApellido("Pérez");
        datos.setGenero("femenino");
        datos.setCorreo("ana@uees.edu.ec");
        datos.setFechaNacimiento(LocalDateTime.of(2001, 5, 10, 5, 0));
        return datos;
    }

    static ActualizarPerfilRequestDTO datosCompletos() {
        ActualizarPerfilRequestDTO datos = datosBasicos();
        datos.setSectorId(11);
        datos.setEtapaId(2);
        datos.setObjetivoId(1);
        datos.setFechaInicioActividades(LocalDate.of(2024, 3, 1));
        datos.setTamanoEquipo(3);
        datos.setCiudadId(33);
        return datos;
    }

    private static Usuarios usuario(int id, String rol) {
        Usuarios usuario = new Usuarios();
        usuario.setId(id);
        usuario.setCorreo("ana@uees.edu.ec");
        usuario.setActivo(true);
        usuario.setRol(new Roles(rol.equals("ADMINISTRADOR") ? 1 : 2, rol));
        return usuario;
    }

    private static <T extends com.example.eureka.perfil.domain.model.CatalogoPerfil> T catalogo(T elemento, int id,
                                                                                               String nombre, boolean activo) {
        elemento.setId(id);
        elemento.setNombre(nombre);
        elemento.setActivo(activo);
        elemento.setOrden(0);
        return elemento;
    }

    private static Ciudades guayaquil() {
        Provincias guayas = new Provincias(10, "Guayas", true);
        return new Ciudades(33, "Guayaquil", guayas);
    }
}
