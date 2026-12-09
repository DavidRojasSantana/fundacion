package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Contenido de modulo basado en un video de YouTube (RQ09).
 */
@Entity
@DiscriminatorValue("YOUTUBE")
public class ClaseVideoYouTube extends ContenidoModulo {

    public static final String DOMINIO_YOUTUBE = "youtube.com";
    private static final Pattern PATRON_YOUTUBE = Pattern.compile(
            "^(https?://)?(www\\.)?(youtube\\.com/watch\\?v=|youtube\\.com/embed/|youtu\\.be/)([A-Za-z0-9_-]{11}).*$"
    );

    @Column(name = "url_youtube", length = 500)
    private String urlYoutube;

    protected ClaseVideoYouTube() {
        super();
    }

    public ClaseVideoYouTube(String urlYoutube, Integer duracionMinutos) {
        super(duracionMinutos);
        this.urlYoutube = (urlYoutube == null) ? null : urlYoutube.trim();
        if (!validarEnlace()) {
            throw new ExcepcionDominio("YOUTUBE_INVALIDO", "El enlace no corresponde a una URL valida de YouTube");
        }
    }

    @Override
    public final boolean validarEnlace() {
        return urlYoutube != null && PATRON_YOUTUBE.matcher(urlYoutube).matches();
    }

    @Override
    public String obtenerRecurso() {
        return "https://www.youtube.com/embed/" + extraerVideoId();
    }

    public String extraerVideoId() {
        Matcher m = PATRON_YOUTUBE.matcher(urlYoutube);
        if (m.matches()) {
            return m.group(4);
        }
        throw new ExcepcionDominio("YOUTUBE_INVALIDO", "No fue posible extraer el identificador del video");
    }

    public String getUrlYoutube() {
        return urlYoutube;
    }
}
