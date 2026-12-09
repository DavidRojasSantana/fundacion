package com.fundacion.logica;

import com.fundacion.modelo.Donacion;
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
 * Servicio encapsulado para validar y guardar comprobantes de donacion (PDF, JPG, PNG max 5 MB - RQ14).
 */
@Service
public class AlmacenamientoComprobanteServicio {

    private static final long MAX_BYTES = Donacion.MAX_COMPROBANTE_MB * 1024L * 1024L;
    private static final Map<String, String> FORMATOS_VALIDOS = Map.of(
            "application/pdf", ".pdf",
            "image/jpeg", ".jpg",
            "image/png", ".png"
    );

    private final Path directorioComprobantes;

    public AlmacenamientoComprobanteServicio(
            @Value("${app.uploads.dir:uploads}") String rutaBase) {
        this.directorioComprobantes = Paths.get(rutaBase, "comprobantes").toAbsolutePath().normalize();
    }

    public String guardarComprobante(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ExcepcionDominio("COMPROBANTE_VACIO", "Debe seleccionar un archivo de comprobante");
        }
        if (archivo.getSize() > MAX_BYTES) {
            throw new ExcepcionDominio("COMPROBANTE_INVALIDO",
                    "El comprobante debe ser PDF, JPG o PNG con peso maximo de 5 MB");
        }
        String mime = (archivo.getContentType() == null)
                ? ""
                : archivo.getContentType().toLowerCase(Locale.ROOT);
        String ext = FORMATOS_VALIDOS.get(mime);
        if (ext == null) {
            throw new ExcepcionDominio("COMPROBANTE_INVALIDO",
                    "El comprobante debe ser PDF, JPG o PNG con peso maximo de 5 MB");
        }

        try {
            Files.createDirectories(directorioComprobantes);
            String nombre = "comp-" + UUID.randomUUID() + ext;
            Path destino = directorioComprobantes.resolve(nombre).normalize();
            if (!destino.startsWith(directorioComprobantes)) {
                throw new ExcepcionDominio("RUTA_INVALIDA", "Ruta de archivo invalida");
            }
            Files.copy(archivo.getInputStream(), destino);
            return "/api/v1/superadmin/comprobantes/" + nombre;
        } catch (IOException ex) {
            throw new ExcepcionDominio("ERROR_ARCHIVO", "No fue posible almacenar el comprobante");
        }
    }

    public byte[] leerComprobante(String nombreArchivo) {
        if (nombreArchivo == null || !nombreArchivo.matches("^comp-[a-zA-Z0-9-]+\\.(pdf|jpg|png)$")) {
            throw new ExcepcionDominio("DONACION_NO_ENCONTRADA", "Comprobante no encontrado");
        }
        Path ruta = directorioComprobantes.resolve(nombreArchivo).normalize();
        if (!ruta.startsWith(directorioComprobantes) || !Files.exists(ruta)) {
            throw new ExcepcionDominio("DONACION_NO_ENCONTRADA", "Comprobante no encontrado");
        }
        try {
            return Files.readAllBytes(ruta);
        } catch (IOException ex) {
            throw new ExcepcionDominio("DONACION_NO_ENCONTRADA", "Error al leer el comprobante");
        }
    }
}
