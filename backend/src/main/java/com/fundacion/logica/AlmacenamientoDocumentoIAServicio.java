package com.fundacion.logica;

import com.fundacion.modelo.ExcepcionDominio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Servicio encapsulado para recibir documentacion oficial validada (PDF, DOCX, TXT, CSV max 15 MB - RQ28).
 */
@Service
public class AlmacenamientoDocumentoIAServicio {

    private static final Logger log = LoggerFactory.getLogger(AlmacenamientoDocumentoIAServicio.class);
    private static final long MAX_BYTES = 15L * 1024L * 1024L;
    private static final Set<String> EXTENSIONES_PERMITIDAS = Set.of("pdf", "docx", "txt", "csv");

    private final Path directorioDocumentos;

    public record ArchivoGuardadoIA(
            String nombreOriginal,
            String formato,
            String rutaAbsoluta
    ) {}

    public AlmacenamientoDocumentoIAServicio(
            @Value("${app.uploads.dir:/app/uploads}") String rutaBase) {
        this.directorioDocumentos = Paths.get(rutaBase, "ia").toAbsolutePath().normalize();
    }

    public ArchivoGuardadoIA guardarDocumento(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ExcepcionDominio("ARCHIVO_VACIO", "Seleccione un archivo de documentacion valido");
        }
        if (archivo.getSize() > MAX_BYTES) {
            throw new ExcepcionDominio("ARCHIVO_MUY_PESADO", "El documento no puede superar 15 MB");
        }
        String original = archivo.getOriginalFilename() == null ? "documento.txt" : archivo.getOriginalFilename();
        int punto = original.lastIndexOf('.');
        String ext = (punto > 0) ? original.substring(punto + 1).toLowerCase(Locale.ROOT) : "";
        if (!EXTENSIONES_PERMITIDAS.contains(ext)) {
            throw new ExcepcionDominio("FORMATO_NO_SOPORTADO",
                    "Solo se permiten archivos PDF, DOCX, TXT o CSV");
        }

        try {
            Files.createDirectories(directorioDocumentos);
            String nombreFisico = "doc-ia-" + UUID.randomUUID() + "." + ext;
            Path destino = directorioDocumentos.resolve(nombreFisico).normalize();
            if (!destino.startsWith(directorioDocumentos)) {
                throw new ExcepcionDominio("RUTA_INVALIDA", "Nombre de archivo no permitido");
            }
            Files.copy(archivo.getInputStream(), destino, StandardCopyOption.REPLACE_EXISTING);
            return new ArchivoGuardadoIA(original, ext.toUpperCase(Locale.ROOT), destino.toString());
        } catch (IOException ex) {
            log.error("Fallo de escritura en volumen IA ({}): {}", directorioDocumentos, ex.toString());
            throw new ExcepcionDominio("ERROR_ARCHIVO",
                    "No fue posible almacenar el documento de IA (" + ex.getClass().getSimpleName() + ")");
        }
    }
}
