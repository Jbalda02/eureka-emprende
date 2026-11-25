package com.example.eureka.auth.infrastructure.persistence;

import com.example.eureka.auth.domain.Usuarios;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Búsqueda por correo del login, la recuperación de contraseña y el registro: sin distinguir
 * mayúsculas ni espacios. La normalización en la base (LOWER/TRIM) la hace la consulta JPQL; aquí
 * se prueba lo que hace el adaptador con el resultado.
 */
class UserRepositoryImplTest {

    private UserJpaRepository jpa;
    private UserRepositoryImpl repositorio;

    @BeforeEach
    void setUp() {
        jpa = mock(UserJpaRepository.class);
        repositorio = new UserRepositoryImpl(jpa);
    }

    @Test
    void buscaConElCorreoSinEspaciosYDevuelveLaUnicaCoincidencia() {
        Usuarios ana = usuario(7, "ana@uees.edu.ec");
        when(jpa.buscarPorCorreoNormalizado("ANA@uees.edu.ec")).thenReturn(List.of(ana));

        assertThat(repositorio.findByCorreo("  ANA@uees.edu.ec ")).isSameAs(ana);
        assertThat(repositorio.obtenerUsuarioCorreo("  ANA@uees.edu.ec ")).isSameAs(ana);
        assertThat(repositorio.obtenerIdPorCorreo("  ANA@uees.edu.ec ")).isEqualTo(7);
    }

    @Test
    void sinCoincidenciasDevuelveNull() {
        when(jpa.buscarPorCorreoNormalizado(any())).thenReturn(List.of());

        assertThat(repositorio.findByCorreo("nadie@uees.edu.ec")).isNull();
        assertThat(repositorio.obtenerIdPorCorreo("nadie@uees.edu.ec")).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void unCorreoVacioNoConsultaLaBase(String correo) {
        assertThat(repositorio.findByCorreo(correo)).isNull();
        verify(jpa, never()).buscarPorCorreoNormalizado(any());
    }

    @Test
    void siHayDosCuentasQueSoloDifierenEnMayusculasGanaLaExacta() {
        Usuarios minusculas = usuario(1, "ana@uees.edu.ec");
        Usuarios mayusculas = usuario(2, "Ana@uees.edu.ec");
        when(jpa.buscarPorCorreoNormalizado(any())).thenReturn(List.of(minusculas, mayusculas));

        assertThat(repositorio.findByCorreo("Ana@uees.edu.ec")).isSameAs(mayusculas);
        assertThat(repositorio.findByCorreo("ana@uees.edu.ec")).isSameAs(minusculas);
    }

    @Test
    void siHayDosCuentasYNingunaEsExactaNoAdivina() {
        when(jpa.buscarPorCorreoNormalizado(any()))
                .thenReturn(List.of(usuario(1, "ana@uees.edu.ec"), usuario(2, "Ana@uees.edu.ec")));

        assertThat(repositorio.findByCorreo("ANA@UEES.EDU.EC")).isNull();
    }

    private static Usuarios usuario(int id, String correo) {
        Usuarios usuario = new Usuarios();
        usuario.setId(id);
        usuario.setCorreo(correo);
        return usuario;
    }
}
