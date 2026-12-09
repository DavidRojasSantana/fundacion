package com.fundacion.persistencia;

import com.fundacion.modelo.DocumentoIA;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentoIADao extends IGenericDao<DocumentoIA, Long> {

    List<DocumentoIA> findByChatIaIdOrderByIdDesc(Long chatIaId);

    long countByChatIaIdAndEstadoIndexacion(Long chatIaId, String estadoIndexacion);
}
