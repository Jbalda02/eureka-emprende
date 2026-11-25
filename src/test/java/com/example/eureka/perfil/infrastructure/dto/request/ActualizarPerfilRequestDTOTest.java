package com.example.eureka.perfil.infrastructure.dto.request;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Validación en el servidor del perfil extendido (RF-03). Valores límite del tamaño de equipo
 * (1 a 1000, provisional) y de las fechas.
 */
class ActualizarPerfilRequestDTOTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void iniciar() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    @Test
    void unPerfilCompletoEsValido() {
        assertThat(validador.validate(valido())).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 500, 999, 1000})
    void unTamanoDeEquipoDe1A1000EsValido(int tamano) {
        ActualizarPerfilRequestDTO datos = valido();
        datos.setTamanoEquipo(tamano);
        assertThat(validador.validate(datos)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1001})
    void unTamanoDeEquipoFueraDeRangoEsInvalido(int tamano) {
        ActualizarPerfilRequestDTO datos = valido();
        datos.setTamanoEquipo(tamano);
        assertThat(mensajes(datos)).hasSize(1).first().asString().startsWith("El tamaño del equipo debe ser como");
    }

    @Test
    void laFechaDeInicioPuedeSerHoyPeroNoManana() {
        ActualizarPerfilRequestDTO datos = valido();
        datos.setFechaInicioActividades(LocalDate.now());
        assertThat(validador.validate(datos)).isEmpty();

        datos.setFechaInicioActividades(LocalDate.now().plusDays(1));
        assertThat(mensajes(datos)).containsExactly("La fecha de inicio de actividades no puede ser futura");
    }

    @Test
    void faltanLosDatosBasicosObligatorios() {
        assertThat(mensajes(new ActualizarPerfilRequestDTO())).containsExactlyInAnyOrder(
                "El nombre es obligatorio", "El apellido es obligatorio", "El género es obligatorio",
                "El correo es obligatorio", "La fecha de nacimiento es obligatoria");
    }

    @Test
    void unGeneroOCorreoInvalidosYUnIdNegativoSeRechazan() {
        ActualizarPerfilRequestDTO datos = valido();
        datos.setGenero("Otro");
        datos.setCorreo("sin-arroba");
        datos.setSectorId(-3);
        datos.setFechaNacimiento(LocalDateTime.now().plusDays(1));
        assertThat(mensajes(datos)).containsExactlyInAnyOrder("El género debe ser Masculino o Femenino",
                "El correo no tiene un formato válido", "El sector no es válido",
                "La fecha de nacimiento debe estar en el pasado");
    }

    @Test
    void unNombreDe101CaracteresSeRechazaYDe100SeAcepta() {
        ActualizarPerfilRequestDTO datos = valido();
        datos.setNombre("a".repeat(100));
        assertThat(validador.validate(datos)).isEmpty();
        datos.setNombre("a".repeat(101));
        assertThat(mensajes(datos)).containsExactly("El nombre no puede superar los 100 caracteres");
    }

    private static Set<String> mensajes(ActualizarPerfilRequestDTO datos) {
        Set<ConstraintViolation<ActualizarPerfilRequestDTO>> violaciones = validador.validate(datos);
        return violaciones.stream().map(ConstraintViolation::getMessage).collect(java.util.stream.Collectors.toSet());
    }

    private static ActualizarPerfilRequestDTO valido() {
        ActualizarPerfilRequestDTO datos = new ActualizarPerfilRequestDTO();
        datos.setNombre("Ana");
        datos.setApellido("Pérez");
        datos.setGenero("Femenino");
        datos.setCorreo("ana@uees.edu.ec");
        datos.setFechaNacimiento(LocalDateTime.of(2001, 5, 10, 0, 0));
        datos.setSectorId(1);
        datos.setEtapaId(1);
        datos.setObjetivoId(1);
        datos.setFechaInicioActividades(LocalDate.of(2024, 3, 1));
        datos.setTamanoEquipo(3);
        datos.setCiudadId(33);
        return datos;
    }
}
