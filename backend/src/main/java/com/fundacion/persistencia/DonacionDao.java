package com.fundacion.persistencia;

import com.fundacion.modelo.Donacion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DonacionDao extends IGenericDao<Donacion, Long> {

    List<Donacion> findByEstudianteIdOrderByIdDesc(Long estudianteId);

    Page<Donacion> findByEstudianteIdOrderByIdDesc(Long estudianteId, Pageable pageable);

    List<Donacion> findByEstadoOrderByIdDesc(String estado);

    List<Donacion> findAllByOrderByIdDesc();

    Optional<Donacion> findByReferenciaTransaccion(String referenciaTransaccion);

    default List<Donacion> listarPorEstudiante(Long estId) {
        return findByEstudianteIdOrderByIdDesc(estId);
    }

    default Optional<Donacion> buscarPorReferencia(String ref) {
        return findByReferenciaTransaccion(ref);
    }
}
