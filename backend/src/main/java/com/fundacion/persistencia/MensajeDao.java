package com.fundacion.persistencia;

import com.fundacion.modelo.Mensaje;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MensajeDao extends IGenericDao<Mensaje, Long> {

    @Query("""
            SELECT m FROM Mensaje m
            WHERE m.cursoId = :cursoId
              AND (m.remitenteId = :usuarioId OR m.destinatarioId = :usuarioId)
            ORDER BY m.fechaEnvio ASC
            """)
    List<Mensaje> listarPorCursoYUsuario(
            @Param("cursoId") Long cursoId,
            @Param("usuarioId") Long usuarioId);
}
