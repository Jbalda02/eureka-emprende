package com.example.eureka.ia.domain.service;

import com.example.eureka.ia.domain.model.ContextoEmprendimientoIa;
import com.example.eureka.ia.domain.model.HitoIa;
import com.example.eureka.ia.domain.model.NegocioIa;
import com.example.eureka.ia.domain.model.PerfilIa;
import com.example.eureka.ia.domain.model.SolicitudRoadmapIa;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.example.eureka.ia.soporte.ContextosDePrueba.PERFIL_COMPLETO;
import static com.example.eureka.ia.soporte.ContextosDePrueba.indicadores;
import static org.assertj.core.api.Assertions.assertThat;

/** El roadmap se basa en los datos del NEGOCIO, no en el perfil personal del emprendedor (RF-12) */
class PromptsNegocioIaTest {

    private static final NegocioIa NEGOCIO = new NegocioIa("Emprendimiento - Servicio",
            List.of("Alimentos y bebidas", "Educación y Formación"), "Guayaquil", 2023,
            "Café de especialidad con gatos rescatados", "Los gatos se pueden adoptar",
            "Estudiantes universitarios");

    private static ContextoEmprendimientoIa contexto(PerfilIa perfil, NegocioIa negocio) {
        return new ContextoEmprendimientoIa(1, "Gato Café", "PUBLICADO", "Nació en 2023", "Dar hogar a gatos",
                perfil, indicadores(10, 9, "3.00", 1), "Crítica", List.of("Precio"), null, negocio);
    }

    private static String solicitud(ContextoEmprendimientoIa contexto) {
        return PromptsIa.solicitudRoadmap(new SolicitudRoadmapIa(contexto, List.of(new HitoIa("QR_ACTIVO", "QR"))));
    }

    @Test
    void elRoadmapRecibeLoQueOfreceElNegocioASuPublicoYSuDiferenciador() {
        String texto = solicitud(contexto(PERFIL_COMPLETO, NEGOCIO));

        assertThat(texto)
                .contains("- Tipo: Emprendimiento - Servicio")
                .contains("- Categorías: Alimentos y bebidas, Educación y Formación")
                .contains("- Ciudad: Guayaquil")
                .contains("- Año de creación: 2023")
                .contains("- Qué ofrece: Café de especialidad con gatos rescatados")
                .contains("- Público objetivo: Estudiantes universitarios")
                .contains("- Qué lo hace diferente: Los gatos se pueden adoptar")
                .contains("- Propósito o misión: Dar hogar a gatos");
        // El negocio va antes que el perfil, que es solo contexto secundario
        assertThat(texto.indexOf("Qué ofrece")).isLessThan(texto.indexOf("Contexto del emprendedor (secundario)"));
    }

    @Test
    void unPerfilSinDatosNoSeEnviaParaQueElRoadmapNoGireAlrededorDeCompletarlo() {
        String texto = solicitud(contexto(PerfilIa.VACIO, NEGOCIO));

        assertThat(texto).doesNotContain("Contexto del emprendedor").doesNotContain("Perfil del emprendedor");
    }

    @Test
    void delPerfilSoloSeEnvianLosAtributosRegistrados() {
        PerfilIa parcial = new PerfilIa("Alimentos", null, null, null, 2, null);

        assertThat(PromptsIa.datosPerfilRegistrados(parcial))
                .isEqualTo("- Sector: Alimentos\n- Tamaño del equipo: 2 personas\n");
    }

    @Test
    void sinDatosDelNegocioSeIndicaQueFaltanSinInventarlos() {
        String texto = PromptsIa.datosEmprendimiento(contexto(PERFIL_COMPLETO, null));

        assertThat(texto).contains("- Qué ofrece: sin registrar").contains("- Categorías: sin registrar")
                .contains("- Año de creación: sin registrar");
    }

    @Test
    void lasInstruccionesPonenAlNegocioEnElCentroYLaPlataformaComoSecundaria() {
        assertThat(PromptsIa.SISTEMA_ROADMAP)
                .contains("El roadmap es para ESTE negocio")
                .contains("son secundarias");
    }
}
