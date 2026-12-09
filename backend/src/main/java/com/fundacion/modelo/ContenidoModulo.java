package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;

/**
 * Clase abstracta que abstrae el contenido de una clase (Video YouTube o Videollamada en Vivo).
 */
@Entity
@Table(name = "contenidos_modulo")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "tipo_clase", discriminatorType = DiscriminatorType.STRING, length = 25)
public abstract class ContenidoModulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Long id;

    @Column(name = "duracion_minutos")
    protected Integer duracionMinutos;

    protected ContenidoModulo() {
    }

    protected ContenidoModulo(Integer duracionMinutos) {
        if (duracionMinutos != null && duracionMinutos <= 0) {
            throw new ExcepcionDominio("DURACION_INVALIDA", "La duracion en minutos debe ser positiva");
        }
        this.duracionMinutos = duracionMinutos;
    }

    public abstract boolean validarEnlace();

    public abstract String obtenerRecurso();

    public Long getId() {
        return id;
    }

    public Integer getDuracionMinutos() {
        return duracionMinutos;
    }
}
