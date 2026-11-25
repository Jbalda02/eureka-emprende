package com.example.eureka.perfil.port.in;

import com.example.eureka.perfil.domain.model.TipoCatalogo;
import com.example.eureka.perfil.infrastructure.dto.request.CatalogoRequestDTO;
import com.example.eureka.perfil.infrastructure.dto.response.CatalogosPerfilDTO;
import com.example.eureka.perfil.infrastructure.dto.response.ElementoCatalogoDTO;

import java.util.List;

/**
 * Catálogos del perfil de emprendedor: sector, etapa y objetivo (RF-02). La lectura es para cualquier
 * usuario con sesión; crear, editar y borrar, solo para ADMINISTRADOR (lo exige el controlador).
 */
public interface CatalogoPerfilService {

    List<ElementoCatalogoDTO> listar(TipoCatalogo tipo, boolean incluirInactivos);

    /** Los tres catálogos, solo los elementos activos */
    CatalogosPerfilDTO listarParaFormulario();

    ElementoCatalogoDTO obtener(TipoCatalogo tipo, Integer id);

    ElementoCatalogoDTO crear(TipoCatalogo tipo, CatalogoRequestDTO datos);

    ElementoCatalogoDTO actualizar(TipoCatalogo tipo, Integer id, CatalogoRequestDTO datos);

    /**
     * @throws com.example.eureka.shared.exception.BusinessException 409 CONFLICTO si algún perfil lo usa
     */
    void eliminar(TipoCatalogo tipo, Integer id);
}
