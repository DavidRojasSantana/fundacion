package com.fundacion.logica;

import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Mensaje;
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
 * Servicio encapsulado para adjuntos de mensajeria interna (PDF, JPG, PNG max 5 MB - RQ20 / CU17).
 */
@Service
public class AlmacenamientoAdjuntoMensajeServicio {

    private static final long MAX_BYTES = Mensaje.MAX_ADJUNTO_MB * 1024L * 1024L;
    private static final Map<String, String> FORMATOS_PERMITIDOS = Map.of(
            "application/pdf", ".pdf",
            "image/jpeg", ".jpg",
            "image/png", ".png"
    );

    private final Path directorioAdjuntos;

    public AlmacenamientoAdjuntoMensajeServicio(
            @Value("${app.uploads.dir:uploads}") String rutaBase) {
        this.directorioAdjuntos = Paths.get(rutaBase, "mensajes").toAbsolutePath().normalize();
    }

    public String guardarAdjunto(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ExcepcionDominio("ADJUNTO_VACIO", "No se selecciono ningun archivo adjunto");
        }
        if (archivo.getSize() > MAX_BYTES) {
            throw new ExcepcionDominio("ADJUNTO_INVALIDO",
                    "Solo se permiten archivos PDF, JPG o PNG de maximo 5 MB");
        }
        String mime = (archivo.getContentType() == null)
                ? ""
                : archivo.getContentType().toLowerCase(Locale.ROOT);
        String ext = FORMATOS_PERMITIDOS.get(mime);
        if (ext == null) {
            throw new ExcepcionDominio("ADJUNTO_INVALIDO",
                    "Solo se permiten archivos PDF, JPG o PNG de maximo 5 MB");
        }

        try {
            Files.createDirectories(directorioAdjuntos);
            String nombre = "adj-" + UUID.randomUUID() + ext;
            Path destino = directorioAdjuntos.resolve(nombre).normalize();
            if (!destino.startsWith(directorioAdjuntos)) {
                throw new ExcepcionDominio("RUTA_INVALIDA", "Nombre de archivo invalido");
            }
            Files.copy(archivo.getInputStream(), destino);
            return "/api/v1/mensajes/adjuntos/" + nombre;
        } catch (IOException ex) {
            throw new ExcepcionDominio("ERROR_ARCHIVO", "No fue posible almacenar el archivo adjunto");
        }
    }

    public byte[] leerAdjunto(String nombreArchivo) {
        if (nombreArchivo == null || !nombreArchivo.matches("^adj-[a-zA-Z0-9-]+\\.(pdf|jpg|png)$")) {
            throw new ExcepcionDominio("CURSO_NO_ENCONTRADO", "Adjunto no encontrado");
        }
        Path ruta = directorioAdjuntos.resolve(nombreArchivo).normalize();
        if (!ruta.startsWith(directorioAdjuntos) || !Files.exists(ruta)) {
            throw new ExcepcionDominio("CURSO_NO_ENCONTRADO", "Adjunto no encontrado");
        }
        try {
            return Files.readAllBytes(ruta);
        } catch (IOException ex) {
            throw new ExcepcionDominio("CURSO_NO_ENCONTRADO", "Error al leer el adjunto");
        }
    }
}
