package com.fundacion.bean;

import com.fundacion.modelo.ExcepcionDominio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Manejador defensivo global de excepciones (evita caidas o exposicion de trazas internas).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ExcepcionDominio.class)
    public ResponseEntity<Map<String, Object>> manejarExcepcionDominio(ExcepcionDominio ex) {
        HttpStatus status = switch (ex.getCodigoError()) {
            case "ACCESO_DENEGADO", "REQUIERE_PREMIUM", "MODULO_BLOQUEADO",
                    "MODULOS_PENDIENTES", "LIMITE_INTENTOS",
                    "CORREO_NO_VERIFICADO", "CUENTA_INACTIVA", "ACCION_NO_PERMITIDA" -> HttpStatus.FORBIDDEN;
            case "CREDENCIALES_INVALIDAS", "WEBHOOK_INVALIDO" -> HttpStatus.UNAUTHORIZED;
            case "ENFRIAMIENTO_OTP" -> HttpStatus.TOO_MANY_REQUESTS;
            case "USUARIO_NO_ENCONTRADO", "CURSO_NO_ENCONTRADO", "MODULO_NO_ENCONTRADO",
                    "SIN_EVALUACION", "SIN_EXAMEN_FINAL",
                    "DONACION_NO_ENCONTRADA", "CHAT_NO_ENCONTRADO" -> HttpStatus.NOT_FOUND;
            case "CORREO_DUPLICADO", "YA_INSCRITO", "ORDEN_DUPLICADO" -> HttpStatus.CONFLICT;
            default -> HttpStatus.BAD_REQUEST;
        };
        return construirRespuesta(status, ex.getCodigoError(), ex.getMessage(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> manejarValidacionCampos(MethodArgumentNotValidException ex) {
        Map<String, String> erroresCampo = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            erroresCampo.put(error.getField(), error.getDefaultMessage());
        }
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "VALIDACION_FORMULARIO",
                "Por favor verifique los campos ingresados",
                erroresCampo
        );
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> manejarArchivoDemasiadoGrande(MaxUploadSizeExceededException ex) {
        return construirRespuesta(
                HttpStatus.BAD_REQUEST,
                "ARCHIVO_MUY_PESADO",
                "El archivo supera el tamano maximo permitido por el servidor (15 MB)",
                null
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> manejarIntegridadReferencial(DataIntegrityViolationException ex) {
        log.warn("Restriccion de integridad de base de datos: {}", ex.getMostSpecificCause().getMessage());
        return construirRespuesta(
                HttpStatus.CONFLICT,
                "REGISTRO_RELACIONADO",
                "No es posible completar la operacion porque existen registros vinculados",
                null
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> manejarAccesoDenegado(AccessDeniedException ex) {
        return construirRespuesta(
                HttpStatus.FORBIDDEN,
                "ACCESO_DENEGADO",
                "No cuenta con permisos suficientes para esta operacion",
                null
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> manejarErrorInesperado(Exception ex) {
        log.error("Error inesperado controlado en capa bean", ex);
        return construirRespuesta(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "ERROR_INTERNO",
                "Ocurrio un error inesperado al procesar la solicitud",
                null
        );
    }

    private ResponseEntity<Map<String, Object>> construirRespuesta(
            HttpStatus status, String codigo, String mensaje, Object detalles) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("timestamp", LocalDateTime.now().toString());
        cuerpo.put("estadoHttp", status.value());
        cuerpo.put("codigo", codigo);
        cuerpo.put("mensaje", mensaje);
        if (detalles != null) {
            cuerpo.put("detalles", detalles);
        }
        return ResponseEntity.status(status).body(cuerpo);
    }
}
