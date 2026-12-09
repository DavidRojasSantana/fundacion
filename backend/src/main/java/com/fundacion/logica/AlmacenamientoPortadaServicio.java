package com.fundacion.logica;

import com.fundacion.modelo.Curso;
import com.fundacion.modelo.ExcepcionDominio;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Servicio encapsulado para validar y almacenar imagenes de portada (JPG/PNG/WebP max 2 MB - RQ07).
 */
@Service
public class AlmacenamientoPortadaServicio {

    private static final long MAX_BYTES_PORTADA = Curso.MAX_PORTADA_MB * 1024L * 1024L;
    private static final Map<String, String> TIPOS_PERMITIDOS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final Path directorioPortadas;

    public AlmacenamientoPortadaServicio(
            @Value("${app.uploads.dir:uploads}") String rutaBase) {
        this.directorioPortadas = Paths.get(rutaBase, "portadas").toAbsolutePath().normalize();
    }

    public String guardarPortada(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ExcepcionDominio("ARCHIVO_VACIO", "No se selecciono ningun archivo de imagen");
        }
        if (archivo.getSize() > MAX_BYTES_PORTADA) {
            throw new ExcepcionDominio("IMAGEN_MUY_PESADA",
                    "La imagen debe ser JPG, PNG o WebP y pesar maximo 2 MB");
        }
        String tipo = (archivo.getContentType() == null)
                ? ""
                : archivo.getContentType().toLowerCase(Locale.ROOT);
        String ext = TIPOS_PERMITIDOS.get(tipo);
        if (ext == null) {
            throw new ExcepcionDominio("FORMATO_IMAGEN_INVALIDO",
                    "La imagen debe ser JPG, PNG o WebP y pesar maximo 2 MB");
        }

        try {
            Files.createDirectories(directorioPortadas);
            String nombreSeguro = "portada-" + UUID.randomUUID() + ext;
            Path destino = directorioPortadas.resolve(nombreSeguro).normalize();
            if (!destino.startsWith(directorioPortadas)) {
                throw new ExcepcionDominio("RUTA_INVALIDA", "Nombre de archivo no permitido");
            }
            Files.copy(archivo.getInputStream(), destino);
            return "/api/v1/cursos/portadas/" + nombreSeguro;
        } catch (IOException ex) {
            throw new ExcepcionDominio("ERROR_GUARDADO_IMAGEN", "No fue posible almacenar la imagen de portada");
        }
    }

    public byte[] leerPortada(String nombreArchivo) {
        if (nombreArchivo == null || !nombreArchivo.matches("^portada-[a-zA-Z0-9-]+\\.(jpg|png|webp)$")) {
            throw new ExcepcionDominio("CURSO_NO_ENCONTRADO", "Portada no encontrada");
        }
        Path ruta = directorioPortadas.resolve(nombreArchivo).normalize();
        if (!ruta.startsWith(directorioPortadas) || !Files.exists(ruta)) {
            throw new ExcepcionDominio("CURSO_NO_ENCONTRADO", "Portada no encontrada");
        }
        try {
            return Files.readAllBytes(ruta);
        } catch (IOException ex) {
            throw new ExcepcionDominio("CURSO_NO_ENCONTRADO", "No fue posible leer la imagen");
        }
    }
}
