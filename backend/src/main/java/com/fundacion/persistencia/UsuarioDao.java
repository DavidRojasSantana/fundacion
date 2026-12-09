package com.fundacion.persistencia;

import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
public interface UsuarioDao extends IGenericDao<Usuario, Long> {

    Optional<Usuario> findByCorreo(String correo);

    boolean existsByCorreo(String correo);

    default Optional<Usuario> buscarPorCorreo(String correo) {
        if (correo == null) {
            return Optional.empty();
        }
        return findByCorreo(correo.trim().toLowerCase(Locale.ROOT));
    }

    default boolean existePorCorreo(String correo) {
        if (correo == null) {
            return false;
        }
        return existsByCorreo(correo.trim().toLowerCase(Locale.ROOT));
    }

    @Query("""
            SELECT u FROM Usuario u
            WHERE (:patronBusqueda = ''
                   OR LOWER(u.correo) LIKE :patronBusqueda
                   OR LOWER(u.nombres) LIKE :patronBusqueda
                   OR LOWER(u.apellidos) LIKE :patronBusqueda)
              AND (:rol = '' OR u.rolColumna = :rol)
              AND (:estado = '' OR u.estado = :estado)
            ORDER BY u.id DESC
            """)
    Page<Usuario> buscarConFiltros(
            @Param("patronBusqueda") String patronBusqueda,
            @Param("rol") String rol,
            @Param("estado") String estado,
            Pageable pageable);

    @Query("SELECT e FROM Estudiante e WHERE e.tipoMembresia = 'PREMIUM' AND e.fechaFinPremium < :fecha")
    List<Estudiante> listarPremiumVencidos(@Param("fecha") LocalDateTime fecha);

    @Query("""
            SELECT e FROM Estudiante e
            WHERE e.tipoMembresia = 'PREMIUM'
              AND e.fechaFinPremium BETWEEN :desde AND :hasta
            """)
    List<Estudiante> listarPremiumPorVencer(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta);
}
