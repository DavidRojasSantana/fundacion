package com.fundacion.persistencia;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.List;
import java.util.Optional;

/**
 * Interfaz generica DAO (Abstraccion de persistencia alineada con DIAGRAMA_CLASES_POO.md).
 */
@NoRepositoryBean
public interface IGenericDao<T, ID> extends JpaRepository<T, ID> {

    default T guardar(T entidad) {
        return save(entidad);
    }

    default Optional<T> buscarPorId(ID id) {
        return findById(id);
    }

    default List<T> listarTodos() {
        return findAll();
    }

    default void eliminarPorId(ID id) {
        deleteById(id);
    }
}
