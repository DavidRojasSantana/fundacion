package com.fundacion.logica;

import com.fundacion.modelo.CodigoVerificacion;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.CodigoVerificacionDao;
import com.fundacion.persistencia.UsuarioDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

/**
 * Controlador de logica de negocio para Registro, OTP (con reenvio 60s) y Login (CU01, CU02, CU03, CU04).
 */
@Service
public class AuthCtrl {

    private static final Logger log = LoggerFactory.getLogger(AuthCtrl.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioDao usuarioDao;
    private final CodigoVerificacionDao codigoDao;
    private final INotificable notificador;
    private final PasswordEncoder passwordEncoder;
    private final JwtServicio jwtServicio;

    public record ResultadoLogin(
            String token,
            Usuario usuario,
            boolean membresiaExpiradaRecien
    ) {}

    public AuthCtrl(UsuarioDao usuarioDao,
                    CodigoVerificacionDao codigoDao,
                    INotificable notificador,
                    PasswordEncoder passwordEncoder,
                    JwtServicio jwtServicio) {
        this.usuarioDao = usuarioDao;
        this.codigoDao = codigoDao;
        this.notificador = notificador;
        this.passwordEncoder = passwordEncoder;
        this.jwtServicio = jwtServicio;
    }

    @Transactional
    public Estudiante registrarEstudiante(String correo, String clavePlana, String confirmarClave,
                                          String nombres, String apellidos, String telefono, boolean aceptaTerminos) {
        if (!aceptaTerminos) {
            throw new ExcepcionDominio("TERMINOS_NO_ACEPTADOS",
                    "Por favor complete todos los campos obligatorios y acepte los terminos y condiciones");
        }
        if (clavePlana == null || !clavePlana.equals(confirmarClave)) {
            throw new ExcepcionDominio("CLAVES_NO_COINCIDEN",
                    "Correo invalido o contrasena debil/no coincidente (minimo 8 caracteres, mayuscula, minuscula y numero)");
        }
        if (!Usuario.cumplePoliticaClavePlana(clavePlana)) {
            throw new ExcepcionDominio("CLAVE_DEBIL",
                    "Correo invalido o contrasena debil/no coincidente (minimo 8 caracteres, mayuscula, minuscula y numero)");
        }
        if (usuarioDao.existePorCorreo(correo)) {
            throw new ExcepcionDominio("CORREO_DUPLICADO",
                    "El correo electronico ya se encuentra registrado en la plataforma");
        }

        Estudiante estudiante = new Estudiante(correo, passwordEncoder.encode(clavePlana), nombres, apellidos);
        estudiante.setTelefono(telefono);
        Estudiante guardado = (Estudiante) usuarioDao.guardar(estudiante);

        emitirYEnviarOtpRegistro(guardado);
        return guardado;
    }

    @Transactional
    public boolean verificarOtp(String correo, String codigoIngresado) {
        if (codigoIngresado == null || !codigoIngresado.trim().matches("^\\d{6}$")) {
            throw new ExcepcionDominio("OTP_FORMATO", "Debe ingresar el codigo de 6 digitos");
        }
        Usuario usuario = usuarioDao.buscarPorCorreo(correo)
                .orElseThrow(() -> new ExcepcionDominio("USUARIO_NO_ENCONTRADO", "Usuario no encontrado"));

        if (usuario.isCorreoVerificado()) {
            return true;
        }

        CodigoVerificacion otp = codigoDao.buscarUltimoVigente(usuario.getId(), CodigoVerificacion.PROPOSITO_REGISTRO)
                .orElseThrow(() -> new ExcepcionDominio("OTP_EXPIRADO", "El codigo ha vencido, solicite uno nuevo"));

        if (!otp.esValido(codigoIngresado.trim())) {
            otp.registrarIntentoFallido();
            codigoDao.guardar(otp);
            if (otp.getFechaExpiracion().isBefore(java.time.LocalDateTime.now())) {
                throw new ExcepcionDominio("OTP_EXPIRADO", "El codigo ha vencido, solicite uno nuevo");
            }
            throw new ExcepcionDominio("OTP_INCORRECTO", "Codigo de verificacion incorrecto, valide nuevamente");
        }

        otp.marcarUsado();
        usuario.marcarCorreoVerificado();
        codigoDao.guardar(otp);
        usuarioDao.guardar(usuario);
        return true;
    }

    @Transactional
    public void reenviarOtp(String correo) {
        Usuario usuario = usuarioDao.buscarPorCorreo(correo)
                .orElseThrow(() -> new ExcepcionDominio("USUARIO_NO_ENCONTRADO", "El correo ingresado no esta registrado"));

        if (usuario.isCorreoVerificado()) {
            throw new ExcepcionDominio("YA_VERIFICADO", "Su correo ya fue verificado. Puede iniciar sesion.");
        }

        var ultimoOpt = codigoDao.buscarUltimoVigente(usuario.getId(), CodigoVerificacion.PROPOSITO_REGISTRO);
        if (ultimoOpt.isPresent()) {
            CodigoVerificacion ultimo = ultimoOpt.get();
            if (ultimo.enPeriodoEnfriamiento()) {
                throw new ExcepcionDominio("ENFRIAMIENTO_OTP",
                        "Por favor espere 60 segundos antes de solicitar un nuevo codigo");
            }
            ultimo.marcarUsado();
            codigoDao.guardar(ultimo);
        }

        emitirYEnviarOtpRegistro(usuario);
    }

    @Transactional
    public ResultadoLogin iniciarSesion(String correo, String clavePlana) {
        if (correo == null || correo.isBlank() || clavePlana == null || clavePlana.isBlank()) {
            throw new ExcepcionDominio("DATOS_VACIOS", "Debe ingresar correo electronico y contrasena");
        }
        Usuario usuario = usuarioDao.buscarPorCorreo(correo)
                .orElseThrow(() -> new ExcepcionDominio("CREDENCIALES_INVALIDAS",
                        "Correo electronico y/o contrasena incorrectos, favor validar nuevamente"));

        if (!passwordEncoder.matches(clavePlana, usuario.getContrasenaHash())) {
            throw new ExcepcionDominio("CREDENCIALES_INVALIDAS",
                    "Correo electronico y/o contrasena incorrectos, favor validar nuevamente");
        }
        if (!usuario.isCorreoVerificado()) {
            throw new ExcepcionDominio("CORREO_NO_VERIFICADO", "Su correo aun no ha sido verificado");
        }
        if (!usuario.estaActivo()) {
            throw new ExcepcionDominio("CUENTA_INACTIVA",
                    "Su cuenta se encuentra inactiva o suspendida, contacte al administrador");
        }

        boolean expiroRecien = false;
        if (usuario instanceof Estudiante est) {
            expiroRecien = est.verificarYRevertirSiVencio();
            if (expiroRecien) {
                usuarioDao.guardar(est);
            }
        }
        String token = jwtServicio.generarToken(usuario);
        return new ResultadoLogin(token, usuario, expiroRecien);
    }

    @Transactional
    public void solicitarRecuperacionContrasena(String correo) {
        if (correo == null || correo.isBlank()) {
            throw new ExcepcionDominio("DATOS_VACIOS", "Debe ingresar su correo electronico registrado");
        }
        var usuarioOpt = usuarioDao.buscarPorCorreo(correo);
        if (usuarioOpt.isEmpty()) {
            // Respuesta silenciosa para no revelar si un correo existe o no (CU18 Paso 2.2)
            return;
        }
        Usuario usuario = usuarioOpt.get();
        var previoOpt = codigoDao.buscarUltimoVigente(usuario.getId(), CodigoVerificacion.PROPOSITO_RECUPERACION);
        if (previoOpt.isPresent()) {
            CodigoVerificacion previo = previoOpt.get();
            if (previo.enPeriodoEnfriamiento()) {
                throw new ExcepcionDominio("ENFRIAMIENTO_OTP",
                        "Por favor espere 60 segundos antes de solicitar un nuevo codigo");
            }
            previo.marcarUsado();
            codigoDao.guardar(previo);
        }

        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        codigoDao.guardar(new CodigoVerificacion(usuario.getId(), otp, CodigoVerificacion.PROPOSITO_RECUPERACION));
        log.info("Codigo OTP de recuperacion generado para {} (vigencia 15 min): {}", usuario.getCorreo(), otp);
        notificador.enviarCorreo(
                usuario.getCorreo(),
                "Recuperacion de contrasena - Plataforma Fundacion",
                "Hola " + usuario.getNombres() + ",\n\nTu codigo temporal para restablecer tu contrasena es: "
                        + otp + "\nTiene una vigencia de 15 minutos.\n"
        );
    }

    @Transactional
    public void restablecerContrasenaConOtp(String correo, String codigoIngresado,
                                            String nuevaClave, String confirmarClave) {
        if (codigoIngresado == null || !codigoIngresado.trim().matches("^\\d{6}$")) {
            throw new ExcepcionDominio("OTP_INVALIDO", "El codigo es invalido o ha expirado, solicite uno nuevo");
        }
        if (nuevaClave == null || !nuevaClave.equals(confirmarClave) || !Usuario.cumplePoliticaClavePlana(nuevaClave)) {
            throw new ExcepcionDominio("CLAVE_DEBIL",
                    "La contrasena debe tener minimo 8 caracteres, mayuscula, minuscula y numero, y coincidir en ambos campos");
        }
        Usuario usuario = usuarioDao.buscarPorCorreo(correo)
                .orElseThrow(() -> new ExcepcionDominio("OTP_INVALIDO",
                        "El codigo es invalido o ha expirado, solicite uno nuevo"));

        CodigoVerificacion otp = codigoDao.buscarUltimoVigente(
                        usuario.getId(), CodigoVerificacion.PROPOSITO_RECUPERACION)
                .orElseThrow(() -> new ExcepcionDominio("OTP_INVALIDO",
                        "El codigo es invalido o ha expirado, solicite uno nuevo"));

        if (!otp.esValido(codigoIngresado.trim())) {
            otp.registrarIntentoFallido();
            codigoDao.guardar(otp);
            throw new ExcepcionDominio("OTP_INVALIDO", "El codigo es invalido o ha expirado, solicite uno nuevo");
        }

        otp.marcarUsado();
        usuario.actualizarContrasenaHash(passwordEncoder.encode(nuevaClave));
        if (!usuario.isCorreoVerificado()) {
            usuario.marcarCorreoVerificado();
        }
        codigoDao.guardar(otp);
        usuarioDao.guardar(usuario);
    }

    private void emitirYEnviarOtpRegistro(Usuario usuario) {
        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        codigoDao.guardar(new CodigoVerificacion(usuario.getId(), otp, CodigoVerificacion.PROPOSITO_REGISTRO));
        log.info("Codigo OTP de verificacion generado para {} (vigencia 15 min): {}", usuario.getCorreo(), otp);
        notificador.enviarCorreo(
                usuario.getCorreo(),
                "Codigo de verificacion - Plataforma Fundacion",
                "Hola " + usuario.getNombres() + ",\n\nTu codigo de verificacion es: "
                        + otp + "\nTiene una vigencia de 15 minutos.\n"
        );
    }
}
