package com.example.eureka.ia.application.service;

import com.example.eureka.ia.domain.model.PreciosIa;
import com.example.eureka.ia.domain.model.PreciosIa.PrecioModeloIa;
import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO;
import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO.DiaDTO;
import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO.GrupoDTO;
import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO.ModeloActivoDTO;
import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO.ModeloDTO;
import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO.PrecioDTO;
import com.example.eureka.ia.infrastructure.dto.response.ReporteConsumoIaDTO.TotalesDTO;
import com.example.eureka.ia.domain.model.ConsumoIa;
import com.example.eureka.ia.port.in.ReporteConsumoIaService;
import com.example.eureka.ia.port.out.IConsumoIaRepository;
import com.example.eureka.ia.port.out.IConsumoIaRepository.ConsumoAgrupadoIa;
import com.example.eureka.ia.port.out.ProveedorIa;
import com.example.eureka.shared.exception.DatosInvalidosException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Reporte de consumo de IA para el administrador (RF-33): llamadas, tokens y costo estimado por módulo,
 * modelo y día, con la proyección mensual. Lee la tabla consumos_ia (solo totales; nunca usuarios ni
 * contenido) y estima el costo con la tabla de precios configurada en AI_PRECIOS.
 */
@Service
public class ReporteConsumoIaServiceImpl implements ReporteConsumoIaService {

    static final int DIAS_POR_DEFECTO = 30;
    static final int DIAS_MAXIMOS = 366;
    static final String MONEDA = "USD";
    private static final String PROVEEDOR_PLANTILLA = "plantilla";

    private final IConsumoIaRepository consumos;
    private final ProveedorIa proveedorActivo;
    private final PreciosIa precios;
    private final ZoneId zona;
    private final Clock clock;

