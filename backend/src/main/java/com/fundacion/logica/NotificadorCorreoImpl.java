package com.fundacion.logica;

import com.fundacion.modelo.ExcepcionDominio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Properties;

/**
 * Servicio asincrono de notificaciones por correo con soporte SMTP dinamico
 * configurado desde el panel del Superusuario (con cifrado AES-256-GCM) y
 * hasta 3 reintentos automaticos ante fallos temporales (CU21 / HU21).
 */
@Service
public class NotificadorCorreoImpl implements INotificable {

    private static final Logger log = LoggerFactory.getLogger(NotificadorCorreoImpl.class);
    private static final int MAX_INTENTOS = 3;

    private final JavaMailSender mailSenderDefecto;
    private final ConfiguracionCtrl configuracionCtrl;
    private final String remitenteDefecto;

    public NotificadorCorreoImpl(JavaMailSender mailSenderDefecto, String remitenteDefecto) {
        this(mailSenderDefecto, null, remitenteDefecto);
    }

    @Autowired
    public NotificadorCorreoImpl(
            JavaMailSender mailSenderDefecto,
            ConfiguracionCtrl configuracionCtrl,
            @Value("${app.mail.from:no-reply@fundacion.org}") String remitenteDefecto) {
        this.mailSenderDefecto = mailSenderDefecto;
        this.configuracionCtrl = configuracionCtrl;
        this.remitenteDefecto = remitenteDefecto;
    }

    @Override
    @Async
    public void enviarCorreo(String destino, String asunto, String cuerpo) {
        for (int intento = 1; intento <= MAX_INTENTOS; intento++) {
            try {
                enviarSincrono(destino, asunto, cuerpo);
                log.info("Correo enviado a {} en intento {}/{}", destino, intento, MAX_INTENTOS);
                return;
            } catch (Exception ex) {
                log.warn("Intento {}/{} fallido al enviar correo SMTP a {}: {}",
                        intento, MAX_INTENTOS, destino, ex.getMessage());
                if (intento < MAX_INTENTOS) {
                    try {
                        Thread.sleep(1500L * intento);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
        }
    }

    /** Prueba sincrona directa desde el panel Superusuario para verificar credenciales SMTP reales. */
    @Override
    public void enviarCorreoPruebaDirecto(String destino) {
        if (destino == null || destino.isBlank() || !destino.contains("@")) {
            throw new ExcepcionDominio("CORREO_INVALIDO", "Ingrese un correo destinatario valido para la prueba");
        }
        try {
            enviarSincrono(
                    destino.trim(),
                    "Prueba SMTP exitosa — Plataforma Educativa Fundación",
                    "¡Hola!\n\nTu servidor de correos SMTP real ha sido configurado correctamente desde el Panel del Superusuario.\n"
                            + "A partir de ahora los códigos OTP, recibos de donación y recordatorios se enviarán automáticamente."
            );
        } catch (Exception ex) {
            throw new ExcepcionDominio("ERROR_SMTP", "No se pudo enviar el correo de prueba: " + ex.getMessage());
        }
    }

    private void enviarSincrono(String destino, String asunto, String cuerpo) {
        JavaMailSender sender = mailSenderDefecto;
        String from = remitenteDefecto;

        if (configuracionCtrl != null) {
            ConfiguracionCtrl.ConfigSmtpInterna cfg = configuracionCtrl.obtenerConfigSmtpInterna();
            if (cfg.host() != null && !cfg.host().isBlank()) {
                JavaMailSenderImpl dinamico = new JavaMailSenderImpl();
                dinamico.setHost(cfg.host());
                dinamico.setPort(cfg.port());
                if (cfg.user() != null && !cfg.user().isBlank()) {
                    dinamico.setUsername(cfg.user());
                    dinamico.setPassword(cfg.password());
                }
                Properties props = dinamico.getJavaMailProperties();
                props.put("mail.transport.protocol", "smtp");
                props.put("mail.smtp.auth", String.valueOf(cfg.user() != null && !cfg.user().isBlank()));
                props.put("mail.smtp.starttls.enable", String.valueOf(cfg.tls()));
                props.put("mail.smtp.ssl.enable", String.valueOf(cfg.port() == 465));
                props.put("mail.smtp.connectiontimeout", "8000");
                props.put("mail.smtp.timeout", "8000");
                sender = dinamico;
                if (cfg.from() != null && !cfg.from().isBlank()) {
                    from = cfg.from();
                }
            }
        }

        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(from);
        mensaje.setTo(destino);
        mensaje.setSubject(asunto);
        mensaje.setText(cuerpo);
        sender.send(mensaje);
    }
}
