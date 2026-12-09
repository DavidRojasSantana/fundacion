package com.fundacion.persistencia;

import com.fundacion.modelo.Inscripcion;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InscripcionDao extends IGenericDao<Inscripcion, Long> {

    Optional<Inscripcion> findByEstudianteIdAndCursoId(Long estudianteId, Long cursoId);

    List<Inscripcion> findByEstudianteIdOrderByIdDesc(Long estudianteId);

    List<Inscripcion> findByCursoId(Long cursoId);

    default Optional<Inscripcion> buscarPorEstudianteYCurso(Long estId, Long cursoId) {
        return findByEstudianteIdAndCursoId(estId, cursoId);
    }

    default List<Inscripcion> listarPorCurso(Long cursoId) {
        return findByCursoId(cursoId);
    }
}