    public ReporteConsumoIaServiceImpl(IConsumoIaRepository consumos, ProveedorIa proveedorActivo,
                                       @Value("${app.ia.precios:}") String precios,
                                       @Value("${app.ia.reporte.zona:America/Guayaquil}") String zona,
                                       Clock clock) {
        this.consumos = consumos;
        this.proveedorActivo = proveedorActivo;
        this.precios = PreciosIa.desde(precios);
        this.zona = ZoneId.of(zona);
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ReporteConsumoIaDTO reporte(LocalDate desde, LocalDate hasta) {
        LocalDate fin = hasta != null ? hasta : LocalDate.now(clock.withZone(zona));
        LocalDate inicio = desde != null ? desde : fin.minusDays(DIAS_POR_DEFECTO - 1L);
        if (inicio.isAfter(fin)) {
            throw new DatosInvalidosException("desde", "La fecha inicial no puede ser posterior a la final");
        }
        int dias = (int) ChronoUnit.DAYS.between(inicio, fin) + 1;
        if (dias > DIAS_MAXIMOS) {
            throw new DatosInvalidosException("desde", "El rango puede tener como máximo " + DIAS_MAXIMOS + " días");
        }

        var desdeInstante = inicio.atStartOfDay(zona).toInstant();
        var hastaInstante = fin.plusDays(1).atStartOfDay(zona).toInstant();
        List<ConsumoAgrupadoIa> filas = consumos.agruparConsumo(desdeInstante, hastaInstante, zona.getId());

        // Acumuladores
        Map<LocalDate, Acumulado> porDia = new TreeMap<>();
        for (LocalDate d = inicio; !d.isAfter(fin); d = d.plusDays(1)) {
            porDia.put(d, new Acumulado());
        }
        Map<String, Acumulado> porModulo = new LinkedHashMap<>();
        Map<String, Acumulado> porModelo = new LinkedHashMap<>();
        Acumulado total = new Acumulado();
        long exitosas = 0;
        long degradadas = 0;
        long plantilla = 0;
        long llamadasExternasExitosas = 0;
        boolean modelosSinPrecio = false;

        for (ConsumoAgrupadoIa fila : filas) {
            long llamadas = valor(fila.getLlamadas());
            long entrada = valor(fila.getTokensEntrada());
            long salida = valor(fila.getTokensSalida());
            boolean esPlantilla = PROVEEDOR_PLANTILLA.equalsIgnoreCase(fila.getProveedor());
            PrecioModeloIa precio = esPlantilla ? null : precios.de(fila.getModelo()).orElse(null);
            BigDecimal costo = precio == null ? BigDecimal.ZERO : PreciosIa.costo(precio, entrada, salida);
            if (!esPlantilla && precio == null && (entrada > 0 || salida > 0)) {
                modelosSinPrecio = true;
            }

            total.sumar(llamadas, entrada, salida, costo);
            porModulo.computeIfAbsent(Objects.toString(fila.getModulo(), "SIN_MODULO"), k -> new Acumulado())
                    .sumar(llamadas, entrada, salida, costo);
            String claveModelo = fila.getProveedor() + "|" + Objects.toString(fila.getModelo(), "");
            porModelo.computeIfAbsent(claveModelo, k -> new Acumulado()).sumar(llamadas, entrada, salida, costo);
            LocalDate dia = LocalDate.parse(fila.getDia());
            porDia.computeIfAbsent(dia, k -> new Acumulado()).sumar(llamadas, entrada, salida, costo);

            String resultado = Objects.toString(fila.getResultado(), "");
            if (ConsumoIa.RESULTADO_EXITO.equals(resultado)) {
                exitosas += llamadas;
                if (!esPlantilla) {
                    llamadasExternasExitosas += llamadas;
                }
            } else if (ConsumoIa.RESULTADO_DEGRADADO.equals(resultado)) {
                degradadas += llamadas;
            } else if (ConsumoIa.RESULTADO_PLANTILLA.equals(resultado)) {
                plantilla += llamadas;
            }
        }

        BigDecimal promedio = llamadasExternasExitosas == 0 ? BigDecimal.ZERO
                : total.costo.divide(BigDecimal.valueOf(llamadasExternasExitosas), 6, RoundingMode.HALF_UP);
        BigDecimal proyeccion = total.costo.multiply(BigDecimal.valueOf(30))
                .divide(BigDecimal.valueOf(dias), 4, RoundingMode.HALF_UP);
        long usuarios = consumos.contarUsuarios(desdeInstante, hastaInstante);

        TotalesDTO totales = new TotalesDTO(total.llamadas, exitosas, degradadas, plantilla, total.entrada,
                total.salida, total.costo, promedio, proyeccion, usuarios, modelosSinPrecio);

        List<GrupoDTO> modulos = new ArrayList<>();
        porModulo.forEach((modulo, a) -> modulos.add(new GrupoDTO(modulo, a.llamadas, a.entrada, a.salida, a.costo)));

        List<ModeloDTO> modelos = new ArrayList<>();
        porModelo.forEach((clave, a) -> {
            String proveedor = clave.substring(0, clave.indexOf('|'));
            String modelo = clave.substring(clave.indexOf('|') + 1);
            PrecioDTO precio = PROVEEDOR_PLANTILLA.equalsIgnoreCase(proveedor) ? null
                    : precios.de(modelo).map(ReporteConsumoIaServiceImpl::aDto).orElse(null);
            modelos.add(new ModeloDTO(proveedor, modelo.isEmpty() ? null : modelo, a.llamadas, a.entrada, a.salida,
                    a.costo, precio));
        });
        modelos.sort((a, b) -> b.costoEstimado().compareTo(a.costoEstimado()));

        List<DiaDTO> listaDias = new ArrayList<>();
        porDia.forEach((dia, a) -> listaDias.add(new DiaDTO(dia, a.llamadas, a.entrada, a.salida, a.costo)));

        return new ReporteConsumoIaDTO(inicio, fin, dias, MONEDA, modeloActivo(), totales, modulos, modelos, listaDias,
                precios.todos().stream().map(ReporteConsumoIaServiceImpl::aDto).toList());
    }

    private ModeloActivoDTO modeloActivo() {
        String modelo = proveedorActivo.modelo();
        PrecioDTO precio = proveedorActivo.esExterno() ? precios.de(modelo).map(ReporteConsumoIaServiceImpl::aDto).orElse(null)
                : null;
        return new ModeloActivoDTO(proveedorActivo.nombre(), modelo, proveedorActivo.esExterno(), precio);
    }

    private static PrecioDTO aDto(PrecioModeloIa p) {
        return new PrecioDTO(p.modelo(), p.entradaPorMillon(), p.salidaPorMillon());
    }

    private static long valor(Long numero) {
        return numero == null ? 0 : numero;
    }

    private static final class Acumulado {
        long llamadas;
        long entrada;
        long salida;
        BigDecimal costo = BigDecimal.ZERO;

        void sumar(long llamadas, long entrada, long salida, BigDecimal costo) {
            this.llamadas += llamadas;
            this.entrada += entrada;
            this.salida += salida;
            this.costo = this.costo.add(costo);
        }
    }
}
