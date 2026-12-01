package com.example.eureka.parametros.application.service;

import com.example.eureka.parametros.domain.model.ParametroSistema;
import com.example.eureka.parametros.domain.model.UmbralAutoevaluacion;
import com.example.eureka.parametros.infrastructure.dto.response.UmbralAutoevaluacionDTO;
import com.example.eureka.parametros.port.in.ParametrosService;
import com.example.eureka.parametros.port.out.IParametroSistemaRepository;
import com.example.eureka.shared.logging.RegistroOperacion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;

/** Parámetros del sistema (RF-11b). Hoy, el umbral de disparo de la autoevaluación (RF-10) */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParametrosServiceImpl implements ParametrosService {

    static final String MODULO = "parametros";
    static final String DESCRIPCION_UMBRAL =
            "Promedio de estrellas (1.0 a 5.0) por debajo del cual una valoración pide una autoevaluación";

    private final IParametroSistemaRepository repositorio;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public BigDecimal umbralAutoevaluacion() {
        return repositorio.findById(UmbralAutoevaluacion.CLAVE)
                .map(this::interpretar)
                .orElseGet(() -> {
                    RegistroOperacion.warn(log, MODULO, "leer_umbral", "sin_fila_usa_por_defecto", null);
                    return UmbralAutoevaluacion.POR_DEFECTO;
                });
    }

    @Override
    @Transactional(readOnly = true)
    public UmbralAutoevaluacionDTO obtenerUmbral() {
        ParametroSistema fila = repositorio.findById(UmbralAutoevaluacion.CLAVE).orElse(null);
        return fila == null ? aDto(UmbralAutoevaluacion.POR_DEFECTO, null) : aDto(interpretar(fila), fila);
    }

    @Override
    @Transactional
    public UmbralAutoevaluacionDTO actualizarUmbral(BigDecimal umbral, Integer idAdministrador) {
        BigDecimal nuevo;
        try {
            nuevo = UmbralAutoevaluacion.validar(umbral);
        } catch (RuntimeException e) {
            RegistroOperacion.warn(log, MODULO, "actualizar_umbral", "valor_invalido", idAdministrador);
            throw e;
        }
        ParametroSistema fila = repositorio.findById(UmbralAutoevaluacion.CLAVE).orElseGet(() -> {
            ParametroSistema creada = new ParametroSistema();
            creada.setClave(UmbralAutoevaluacion.CLAVE);
            creada.setDescripcion(DESCRIPCION_UMBRAL);
            return creada;
        });
        String anterior = fila.getValor();
        fila.setValor(nuevo.toPlainString());
        fila.setFechaActualizacion(OffsetDateTime.now(clock));
        fila.setIdUsuarioActualizacion(idAdministrador);
        ParametroSistema guardada = repositorio.save(fila);
        RegistroOperacion.info(log, MODULO, "actualizar_umbral", "actualizado", idAdministrador,
                "anterior=" + (anterior == null ? "-" : anterior) + " nuevo=" + nuevo.toPlainString());
        return aDto(nuevo, guardada);
    }

    private BigDecimal interpretar(ParametroSistema fila) {
        try {
            BigDecimal valor = new BigDecimal(fila.getValor().trim());
            if (valor.compareTo(UmbralAutoevaluacion.MINIMO) >= 0 && valor.compareTo(UmbralAutoevaluacion.MAXIMO) <= 0) {
                return valor;
            }
        } catch (RuntimeException e) {
            // se registra abajo y se usa el valor por defecto
        }
        RegistroOperacion.warn(log, MODULO, "leer_umbral", "valor_ilegible_usa_por_defecto", null);
        return UmbralAutoevaluacion.POR_DEFECTO;
    }

    private static UmbralAutoevaluacionDTO aDto(BigDecimal umbral, ParametroSistema fila) {
        return new UmbralAutoevaluacionDTO(umbral.setScale(1, java.math.RoundingMode.HALF_UP),
                UmbralAutoevaluacion.MINIMO, UmbralAutoevaluacion.MAXIMO, UmbralAutoevaluacion.PASO,
                fila == null || fila.getFechaActualizacion() == null ? null : fila.getFechaActualizacion().toInstant(),
                fila == null ? null : fila.getIdUsuarioActualizacion());
    }
}
