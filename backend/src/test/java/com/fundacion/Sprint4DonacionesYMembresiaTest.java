package com.fundacion;

import com.fundacion.logica.DonacionCtrl;
import com.fundacion.logica.GeneradorPdf;
import com.fundacion.logica.INotificable;
import com.fundacion.logica.PasarelaSimuladaImpl;
import com.fundacion.modelo.ConfiguracionSistema;
import com.fundacion.modelo.Donacion;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.ConfiguracionSistemaDao;
import com.fundacion.persistencia.DonacionDao;
import com.fundacion.persistencia.LogAuditoriaDao;
import com.fundacion.persistencia.UsuarioDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de HU14 y HU15 (Sprint 4 - Cierre del MVP):
 * firma HMAC en webhook, aprobacion manual, rechazo y expiracion automatica a 30 dias.
 */
class Sprint4DonacionesYMembresiaTest {

    private DonacionDao donacionDao;
    private UsuarioDao usuarioDao;
    private ConfiguracionSistemaDao configuracionDao;
    private PasarelaSimuladaImpl pasarela;
    private DonacionCtrl donacionCtrl;

    @BeforeEach
    void preparar() {
        donacionDao = Mockito.mock(DonacionDao.class);
        usuarioDao = Mockito.mock(UsuarioDao.class);
        configuracionDao = Mockito.mock(ConfiguracionSistemaDao.class);
        LogAuditoriaDao auditoriaDao = Mockito.mock(LogAuditoriaDao.class);
        INotificable notificador = Mockito.mock(INotificable.class);
        pasarela = new PasarelaSimuladaImpl("SecretoPruebasUnitariasWebhookHmac2026!");
        donacionCtrl = new DonacionCtrl(
                donacionDao, usuarioDao, configuracionDao, auditoriaDao,
                pasarela, notificador, new GeneradorPdf(), 25.00
        );
    }

    @Test
    void webhookConFirmaHmacValidaActivaPremiumPor30DiasYFirmaInvalidaFalla() throws Exception {
        Estudiante est = new Estudiante("donante@correo.com", "hash", "Camila", "Ruiz");
        asignarCampo(est, "id", 44L);
        est.marcarCorreoVerificado();

        when(configuracionDao.buscarPorId(ConfiguracionSistema.CLAVE_MONTO_DONACION_BASE))
                .thenReturn(Optional.of(new ConfiguracionSistema(
                        ConfiguracionSistema.CLAVE_MONTO_DONACION_BASE, "30.00", 1L)));
        when(donacionDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioDao.buscarPorId(44L)).thenReturn(Optional.of(est));
        when(usuarioDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));

        var inicio = donacionCtrl.iniciarDonacionOnline(
                est, 15.00, "Camila Ruiz", "CC", "109876543", "donante@correo.com"
        );
        Donacion don = inicio.donacion();
        assertEquals(45.00, don.getMontoTotal());

        when(donacionDao.buscarPorReferencia(don.getReferenciaTransaccion())).thenReturn(Optional.of(don));

        // 1. Firma adulterada -> WEBHOOK_INVALIDO
        String payload = don.getReferenciaTransaccion() + "|APPROVED";
        ExcepcionDominio ex = assertThrows(ExcepcionDominio.class,
                () -> donacionCtrl.confirmarPagoWebhook(
                        don.getReferenciaTransaccion(), "APPROVED", payload, "firma_falsa"));
        assertEquals("WEBHOOK_INVALIDO", ex.getCodigoError());
        assertFalse(est.esPremiumVigente());

        // 2. Firma HMAC autentica -> Activa Premium 30 dias
        String firmaReal = pasarela.calcularFirmaHmac(payload);
        donacionCtrl.confirmarPagoWebhook(don.getReferenciaTransaccion(), "APPROVED", payload, firmaReal);
        assertEquals(Donacion.ESTADO_APROBADO, don.getEstado());
        assertTrue(est.esPremiumVigente());
    }

    @Test
    void transferenciaManualAprobadaPorSuperadminYVencimientoDiarioAutomatico() throws Exception {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Uno");
        asignarCampo(admin, "id", 1L);
        Estudiante est = new Estudiante("manual@correo.com", "hash", "Jorge", "Paz");
        asignarCampo(est, "id", 55L);
        est.marcarCorreoVerificado();

        when(configuracionDao.buscarPorId(any())).thenReturn(Optional.empty());
        when(donacionDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));
        when(usuarioDao.buscarPorId(55L)).thenReturn(Optional.of(est));
        when(usuarioDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));

        Donacion manual = donacionCtrl.registrarDonacionTransferenciaManual(
                est, 0.0, "Jorge Paz", "CC", "80123456", "manual@correo.com",
                "REF-BANCO-999", LocalDate.now(), "/api/v1/superadmin/comprobantes/comp-123.pdf"
        );
        asignarCampo(manual, "id", 900L);
        when(donacionDao.buscarPorId(900L)).thenReturn(Optional.of(manual));

        donacionCtrl.aprobarPagoManual(admin, 900L);
        assertTrue(est.esPremiumVigente());

        // Simular que pasaron mas de 30 dias y corre el @Scheduled diario
        asignarCampo(est, "fechaFinPremium", LocalDateTime.now().minusHours(2));
        when(usuarioDao.listarPremiumVencidos(any())).thenReturn(List.of(est));

        donacionCtrl.procesarVencimientosDiarios();
        assertFalse(est.esPremiumVigente());
        assertEquals(Estudiante.MEMBRESIA_GENERAL, est.getTipoMembresia());
    }

    private static void asignarCampo(Object obj, String nombre, Object valor) throws Exception {
        Class<?> cls = obj.getClass();
        while (cls != null) {
            try {
                Field f = cls.getDeclaredField(nombre);
                f.setAccessible(true);
                f.set(obj, valor);
                return;
            } catch (NoSuchFieldException ignored) {
                cls = cls.getSuperclass();
            }
        }
    }
}
