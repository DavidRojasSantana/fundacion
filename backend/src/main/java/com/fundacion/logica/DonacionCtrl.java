package com.fundacion.logica;

import com.fundacion.modelo.ConfiguracionSistema;
import com.fundacion.modelo.Donacion;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.LogAuditoria;
import com.fundacion.modelo.Superusuario;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.ConfiguracionSistemaDao;
import com.fundacion.persistencia.DonacionDao;
import com.fundacion.persistencia.LogAuditoriaDao;
import com.fundacion.persistencia.UsuarioDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Controlador de logica para donaciones mensuales (fijo + adicional), webhook HMAC,
 * aprobacion/rechazo administrativo y vencimiento automatico a 30 dias (CU14, CU15).
 */
@Service
public class DonacionCtrl {

    public static final String METODO_PASARELA = "PASARELA_ONLINE";
    public static final String METODO_TRANSFERENCIA = "TRANSFERENCIA_MANUAL";

    private static final Logger log = LoggerFactory.getLogger(DonacionCtrl.class);

    private final DonacionDao donacionDao;
    private final UsuarioDao usuarioDao;
    private final ConfiguracionSistemaDao configuracionDao;
    private final LogAuditoriaDao auditoriaDao;
    private final IPasarelaPago pasarela;
    private final INotificable notificador;
    private final GeneradorPdf generadorPdf;
    private final double montoBaseDefecto;

    public record ResultadoInicioDonacion(
            Donacion donacion,
            String urlCheckout
    ) {}

    public DonacionCtrl(DonacionDao donacionDao,
                        UsuarioDao usuarioDao,
                        ConfiguracionSistemaDao configuracionDao,
                        LogAuditoriaDao auditoriaDao,
                        IPasarelaPago pasarela,
                        INotificable notificador,
                        GeneradorPdf generadorPdf,
                        @Value("${app.donation.base-amount:25.00}") double montoBaseDefecto) {
        this.donacionDao = donacionDao;
        this.usuarioDao = usuarioDao;
        this.configuracionDao = configuracionDao;
        this.auditoriaDao = auditoriaDao;
        this.pasarela = pasarela;
        this.notificador = notificador;
        this.generadorPdf = generadorPdf;
        this.montoBaseDefecto = montoBaseDefecto;
    }

    @Transactional(readOnly = true)
    public double obtenerMontoFijoBaseActual() {
        return configuracionDao.buscarPorId(ConfiguracionSistema.CLAVE_MONTO_DONACION_BASE)
                .map(ConfiguracionSistema::obtenerDouble)
                .orElse(montoBaseDefecto);
    }

    @Transactional
    public ResultadoInicioDonacion iniciarDonacionOnline(
            Estudiante estudiante, double montoAdicional,
            String nombreDonante, String tipoDocumento, String numeroDocumento, String correoRecibo) {
        double montoBase = obtenerMontoFijoBaseActual();
        Donacion donacion = new Donacion(
                estudiante.getId(), montoBase, montoAdicional, METODO_PASARELA,
                nombreDonante, tipoDocumento, numeroDocumento, correoRecibo
        );
        Donacion guardada = donacionDao.guardar(donacion);
        String urlCheckout = pasarela.procesarPago(guardada);
        return new ResultadoInicioDonacion(guardada, urlCheckout);
    }

    @Transactional
    public Donacion registrarDonacionTransferenciaManual(
            Estudiante estudiante, double montoAdicional,
            String nombreDonante, String tipoDocumento, String numeroDocumento, String correoRecibo,
            String referenciaBanco, LocalDate fechaPago, String comprobanteUrl) {
        double montoBase = obtenerMontoFijoBaseActual();
        Donacion donacion = new Donacion(
                estudiante.getId(), montoBase, montoAdicional, METODO_TRANSFERENCIA,
                nombreDonante, tipoDocumento, numeroDocumento, correoRecibo
        );
        donacion.registrarDatosTransferenciaManual(referenciaBanco, fechaPago, comprobanteUrl);
        return donacionDao.guardar(donacion);
    }

