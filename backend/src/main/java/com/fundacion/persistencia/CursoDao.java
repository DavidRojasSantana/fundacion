package com.fundacion.persistencia;

import com.fundacion.modelo.Curso;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CursoDao extends IGenericDao<Curso, Long> {

    List<Curso> findByEstadoPublicacionOrderByIdDesc(String estadoPublicacion);

    List<Curso> findByDocenteIdOrderByIdDesc(Long docenteId);

    default List<Curso> listarPublicados() {
        return findByEstadoPublicacionOrderByIdDesc(Curso.ESTADO_PUBLICADO);
    }

    default List<Curso> listarPorDocente(Long docenteId) {
        return findByDocenteIdOrderByIdDesc(docenteId);
    }
}
