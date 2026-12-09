package com.fundacion;

import com.fundacion.logica.AuthCtrl;
import com.fundacion.logica.INotificable;
import com.fundacion.logica.JwtServicio;
import com.fundacion.logica.UsuarioCtrl;
import com.fundacion.modelo.CodigoVerificacion;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.CodigoVerificacionDao;
import com.fundacion.persistencia.LogAuditoriaDao;
import com.fundacion.persistencia.UsuarioDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de las historias HU01..HU06 del Sprint 1.
 */
class Sprint1AuthYUsuariosTest {

    private UsuarioDao usuarioDao;
    private CodigoVerificacionDao codigoDao;
    private LogAuditoriaDao auditoriaDao;
    private PasswordEncoder encoder;
    private AuthCtrl authCtrl;
    private UsuarioCtrl usuarioCtrl;

    @BeforeEach
    void configurar() {
        usuarioDao = Mockito.mock(UsuarioDao.class);
        codigoDao = Mockito.mock(CodigoVerificacionDao.class);
        auditoriaDao = Mockito.mock(LogAuditoriaDao.class);
        INotificable notificador = Mockito.mock(INotificable.class);
        encoder = new BCryptPasswordEncoder(4);
        JwtServicio jwtServicio = new JwtServicio(
                "ClaveSecretaPruebasUnitariasSprintUnoLongitudSeguraMinimo32Bytes2026!", 3600000L
        );
        authCtrl = new AuthCtrl(usuarioDao, codigoDao, notificador, encoder, jwtServicio);
        usuarioCtrl = new UsuarioCtrl(usuarioDao, auditoriaDao, encoder);
    }

    @Test
    void reenvioOtpRespetaEnfriamientoDe60Segundos() throws Exception {
        Estudiante est = new Estudiante("nuevo@correo.com", "hash", "Carlos", "Diaz");
        asignarCampo(est, "id", 15L);
        CodigoVerificacion otpReciente = new CodigoVerificacion(15L, "123456", CodigoVerificacion.PROPOSITO_REGISTRO);

        when(usuarioDao.buscarPorCorreo("nuevo@correo.com")).thenReturn(Optional.of(est));
        when(codigoDao.buscarUltimoVigente(15L, CodigoVerificacion.PROPOSITO_REGISTRO))
                .thenReturn(Optional.of(otpReciente));

        ExcepcionDominio ex = assertThrows(ExcepcionDominio.class,
                () -> authCtrl.reenviarOtp("nuevo@correo.com"));
        assertEquals("ENFRIAMIENTO_OTP", ex.getCodigoError());
    }

    @Test
    void loginRevierteMembresiaVencidaYActivaBanderaDeAviso() throws Exception {
        Estudiante est = new Estudiante("ana@correo.com", encoder.encode("ClaveSegura1"), "Ana", "Rojas");
        asignarCampo(est, "id", 22L);
        est.marcarCorreoVerificado();
        asignarCampo(est, "tipoMembresia", Estudiante.MEMBRESIA_PREMIUM);
        asignarCampo(est, "fechaFinPremium", LocalDateTime.now().minusDays(1));

        when(usuarioDao.buscarPorCorreo("ana@correo.com")).thenReturn(Optional.of(est));
        when(usuarioDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthCtrl.ResultadoLogin res = authCtrl.iniciarSesion("ana@correo.com", "ClaveSegura1");
        assertTrue(res.membresiaExpiradaRecien());
        assertEquals(Estudiante.MEMBRESIA_GENERAL, est.getTipoMembresia());
    }

    @Test
    void superusuarioNoPuedeEliminarNiDesactivarSuPropiaCuenta() throws Exception {
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Principal");
        asignarCampo(admin, "id", 1L);

        assertThrows(ExcepcionDominio.class, () -> usuarioCtrl.eliminarUsuario(admin, 1L));
        assertThrows(ExcepcionDominio.class, () -> usuarioCtrl.alternarActivacion(admin, 1L));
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
