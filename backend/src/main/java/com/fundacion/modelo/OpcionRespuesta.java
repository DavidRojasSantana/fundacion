package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Opcion de respuesta dentro de una Pregunta autocalificable (RQ12).
 */
@Entity
@Table(name = "opciones_respuesta")
public class OpcionRespuesta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pregunta_id", nullable = false)
    private Pregunta pregunta;

    @Column(name = "texto", nullable = false, length = 500)
    private String texto;

    @Column(name = "correcta", nullable = false)
    private boolean correcta;

    protected OpcionRespuesta() {
    }

    public OpcionRespuesta(String texto, boolean correcta) {
        this(null, texto, correcta);
    }

    public OpcionRespuesta(Long id, String texto, boolean correcta) {
        if (texto == null || texto.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El texto de la opcion no puede ser vacio");
        }
        this.id = id;
        this.texto = texto.trim();
        this.correcta = correcta;
    }

    void vincularPregunta(Pregunta pregunta) {
        this.pregunta = pregunta;
    }

    public Long getId() {
        return id;
    }

    public String getTexto() {
        return texto;
    }

    public boolean esCorrecta() {
        return correcta;
    }
}
