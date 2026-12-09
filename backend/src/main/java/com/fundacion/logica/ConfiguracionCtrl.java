package com.fundacion.logica;

import com.fundacion.modelo.ConfiguracionSistema;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.LogAuditoria;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.ConfiguracionSistemaDao;
import com.fundacion.persistencia.LogAuditoriaDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Controlador de logica para parametros globales de la plataforma:
 * monto fijo mensual de donacion y catalogo oficial de categorias (CU22 / HU22).
 */
@Service
public class ConfiguracionCtrl {

    private final ConfiguracionSistemaDao configuracionDao;
    private final LogAuditoriaDao auditoriaDao;
    private final CifradoSecretosServicio cifradoServicio;
    private final double montoDefecto;
    private final String urlPublicaDefecto;

    public record ConfiguracionSeo(
            String nombreSitio,
            String descripcion,
            String palabrasClave,
            String ciudadPais,
            String urlPublica,
            String googleSiteVerification
    ) {}

    public record ConfiguracionIntegracionesVista(
            String pagoModo,
            String pagoMoneda,
            String wompiPublicKey,
            boolean tieneWompiIntegrity,
            String wompiIntegrityEnmascarada,
            boolean tieneWompiEvents,
            String wompiEventsEnmascarada,
            String instruccionesBanco,
            String smtpHost,
            int smtpPort,
            String smtpUser,
            boolean tieneSmtpPassword,
            String smtpFrom,
            boolean smtpTls
    ) {}

    public record GuardarIntegracionesReq(
            String pagoModo,
            String pagoMoneda,
            String wompiPublicKey,
            String wompiIntegritySecret,
            String wompiEventsSecret,
            String instruccionesBanco,
            String smtpHost,
            Integer smtpPort,
            String smtpUser,
            String smtpPassword,
            String smtpFrom,
            Boolean smtpTls
    ) {}

    public record ConfigSmtpInterna(
            String host, int port, String user, String password, String from, boolean tls
    ) {}

    public record ConfigWompiInterna(
            String modo, String moneda, String publicKey, String integritySecret, String eventsSecret, String urlPublica
    ) {}

    public ConfiguracionCtrl(ConfiguracionSistemaDao configuracionDao,
                             LogAuditoriaDao auditoriaDao,
                             double montoDefecto) {
        this(configuracionDao, auditoriaDao, null, montoDefecto, "http://localhost");
    }

