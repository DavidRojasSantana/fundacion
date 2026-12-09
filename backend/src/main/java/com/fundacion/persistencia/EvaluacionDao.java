package com.fundacion.persistencia;

import com.fundacion.modelo.EvaluacionBase;
import com.fundacion.modelo.ExamenFinal;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EvaluacionDao extends IGenericDao<EvaluacionBase, Long> {

    @Query("SELECT ef FROM ExamenFinal ef WHERE ef.cursoId = :cursoId")
    Optional<ExamenFinal> buscarExamenFinalPorCurso(@Param("cursoId") Long cursoId);
}
