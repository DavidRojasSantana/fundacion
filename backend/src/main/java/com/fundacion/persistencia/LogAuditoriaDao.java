package com.fundacion.persistencia;

import com.fundacion.modelo.LogAuditoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public interface LogAuditoriaDao extends IGenericDao<LogAuditoria, Long> {

    Page<LogAuditoria> findAllByOrderByIdDesc(Pageable pageable);
}
