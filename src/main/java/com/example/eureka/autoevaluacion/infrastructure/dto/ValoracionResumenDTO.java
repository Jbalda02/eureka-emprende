package com.example.eureka.autoevaluacion.infrastructure.dto;

import java.time.LocalDateTime;

public class ValoracionResumenDTO {
    private Integer idValoracion;
    private LocalDateTime fechaValoracion;
    private String tipoFormulario;
    private Double promedio;
    /** T4.4: QR, ENLACE o null (valoraciones anteriores al Sprint 4) */
    private String canalOrigen;

    public String getCanalOrigen() {
        return canalOrigen;
    }

    public void setCanalOrigen(String canalOrigen) {
        this.canalOrigen = canalOrigen;
    }

    // Getters y setters
    public Integer getIdValoracion() {
        return idValoracion;
    }

    public void setIdValoracion(Integer idValoracion) {
        this.idValoracion = idValoracion;
    }

    public LocalDateTime getFechaValoracion() {
        return fechaValoracion;
    }

    public void setFechaValoracion(LocalDateTime fechaValoracion) {
        this.fechaValoracion = fechaValoracion;
    }

    public String getTipoFormulario() {
        return tipoFormulario;
    }

    public void setTipoFormulario(String tipoFormulario) {
        this.tipoFormulario = tipoFormulario;
    }

    public Double getPromedio() {
        return promedio;
    }

    public void setPromedio(Double promedio) {
        this.promedio = promedio;
    }

}