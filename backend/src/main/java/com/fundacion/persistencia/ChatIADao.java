package com.fundacion.persistencia;

import com.fundacion.modelo.ChatIA;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatIADao extends IGenericDao<ChatIA, Long> {

    List<ChatIA> findByActivoTrueOrderByIdAsc();

    default List<ChatIA> listarActivos() {
        return findByActivoTrueOrderByIdAsc();
    }
}
