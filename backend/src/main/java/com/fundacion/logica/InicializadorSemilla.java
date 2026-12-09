package com.fundacion.logica;

import com.fundacion.modelo.ChatIA;
import com.fundacion.modelo.ConfiguracionSistema;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.ChatIADao;
import com.fundacion.persistencia.ConfiguracionSistemaDao;
import com.fundacion.persistencia.UsuarioDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inicializador idempotente (Sprint 0): garantiza que exista el Superusuario inicial
 * y el parametro de monto fijo mensual de donacion al levantar en Windows o Ubuntu.
 */
@Component
public class InicializadorSemilla implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(InicializadorSemilla.class);

    private final UsuarioDao usuarioDao;
    private final ConfiguracionSistemaDao configuracionDao;
    private final ChatIADao chatIADao;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminNombres;
    private final String adminApellidos;
    private final String montoBaseInicial;

    public InicializadorSemilla(
            UsuarioDao usuarioDao,
            ConfiguracionSistemaDao configuracionDao,
            ChatIADao chatIADao,
            PasswordEncoder passwordEncoder,
            @Value("${app.superadmin.email}") String adminEmail,
            @Value("${app.superadmin.password}") String adminPassword,
            @Value("${app.superadmin.nombres}") String adminNombres,
            @Value("${app.superadmin.apellidos}") String adminApellidos,
            @Value("${app.donation.base-amount}") String montoBaseInicial) {
        this.usuarioDao = usuarioDao;
        this.configuracionDao = configuracionDao;
        this.chatIADao = chatIADao;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminNombres = adminNombres;
        this.adminApellidos = adminApellidos;
        this.montoBaseInicial = montoBaseInicial;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Superusuario admin;
        var existente = usuarioDao.buscarPorCorreo(adminEmail);
        if (existente.isEmpty()) {
            admin = new Superusuario(
                    adminEmail,
                    passwordEncoder.encode(adminPassword),
                    adminNombres,
                    adminApellidos
            );
            admin = (Superusuario) usuarioDao.guardar(admin);
            log.info("Superusuario inicial creado exitosamente: {}", admin.getCorreo());
        } else if (existente.get() instanceof Superusuario sup) {
            admin = sup;
        } else {
            admin = null;
        }

        if (configuracionDao.buscarPorId(ConfiguracionSistema.CLAVE_MONTO_DONACION_BASE).isEmpty()) {
            Long idAdmin = (admin != null) ? admin.getId() : null;
            configuracionDao.guardar(new ConfiguracionSistema(
                    ConfiguracionSistema.CLAVE_MONTO_DONACION_BASE,
                    montoBaseInicial,
                    idAdmin
            ));
            log.info("Parametro MONTHLY_DONATION_BASE_AMOUNT inicializado en {}", montoBaseInicial);
        }

        if (configuracionDao.buscarPorId(ConfiguracionSistema.CLAVE_CATEGORIAS_CURSOS).isEmpty()) {
            Long idAdmin = (admin != null) ? admin.getId() : null;
            configuracionDao.guardar(new ConfiguracionSistema(
                    ConfiguracionSistema.CLAVE_CATEGORIAS_CURSOS,
                    ConfiguracionSistema.CATEGORIAS_POR_DEFECTO,
                    idAdmin
            ));
        }

        if (admin != null && chatIADao.count() == 0) {
            chatIADao.guardar(new ChatIA(
                    "Asistente Orientativo de Fonoaudiología",
                    "Fonoaudiología",
                    "Orientación inicial sobre habla, lenguaje, voz, audición y deglución basada en guías oficiales de la fundación.",
                    Curso.ACCESO_GRATUITO,
                    "AVISO IMPORTANTE: Esta herramienta de Inteligencia Artificial ofrece únicamente orientación informativa preliminar y NO reemplaza la consulta, evaluación ni diagnóstico de un profesional especialista en fonoaudiología.",
                    admin
            ));
            log.info("Chat IA inicial de Fonoaudiologia creado por defecto");
        }
    }
}
