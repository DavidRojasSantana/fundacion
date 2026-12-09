package com.fundacion.persistencia;

import com.fundacion.modelo.CodigoVerificacion;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CodigoVerificacionDao extends IGenericDao<CodigoVerificacion, Long> {

    Optional<CodigoVerificacion> findFirstByUsuarioIdAndPropositoAndUsadoFalseOrderByIdDesc(
            Long usuarioId, String proposito);

    default Optional<CodigoVerificacion> buscarUltimoVigente(Long usuarioId, String proposito) {
        return findFirstByUsuarioIdAndPropositoAndUsadoFalseOrderByIdDesc(usuarioId, proposito);
    }
}
