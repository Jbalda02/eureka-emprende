package com.example.eureka.shared.exception;

import com.example.eureka.auth.exception.CustomExceptionValidations;
import com.example.eureka.shared.logging.CorrelationIdFilter;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Único manejador global de errores de la API. Todos los errores salen con el cuerpo uniforme
 * {@link RespuestaError} y su código HTTP:
 * <ul>
 *   <li>400: {@link BusinessException} sin estado propio, Bean Validation, JSON mal formado,
 *       parámetros faltantes o de tipo incorrecto, {@link IllegalArgumentException}.</li>
 *   <li>401: credenciales inválidas en el login y demás {@link AuthenticationException}.</li>
 *   <li>403: {@link AccessDeniedException} ({@code @PreAuthorize}) y {@link AccesoDenegadoException}.</li>
 *   <li>404: {@link RecursoNoEncontradoException}, {@link EntityNotFoundException},
 *       {@link NoSuchElementException} y rutas inexistentes.</li>
 *   <li>500: cualquier otra excepción, con un mensaje genérico; el detalle solo va al log.</li>
 * </ul>
 * Las excepciones estándar de Spring MVC (405, 413, 415, ...) las resuelve la clase base con su código
 * y aquí solo se reescribe el cuerpo. No debe existir otro {@code @RestControllerAdvice} con un
 * manejador de {@code Exception}: con dos, el que gana depende del orden de escaneo (era el bug de
 * las {@code BusinessException} respondidas con 500). Catálogo en {@code docs/api/errores.md}.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    static final String MENSAJE_ERROR_INTERNO = "Ha ocurrido un error interno. Intenta nuevamente más tarde.";
    static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos";
    static final String MENSAJE_NO_AUTENTICADO = "Debes iniciar sesión para acceder a este recurso";
    static final String MENSAJE_ACCESO_DENEGADO = "No tienes permiso para realizar esta acción";
    static final String MENSAJE_NO_ENCONTRADO = "El recurso solicitado no existe";
    static final String MENSAJE_SOLICITUD_INVALIDA = "La solicitud no es válida";
    static final String MENSAJE_JSON_INVALIDO = "El cuerpo de la solicitud no es un JSON válido";

    /** Nombres de clase calificados (com.example.Clase): delatan un mensaje técnico */
    private static final Pattern NOMBRE_DE_CLASE = Pattern.compile("\\b[a-z][a-z0-9_]*(\\.[a-z0-9_]+)+\\.[A-Z]\\w*");
    /** Palabras típicas de mensajes de librerías o de la JVM, que no deben llegar al cliente */
    private static final Pattern TEXTO_TECNICO = Pattern.compile(
            "exception|sql|jdbc|hibernate|could not|unable to|cannot |must not|\\bnull\\b", Pattern.CASE_INSENSITIVE);
    private static final int LARGO_MAXIMO_MENSAJE = 300;

    // ---------------------------------------------------------------- errores de la aplicación

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Object> manejarNegocio(BusinessException ex, WebRequest request) {
        if (ex.getStatus().is5xxServerError()) {
            return errorInterno(ex, request);
        }
        List<RespuestaError.ErrorDeCampo> errores = ex instanceof DatosInvalidosException datos
                ? limpiar(datos.getErrores()) : null;
        return responder(ex.getStatus(), ex.getCodigo(), mensajeSeguro(ex.getMessage(), mensajePorEstado(ex.getStatus())),
                null, request, errores);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Object> manejarEntidadNoEncontrada(EntityNotFoundException ex, WebRequest request) {
        return responder(HttpStatus.NOT_FOUND, CodigoError.RECURSO_NO_ENCONTRADO,
                mensajeSeguro(ex.getMessage(), MENSAJE_NO_ENCONTRADO), null, request);
    }

    /** {@code Optional.orElseThrow()} sin argumento: el mensaje ("No value present") no sirve al cliente */
    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Object> manejarElementoInexistente(NoSuchElementException ex, WebRequest request) {
        return responder(HttpStatus.NOT_FOUND, CodigoError.RECURSO_NO_ENCONTRADO, MENSAJE_NO_ENCONTRADO, null, request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> manejarArgumentoInvalido(IllegalArgumentException ex, WebRequest request) {
        return responder(HttpStatus.BAD_REQUEST, CodigoError.SOLICITUD_INVALIDA,
                mensajeSeguro(ex.getMessage(), MENSAJE_SOLICITUD_INVALIDA), null, request);
    }

    @ExceptionHandler(CustomExceptionValidations.class)
    public ResponseEntity<Object> manejarValidacionPropia(CustomExceptionValidations ex, WebRequest request) {
        return responder(HttpStatus.BAD_REQUEST, CodigoError.SOLICITUD_INVALIDA,
                mensajeSeguro(ex.getMessage(), MENSAJE_SOLICITUD_INVALIDA), null, request);
    }

    /** Bean Validation sobre parámetros de beans {@code @Validated} */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> manejarRestricciones(ConstraintViolationException ex, WebRequest request) {
        List<String> mensajes = ex.getConstraintViolations() == null ? List.of()
                : ex.getConstraintViolations().stream().map(ConstraintViolation::getMessage).toList();
        List<RespuestaError.ErrorDeCampo> errores = ex.getConstraintViolations() == null ? List.of()
                : ex.getConstraintViolations().stream()
                .map(v -> new RespuestaError.ErrorDeCampo(ultimoNodo(v.getPropertyPath()), v.getMessage()))
                .toList();
        return responder(HttpStatus.BAD_REQUEST, CodigoError.DATOS_INVALIDOS, unir(mensajes), null, request,
                limpiar(errores));
    }

    // ---------------------------------------------------------------- seguridad

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> manejarAutenticacion(AuthenticationException ex, WebRequest request) {
        // Mismo mensaje para correo inexistente, contraseña incorrecta o cuenta bloqueada: no revela qué cuentas existen
        boolean credenciales = ex instanceof BadCredentialsException
                || ex instanceof UsernameNotFoundException
                || ex instanceof AccountStatusException;
        return credenciales
                ? responder(HttpStatus.UNAUTHORIZED, CodigoError.CREDENCIALES_INVALIDAS, MENSAJE_CREDENCIALES, null, request)
                : responder(HttpStatus.UNAUTHORIZED, CodigoError.NO_AUTENTICADO, MENSAJE_NO_AUTENTICADO, null, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> manejarAccesoDenegado(AccessDeniedException ex, WebRequest request) {
        return responder(HttpStatus.FORBIDDEN, CodigoError.ACCESO_DENEGADO, MENSAJE_ACCESO_DENEGADO, null, request);
    }

    // ---------------------------------------------------------------- último recurso

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> manejarInesperada(Exception ex, WebRequest request) {
        return errorInterno(ex, request);
    }

    // ---------------------------------------------------------------- excepciones estándar de Spring MVC

    /**
     * Punto común de la clase base: conserva el código HTTP que eligió Spring y reemplaza el cuerpo
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        if (request instanceof ServletWebRequest servlet) {
            HttpServletResponse response = servlet.getResponse();
            if (response != null && response.isCommitted()) {
                return null;
            }
        }
        if (statusCode.is5xxServerError()) {
            return statusCode.value() == HttpStatus.SERVICE_UNAVAILABLE.value()
                    ? responder(statusCode, CodigoError.SERVICIO_NO_DISPONIBLE,
                    "El servicio no respondió a tiempo. Intenta nuevamente.", headers, request)
                    : errorInterno(ex, request);
        }
        if (statusCode.value() == HttpStatus.NOT_ACCEPTABLE.value()) {
            // El cliente no acepta JSON: no se puede escribir un cuerpo en ningún formato que entienda
            registrarErrorCliente(statusCode, CodigoError.porEstado(statusCode), ex.getMessage(), request);
            return ResponseEntity.status(statusCode).headers(headers).build();
        }
        return describirErrorDeSpring(ex, statusCode, headers, request);
    }

    private ResponseEntity<Object> describirErrorDeSpring(Exception ex, HttpStatusCode status, HttpHeaders headers,
                                                          WebRequest request) {
        if (ex instanceof MethodArgumentNotValidException invalido) {
            return responder(status, CodigoError.DATOS_INVALIDOS,
                    unirMensajes(invalido.getBindingResult().getAllErrors()), headers, request,
                    erroresDe(invalido.getBindingResult().getAllErrors(), null));
        }
        if (ex instanceof HandlerMethodValidationException invalido) {
            List<RespuestaError.ErrorDeCampo> errores = new ArrayList<>();
            invalido.getParameterValidationResults().forEach(resultado -> errores.addAll(erroresDe(
                    resultado.getResolvableErrors(), resultado.getMethodParameter().getParameterName())));
            return responder(status, CodigoError.DATOS_INVALIDOS, unirMensajes(invalido.getAllErrors()), headers, request,
                    limpiar(errores));
        }
        if (ex instanceof HttpMessageNotReadableException ilegible) {
            String mensaje = mensajeCuerpoIlegible(ilegible);
            String campo = campoIlegible(ilegible);
            return responder(status, CodigoError.DATOS_INVALIDOS, mensaje, headers, request,
                    campo == null ? null : List.of(new RespuestaError.ErrorDeCampo(campo, mensaje)));
        }
        if (ex instanceof TypeMismatchException tipo) {
            String nombre = tipo instanceof MethodArgumentTypeMismatchException argumento
                    ? argumento.getName() : tipo.getPropertyName();
            String mensaje = nombre == null ? "Un parámetro tiene un valor inválido"
                    : "El parámetro '" + nombre + "' tiene un valor inválido";
            return responder(status, CodigoError.DATOS_INVALIDOS, mensaje, headers, request,
                    nombre == null ? null : List.of(new RespuestaError.ErrorDeCampo(nombre, mensaje)));
        }
        if (ex instanceof MissingServletRequestParameterException faltante) {
            String mensaje = "Falta el parámetro obligatorio '" + faltante.getParameterName() + "'";
            return responder(status, CodigoError.DATOS_INVALIDOS, mensaje, headers, request,
                    List.of(new RespuestaError.ErrorDeCampo(faltante.getParameterName(), mensaje)));
        }
        if (ex instanceof MissingServletRequestPartException faltante) {
            String mensaje = "Falta la parte obligatoria '" + faltante.getRequestPartName() + "'";
            return responder(status, CodigoError.DATOS_INVALIDOS, mensaje, headers, request,
                    List.of(new RespuestaError.ErrorDeCampo(faltante.getRequestPartName(), mensaje)));
        }
        if (ex instanceof MissingRequestHeaderException faltante) {
            return responder(status, CodigoError.DATOS_INVALIDOS,
                    "Falta la cabecera obligatoria '" + faltante.getHeaderName() + "'", headers, request);
        }
        if (ex instanceof ServletRequestBindingException) {
            return responder(status, CodigoError.DATOS_INVALIDOS, MENSAJE_SOLICITUD_INVALIDA, headers, request);
        }
        if (ex instanceof HttpRequestMethodNotSupportedException) {
            return responder(status, CodigoError.METODO_NO_PERMITIDO,
                    "El método HTTP no está permitido para esta ruta", headers, request);
        }
        if (ex instanceof HttpMediaTypeNotSupportedException) {
            return responder(status, CodigoError.TIPO_CONTENIDO_NO_SOPORTADO,
                    "El tipo de contenido de la solicitud no está soportado", headers, request);
        }
        if (ex instanceof MaxUploadSizeExceededException) {
            return responder(status, CodigoError.ARCHIVO_DEMASIADO_GRANDE,
                    "El archivo supera el tamaño máximo permitido", headers, request);
        }
        if (ex instanceof NoResourceFoundException || ex instanceof NoHandlerFoundException) {
            return responder(status, CodigoError.RECURSO_NO_ENCONTRADO, MENSAJE_NO_ENCONTRADO, headers, request);
        }
        if (ex instanceof ResponseStatusException conEstado) {
            return responder(status, CodigoError.porEstado(status),
                    mensajeSeguro(conEstado.getReason(), mensajePorEstado(status)), headers, request);
        }
        return responder(status, CodigoError.porEstado(status), mensajePorEstado(status), headers, request);
    }

    // ---------------------------------------------------------------- utilidades

    private ResponseEntity<Object> errorInterno(Exception ex, WebRequest request) {
        log.error("modulo=api resultado={} status=500 peticion={} correlationId={}",
                CodigoError.ERROR_INTERNO, peticion(request), correlationId(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(RespuestaError.de(HttpStatus.INTERNAL_SERVER_ERROR, CodigoError.ERROR_INTERNO, MENSAJE_ERROR_INTERNO));
    }

    private ResponseEntity<Object> responder(HttpStatusCode status, String codigo, String mensaje, HttpHeaders headers,
                                             WebRequest request) {
        return responder(status, codigo, mensaje, headers, request, null);
    }

    private ResponseEntity<Object> responder(HttpStatusCode status, String codigo, String mensaje, HttpHeaders headers,
                                             WebRequest request, List<RespuestaError.ErrorDeCampo> errores) {
        registrarErrorCliente(status, codigo, mensaje, request);
        ResponseEntity.BodyBuilder respuesta = ResponseEntity.status(status);
        if (headers != null) {
            respuesta.headers(headers);
        }
        return respuesta.body(RespuestaError.de(status, codigo, mensaje, errores));
    }

    /**
     * Errores de Bean Validation por campo. Los de campo usan su ruta ("emprendimiento.ciudad"); los de
     * objeto, el nombre del parámetro si se conoce o null
     */
    private static List<RespuestaError.ErrorDeCampo> erroresDe(Collection<? extends MessageSourceResolvable> errores,
                                                              String parametro) {
        List<RespuestaError.ErrorDeCampo> resultado = new ArrayList<>();
        for (MessageSourceResolvable error : errores) {
            String campo = error instanceof FieldError deCampo ? deCampo.getField() : parametro;
            resultado.add(new RespuestaError.ErrorDeCampo(campo, error.getDefaultMessage()));
        }
        return limpiar(resultado);
    }

    /** Mensajes seguros, sin repetidos y en orden estable (por campo y mensaje) */
    private static List<RespuestaError.ErrorDeCampo> limpiar(List<RespuestaError.ErrorDeCampo> errores) {
        if (errores == null) {
            return null;
        }
        return errores.stream()
                .filter(e -> e.mensaje() != null)
                .map(e -> new RespuestaError.ErrorDeCampo(e.campo(), mensajeSeguro(e.mensaje(), "Hay datos con un formato inválido")))
                .distinct()
                .sorted(Comparator.comparing((RespuestaError.ErrorDeCampo e) -> e.campo() == null ? "" : e.campo())
                        .thenComparing(RespuestaError.ErrorDeCampo::mensaje))
                .toList();
    }

    private static String ultimoNodo(Path ruta) {
        String nombre = null;
        if (ruta != null) {
            for (Path.Node nodo : ruta) {
                nombre = nodo.getName();
            }
        }
        return nombre;
    }

    /** Campo del JSON que no se pudo leer (p. ej. una fecha mal escrita); null si no se sabe */
    private static String campoIlegible(HttpMessageNotReadableException ex) {
        if (ex.getCause() instanceof UnrecognizedPropertyException desconocido) {
            return desconocido.getPropertyName();
        }
        String campo = ex.getCause() instanceof JsonMappingException mapeo ? ruta(mapeo.getPath()) : "";
        return campo.isEmpty() ? null : campo;
    }

    private static void registrarErrorCliente(HttpStatusCode status, String codigo, String mensaje, WebRequest request) {
        log.warn("modulo=api resultado={} status={} peticion={} correlationId={} mensaje={}",
                codigo, status.value(), peticion(request), correlationId(), mensaje);
    }

    private static String peticion(WebRequest request) {
        if (request instanceof ServletWebRequest servlet) {
            HttpServletRequest http = servlet.getRequest();
            return http.getMethod() + " " + rutaSinSecretos(http.getRequestURI());
        }
        return "-";
    }

    /** Token de un QR en la ruta ({@code /v1/qr/<token>}): en el log se reemplaza por asteriscos */
    private static final java.util.regex.Pattern RUTA_TOKEN_QR =
            java.util.regex.Pattern.compile("(/v1/qr/)(?!emprendimiento(?:/|$))[^/?;]+");

    /** La ruta tal como va al log: sin tokens (RNF-15: los logs nunca llevan secretos) */
    static String rutaSinSecretos(String ruta) {
        return ruta == null ? "-" : RUTA_TOKEN_QR.matcher(ruta).replaceFirst("$1****");
    }

    private static String correlationId() {
        String id = MDC.get(CorrelationIdFilter.CLAVE_MDC);
        return id == null ? "-" : id;
    }

    /**
     * El mensaje de la excepción solo llega al cliente si lo escribió la aplicación para él;
     * los mensajes técnicos (de librerías, con nombres de clase, SQL, etc.) se reemplazan
     */
    static String mensajeSeguro(String mensaje, String porDefecto) {
        if (mensaje == null || mensaje.isBlank() || mensaje.length() > LARGO_MAXIMO_MENSAJE
                || NOMBRE_DE_CLASE.matcher(mensaje).find() || TEXTO_TECNICO.matcher(mensaje).find()) {
            return porDefecto;
        }
        return mensaje;
    }

    private static String mensajePorEstado(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> MENSAJE_NO_AUTENTICADO;
            case 403 -> MENSAJE_ACCESO_DENEGADO;
            case 404 -> MENSAJE_NO_ENCONTRADO;
            case 405 -> "El método HTTP no está permitido para esta ruta";
            case 409 -> "La solicitud entra en conflicto con el estado actual del recurso";
            default -> status.is5xxServerError() ? MENSAJE_ERROR_INTERNO : MENSAJE_SOLICITUD_INVALIDA;
        };
    }

    private static String unirMensajes(Collection<? extends MessageSourceResolvable> errores) {
        return unir(errores.stream().map(MessageSourceResolvable::getDefaultMessage).toList());
    }

    private static String unir(Collection<String> mensajes) {
        String unidos = mensajes.stream()
                .filter(Objects::nonNull)
                .map(m -> mensajeSeguro(m, "Hay datos con un formato inválido"))
                .distinct()
                .sorted()
                .collect(Collectors.joining(". "));
        return unidos.isEmpty() ? "Hay datos con un formato inválido" : unidos;
    }

    private static String mensajeCuerpoIlegible(HttpMessageNotReadableException ex) {
        Throwable causa = ex.getCause();
        String campo = causa instanceof JsonMappingException mapeo ? ruta(mapeo.getPath()) : "";

        if (ex.getMostSpecificCause() instanceof DateTimeParseException) {
            String donde = campo.isEmpty() ? "" : " en el campo '" + campo + "'";
            return "Formato de fecha inválido" + donde
                    + ". Usa el formato ISO 8601, por ejemplo 2026-11-24 o 2026-11-24T15:30:00";
        }
        if (causa instanceof UnrecognizedPropertyException desconocido) {
            return "El campo '" + desconocido.getPropertyName() + "' no es reconocido";
        }
        if (!campo.isEmpty()) {
            return "El campo '" + campo + "' tiene un valor o formato inválido";
        }
        String mensaje = ex.getMessage();
        if (mensaje != null && mensaje.startsWith("Required request body is missing")) {
            return "El cuerpo de la solicitud es obligatorio";
        }
        return MENSAJE_JSON_INVALIDO;
    }

    private static String ruta(List<JsonMappingException.Reference> referencias) {
        StringBuilder ruta = new StringBuilder();
        for (JsonMappingException.Reference referencia : referencias) {
            if (referencia.getFieldName() != null) {
                if (!ruta.isEmpty()) {
                    ruta.append('.');
                }
                ruta.append(referencia.getFieldName());
            } else if (referencia.getIndex() >= 0) {
                ruta.append('[').append(referencia.getIndex()).append(']');
            }
        }
        return ruta.toString();
    }
}