    @Autowired
    public ConfiguracionCtrl(ConfiguracionSistemaDao configuracionDao,
                             LogAuditoriaDao auditoriaDao,
                             CifradoSecretosServicio cifradoServicio,
                             @Value("${app.donation.base-amount:25.00}") double montoDefecto,
                             @Value("${APP_PUBLIC_BASE_URL:http://localhost}") String urlPublicaDefecto) {
        this.configuracionDao = configuracionDao;
        this.auditoriaDao = auditoriaDao;
        this.cifradoServicio = cifradoServicio;
        this.montoDefecto = montoDefecto;
        this.urlPublicaDefecto = (urlPublicaDefecto == null || urlPublicaDefecto.isBlank())
                ? "http://localhost" : urlPublicaDefecto.trim().replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public double obtenerMontoBaseDonacion() {
        return configuracionDao.buscarPorId(ConfiguracionSistema.CLAVE_MONTO_DONACION_BASE)
                .map(ConfiguracionSistema::obtenerDouble)
                .orElse(montoDefecto);
    }

    @Transactional(readOnly = true)
    public List<String> obtenerCategoriasCursos() {
        String crudas = configuracionDao.buscarPorId(ConfiguracionSistema.CLAVE_CATEGORIAS_CURSOS)
                .map(ConfiguracionSistema::getValor)
                .orElse(ConfiguracionSistema.CATEGORIAS_POR_DEFECTO);
        return Arrays.stream(crudas.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @Transactional
    public void actualizarConfiguracionGlobal(Superusuario admin, double nuevoMontoBase, List<String> categorias) {
        if (admin == null || !admin.estaActivo()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo el Superusuario puede modificar la configuracion global");
        }
        if (Double.isNaN(nuevoMontoBase) || nuevoMontoBase <= 0) {
            throw new ExcepcionDominio("MONTO_INVALIDO",
                    "El monto fijo mensual debe ser mayor a cero y las categorias no pueden estar vacias");
        }
        if (categorias == null || categorias.isEmpty()) {
            throw new ExcepcionDominio("CATEGORIAS_VACIAS",
                    "El monto fijo mensual debe ser mayor a cero y las categorias no pueden estar vacias");
        }

        Set<String> normalizadasVistas = new LinkedHashSet<>();
        List<String> limpias = new ArrayList<>();
        for (String cat : categorias) {
            if (cat == null || cat.isBlank()) {
                throw new ExcepcionDominio("CATEGORIA_VACIA",
                        "Las categorias no pueden estar vacias ni duplicadas");
            }
            String limpia = cat.trim();
            String llave = limpia.toLowerCase(Locale.ROOT);
            if (!normalizadasVistas.add(llave)) {
                throw new ExcepcionDominio("CATEGORIA_DUPLICADA",
                        "Categoria duplicada detectada: " + limpia);
            }
            limpias.add(limpia);
        }

        String montoTexto = String.format(Locale.US, "%.2f", nuevoMontoBase);
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_MONTO_DONACION_BASE, montoTexto, admin);
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_CATEGORIAS_CURSOS, String.join(",", limpias), admin);

        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(),
                "ACTUALIZAR_CONFIG_GLOBAL",
                "ConfiguracionSistema",
                "MontoBase=" + montoTexto + " | Categorias=" + limpias.size()
        ));
    }

    @Transactional(readOnly = true)
    public ConfiguracionSeo obtenerConfiguracionSeo() {
        return new ConfiguracionSeo(
                obtenerTexto(ConfiguracionSistema.CLAVE_SEO_NOMBRE_SITIO, "Plataforma Educativa Fundación"),
                obtenerTexto(ConfiguracionSistema.CLAVE_SEO_DESCRIPCION,
                        "Cursos virtuales gratuitos y Premium de fonoaudiología, lenguaje, inclusión educativa y orientación con Inteligencia Artificial."),
                obtenerTexto(ConfiguracionSistema.CLAVE_SEO_PALABRAS_CLAVE,
                        "cursos virtuales, fonoaudiología, lenguaje infantil, inclusión educativa, fundación, certificados, asistente IA"),
                obtenerTexto(ConfiguracionSistema.CLAVE_SEO_CIUDAD_PAIS, "Colombia"),
                obtenerTexto(ConfiguracionSistema.CLAVE_SEO_URL_PUBLICA, urlPublicaDefecto).replaceAll("/+$", ""),
                obtenerTexto(ConfiguracionSistema.CLAVE_SEO_GOOGLE_VERIFICACION, "")
        );
    }

    @Transactional
    public ConfiguracionSeo actualizarConfiguracionSeo(Superusuario admin, ConfiguracionSeo nueva) {
        if (admin == null || !admin.estaActivo()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo el Superusuario puede modificar la configuracion SEO");
        }
        if (nueva == null || nueva.nombreSitio() == null || nueva.nombreSitio().isBlank()
                || nueva.descripcion() == null || nueva.descripcion().isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Nombre del sitio y descripcion SEO son obligatorios");
        }
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_SEO_NOMBRE_SITIO, nueva.nombreSitio().trim(), admin);
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_SEO_DESCRIPCION, nueva.descripcion().trim(), admin);
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_SEO_PALABRAS_CLAVE,
                nueva.palabrasClave() == null ? "" : nueva.palabrasClave().trim(), admin);
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_SEO_CIUDAD_PAIS,
                nueva.ciudadPais() == null ? "" : nueva.ciudadPais().trim(), admin);
        String urlLimpia = (nueva.urlPublica() == null || nueva.urlPublica().isBlank())
                ? urlPublicaDefecto : nueva.urlPublica().trim().replaceAll("/+$", "");
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_SEO_URL_PUBLICA, urlLimpia, admin);

        String verif = nueva.googleSiteVerification() == null ? "" : nueva.googleSiteVerification().trim();
        if (verif.isEmpty()) {
            configuracionDao.eliminarPorId(ConfiguracionSistema.CLAVE_SEO_GOOGLE_VERIFICACION);
        } else {
            guardarOActualizarClave(ConfiguracionSistema.CLAVE_SEO_GOOGLE_VERIFICACION, verif, admin);
        }
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "ACTUALIZAR_CONFIG_SEO", "ConfiguracionSistema", urlLimpia));
        return obtenerConfiguracionSeo();
    }

    @Transactional(readOnly = true)
    public ConfiguracionIntegracionesVista obtenerIntegracionesAdmin(Superusuario admin) {
        if (admin == null || !admin.estaActivo()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Operacion exclusiva del Superusuario");
        }
        String integrityPlano = descifrarClave(ConfiguracionSistema.CLAVE_WOMPI_INTEGRITY_SECRET);
        String eventsPlano = descifrarClave(ConfiguracionSistema.CLAVE_WOMPI_EVENTS_SECRET);
        String smtpPassPlano = descifrarClave(ConfiguracionSistema.CLAVE_SMTP_PASSWORD);
        int puerto = 587;
        try {
            puerto = Integer.parseInt(obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_PORT, "587"));
        } catch (NumberFormatException ignored) {
        }
        return new ConfiguracionIntegracionesVista(
                obtenerTexto(ConfiguracionSistema.CLAVE_PAGO_MODO, "SANDBOX"),
                obtenerTexto(ConfiguracionSistema.CLAVE_PAGO_MONEDA, "USD"),
                obtenerTexto(ConfiguracionSistema.CLAVE_WOMPI_PUBLIC_KEY, ""),
                !integrityPlano.isBlank(),
                CifradoSecretosServicio.enmascarar(integrityPlano),
                !eventsPlano.isBlank(),
                CifradoSecretosServicio.enmascarar(eventsPlano),
                obtenerTexto(ConfiguracionSistema.CLAVE_BANCO_INSTRUCCIONES,
                        "Transferencia bancaria / Nequi / Daviplata — adjunta tu comprobante en el formulario."),
                obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_HOST, ""),
                puerto,
                obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_USER, ""),
                !smtpPassPlano.isBlank(),
                obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_FROM, "no-reply@fundacion.org"),
                Boolean.parseBoolean(obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_TLS, "true"))
        );
    }

    @Transactional
    public ConfiguracionIntegracionesVista guardarIntegracionesAdmin(Superusuario admin, GuardarIntegracionesReq req) {
        if (admin == null || !admin.estaActivo()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Operacion exclusiva del Superusuario");
        }
        String modo = (req.pagoModo() != null && "WOMPI".equalsIgnoreCase(req.pagoModo().trim())) ? "WOMPI" : "SANDBOX";
        String moneda = (req.pagoMoneda() != null && "COP".equalsIgnoreCase(req.pagoMoneda().trim())) ? "COP" : "USD";
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_PAGO_MODO, modo, admin);
        guardarOActualizarClave(ConfiguracionSistema.CLAVE_PAGO_MONEDA, moneda, admin);
        guardarOActualizarOpcional(ConfiguracionSistema.CLAVE_WOMPI_PUBLIC_KEY, req.wompiPublicKey(), admin);
        guardarOActualizarOpcional(ConfiguracionSistema.CLAVE_BANCO_INSTRUCCIONES, req.instruccionesBanco(), admin);

        if (req.wompiIntegritySecret() != null && !req.wompiIntegritySecret().isBlank()) {
            guardarOActualizarClave(ConfiguracionSistema.CLAVE_WOMPI_INTEGRITY_SECRET, cifrarSiDisponible(req.wompiIntegritySecret()), admin);
        }
        if (req.wompiEventsSecret() != null && !req.wompiEventsSecret().isBlank()) {
            guardarOActualizarClave(ConfiguracionSistema.CLAVE_WOMPI_EVENTS_SECRET, cifrarSiDisponible(req.wompiEventsSecret()), admin);
        }

        guardarOActualizarOpcional(ConfiguracionSistema.CLAVE_SMTP_HOST, req.smtpHost(), admin);
        if (req.smtpPort() != null && req.smtpPort() > 0 && req.smtpPort() <= 65535) {
            guardarOActualizarClave(ConfiguracionSistema.CLAVE_SMTP_PORT, String.valueOf(req.smtpPort()), admin);
        }
        guardarOActualizarOpcional(ConfiguracionSistema.CLAVE_SMTP_USER, req.smtpUser(), admin);
        if (req.smtpPassword() != null && !req.smtpPassword().isBlank()) {
            guardarOActualizarClave(ConfiguracionSistema.CLAVE_SMTP_PASSWORD, cifrarSiDisponible(req.smtpPassword()), admin);
        }
        guardarOActualizarOpcional(ConfiguracionSistema.CLAVE_SMTP_FROM, req.smtpFrom(), admin);
        if (req.smtpTls() != null) {
            guardarOActualizarClave(ConfiguracionSistema.CLAVE_SMTP_TLS, String.valueOf(req.smtpTls()), admin);
        }

        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "ACTUALIZAR_INTEGRACIONES_PROD", "ConfiguracionSistema",
                "Pago=" + modo + " (" + moneda + ") | SMTP=" + (req.smtpHost() != null ? req.smtpHost() : "sin cambios")));
        return obtenerIntegracionesAdmin(admin);
    }

    @Transactional(readOnly = true)
    public ConfigSmtpInterna obtenerConfigSmtpInterna() {
        String host = obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_HOST, "");
        int port = 587;
        try {
            port = Integer.parseInt(obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_PORT, "587"));
        } catch (NumberFormatException ignored) {
        }
        return new ConfigSmtpInterna(
                host,
                port,
                obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_USER, ""),
                descifrarClave(ConfiguracionSistema.CLAVE_SMTP_PASSWORD),
                obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_FROM, "no-reply@fundacion.org"),
                Boolean.parseBoolean(obtenerTexto(ConfiguracionSistema.CLAVE_SMTP_TLS, "true"))
        );
    }

    @Transactional(readOnly = true)
    public ConfigWompiInterna obtenerConfigWompiInterna() {
        return new ConfigWompiInterna(
                obtenerTexto(ConfiguracionSistema.CLAVE_PAGO_MODO, "SANDBOX"),
                obtenerTexto(ConfiguracionSistema.CLAVE_PAGO_MONEDA, "USD"),
                obtenerTexto(ConfiguracionSistema.CLAVE_WOMPI_PUBLIC_KEY, ""),
                descifrarClave(ConfiguracionSistema.CLAVE_WOMPI_INTEGRITY_SECRET),
                descifrarClave(ConfiguracionSistema.CLAVE_WOMPI_EVENTS_SECRET),
                obtenerConfiguracionSeo().urlPublica()
        );
    }

    private String cifrarSiDisponible(String plano) {
        return cifradoServicio != null ? cifradoServicio.cifrar(plano) : plano.trim();
    }

    private String descifrarClave(String clave) {
        String raw = obtenerTexto(clave, "");
        return cifradoServicio != null ? cifradoServicio.descifrar(raw) : raw;
    }

    private void guardarOActualizarOpcional(String clave, String valor, Superusuario admin) {
        if (valor == null) return;
        String limpio = valor.trim();
        if (limpio.isEmpty()) {
            configuracionDao.eliminarPorId(clave);
        } else {
            guardarOActualizarClave(clave, limpio, admin);
        }
    }

    private String obtenerTexto(String clave, String defecto) {
        return configuracionDao.buscarPorId(clave)
                .map(ConfiguracionSistema::getValor)
                .filter(v -> v != null && !v.isBlank())
                .orElse(defecto);
    }

    private void guardarOActualizarClave(String clave, String valor, Superusuario admin) {
        var existente = configuracionDao.buscarPorId(clave);
        if (existente.isPresent()) {
            ConfiguracionSistema cfg = existente.get();
            cfg.actualizarValor(valor, admin);
            configuracionDao.guardar(cfg);
        } else {
            configuracionDao.guardar(new ConfiguracionSistema(clave, valor, admin.getId()));
        }
    }
}