    @Transactional(readOnly = true)
    public Donacion obtenerDonacionEstudiantePorReferencia(Estudiante estudiante, String referencia) {
        Donacion donacion = donacionDao.buscarPorReferencia(referencia)
                .orElseThrow(() -> new ExcepcionDominio("DONACION_NO_ENCONTRADA", "Transaccion no encontrada"));
        if (!donacion.getEstudianteId().equals(estudiante.getId())) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Esta transaccion no pertenece a su cuenta");
        }
        return donacion;
    }

    @Transactional
    public Donacion simularResultadoCheckoutEstudiante(Estudiante estudiante, String referencia, boolean aprobar) {
        Donacion donacion = obtenerDonacionEstudiantePorReferencia(estudiante, referencia);
        if (!Donacion.ESTADO_PENDIENTE.equals(donacion.getEstado())) {
            throw new ExcepcionDominio("TRANSACCION_YA_PROCESADA", "Esta donacion ya fue procesada anteriormente");
        }
        String estadoPasarela = aprobar ? Donacion.ESTADO_APROBADO : Donacion.ESTADO_RECHAZADO;
        String payload = referencia + "|" + estadoPasarela;
        String firma = (pasarela instanceof PasarelaSimuladaImpl sim)
                ? sim.calcularFirmaHmac(payload)
                : "FIRMA_EXTERNA";
        confirmarPagoWebhook(referencia, estadoPasarela, payload, firma);
        return donacionDao.buscarPorReferencia(referencia).orElse(donacion);
    }

    @Transactional
    public void confirmarPagoWebhook(String referencia, String estadoPasarela, String payload, String firma) {
        if (!pasarela.verificarWebhook(payload, firma)) {
            log.warn("Alerta de seguridad: intento de webhook con firma invalida para referencia {}", referencia);
            throw new ExcepcionDominio("WEBHOOK_INVALIDO", "Firma de webhook no valida");
        }
        Donacion donacion = donacionDao.buscarPorReferencia(referencia)
                .orElseThrow(() -> new ExcepcionDominio("DONACION_NO_ENCONTRADA", "Referencia no encontrada"));

        if (Donacion.ESTADO_APROBADO.equals(donacion.getEstado())) {
            return; // Idempotente
        }

        if (Donacion.ESTADO_APROBADO.equalsIgnoreCase(estadoPasarela)) {
            activarDonacionYUsuario(donacion);
        } else {
            rechazarDonacionYNotificar(donacion);
        }
    }

    @Transactional
    public Donacion aprobarPagoManual(Superusuario admin, Long donacionId) {
        validarSuperadmin(admin);
        Donacion donacion = donacionDao.buscarPorId(donacionId)
                .orElseThrow(() -> new ExcepcionDominio("DONACION_NO_ENCONTRADA", "La donacion no existe"));
        if (!Donacion.ESTADO_PENDIENTE.equals(donacion.getEstado())) {
            throw new ExcepcionDominio("TRANSACCION_YA_PROCESADA", "Solo pueden aprobarse donaciones pendientes");
        }
        activarDonacionYUsuario(donacion);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "APROBAR_DONACION", "Donacion:" + donacionId, donacion.getReferenciaTransaccion()));
        return donacion;
    }

    @Transactional
    public Donacion rechazarPagoManual(Superusuario admin, Long donacionId) {
        validarSuperadmin(admin);
        Donacion donacion = donacionDao.buscarPorId(donacionId)
                .orElseThrow(() -> new ExcepcionDominio("DONACION_NO_ENCONTRADA", "La donacion no existe"));
        if (!Donacion.ESTADO_PENDIENTE.equals(donacion.getEstado())) {
            throw new ExcepcionDominio("TRANSACCION_YA_PROCESADA", "Solo pueden rechazarse donaciones pendientes");
        }
        rechazarDonacionYNotificar(donacion);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "RECHAZAR_DONACION", "Donacion:" + donacionId, donacion.getReferenciaTransaccion()));
        return donacion;
    }

    @Transactional(readOnly = true)
    public List<Donacion> listarDonacionesSuperadmin(Superusuario admin, String estadoFiltro) {
        validarSuperadmin(admin);
        if (estadoFiltro == null || estadoFiltro.isBlank() || "TODOS".equalsIgnoreCase(estadoFiltro)) {
            return donacionDao.findAllByOrderByIdDesc();
        }
        return donacionDao.findByEstadoOrderByIdDesc(estadoFiltro.trim().toUpperCase(Locale.ROOT));
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<Donacion> listarMisDonacionesPaginadas(
            Estudiante estudiante, int pagina, int tamano) {
        var pageable = org.springframework.data.domain.PageRequest.of(
                Math.max(0, pagina), Math.max(1, Math.min(tamano, 50)));
        return donacionDao.findByEstudianteIdOrderByIdDesc(estudiante.getId(), pageable);
    }

    @Transactional(readOnly = true)
    public byte[] generarReciboPdfEstudiante(Estudiante estudiante, Long donacionId) {
        Donacion donacion = donacionDao.buscarPorId(donacionId)
                .orElseThrow(() -> new ExcepcionDominio("DONACION_NO_ENCONTRADA", "La donacion no existe"));
        if (!donacion.getEstudianteId().equals(estudiante.getId())) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Este comprobante no pertenece a su cuenta");
        }
        if (!Donacion.ESTADO_APROBADO.equals(donacion.getEstado())) {
            throw new ExcepcionDominio("RECIBO_NO_DISPONIBLE",
                    "Solo las donaciones aprobadas cuentan con recibo oficial en PDF");
        }
        return generadorPdf.generarReciboDonacion(donacion);
    }

    @Transactional(readOnly = true)
    public String obtenerCorreoEstudiante(Long estudianteId) {
        return usuarioDao.buscarPorId(estudianteId)
                .map(Usuario::getCorreo)
                .orElse("Desconocido");
    }

    /**
     * Tarea diaria automatica (01:00 AM): revierte a GENERAL a usuarios cuyo periodo de 30 dias vencio (RQ15).
     */
    @Scheduled(cron = "0 0 1 * * *")
    @Transactional
    public void procesarVencimientosDiarios() {
        List<Estudiante> vencidos = usuarioDao.listarPremiumVencidos(LocalDateTime.now());
        for (Estudiante est : vencidos) {
            est.revertirAGeneral();
            usuarioDao.guardar(est);
        }
        if (!vencidos.isEmpty()) {
            log.info("Membresias Premium revertidas automaticamente a General: {}", vencidos.size());
        }
    }

    private void activarDonacionYUsuario(Donacion donacion) {
        donacion.aprobar(Estudiante.DURACION_PREMIUM_DIAS);
        donacionDao.guardar(donacion);

        Usuario usuario = usuarioDao.buscarPorId(donacion.getEstudianteId())
                .orElseThrow(() -> new ExcepcionDominio("USUARIO_NO_ENCONTRADO", "El estudiante donante no existe"));
        if (usuario instanceof Estudiante est) {
            est.activarPremium(Estudiante.DURACION_PREMIUM_DIAS);
            usuarioDao.guardar(est);
            notificador.enviarCorreo(
                    donacion.getCorreoRecibo(),
                    "Donacion aprobada - Membresia Premium activa por 30 dias",
                    "Gracias por tu aporte de $" + donacion.getMontoTotal() + " " + donacion.getMoneda()
                            + ". Tu cuenta Premium esta activa hasta " + donacion.getPeriodoFin() + "."
            );
        }
    }

    private void rechazarDonacionYNotificar(Donacion donacion) {
        donacion.rechazar();
        donacionDao.guardar(donacion);
        notificador.enviarCorreo(
                donacion.getCorreoRecibo(),
                "Estado de tu transaccion - Fundacion",
                "La transaccion " + donacion.getReferenciaTransaccion()
                        + " fue marcada como rechazada. Tu cuenta permanece en estado General."
        );
    }

    private void validarSuperadmin(Superusuario admin) {
        if (admin == null || !admin.estaActivo()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Operacion exclusiva del Superusuario activo");
        }
    }
}
