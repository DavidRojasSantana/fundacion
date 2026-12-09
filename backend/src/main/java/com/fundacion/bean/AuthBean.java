package com.fundacion.bean;

import com.fundacion.logica.AuthCtrl;
import com.fundacion.logica.UsuarioCtrl;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Endpoints REST de registro, OTP (verificacion + reenvio) y sesion (CU01..CU04).
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthBean {

    private final AuthCtrl authCtrl;
    private final UsuarioCtrl usuarioCtrl;

    public AuthBean(AuthCtrl authCtrl, UsuarioCtrl usuarioCtrl) {
        this.authCtrl = authCtrl;
        this.usuarioCtrl = usuarioCtrl;
    }

    public record RegistroFundacionReq(
            @NotBlank @Email String correo,
            @NotBlank String contrasena,
            @NotBlank String confirmarContrasena,
            @NotBlank String nombres,
            @NotBlank String apellidos,
            String telefono,
            boolean aceptaTerminos
    ) {}

    public record VerificarOtpReq(
            @NotBlank @Email String correo,
            @NotBlank String codigoOtp
    ) {}

    public record ReenviarOtpReq(
            @NotBlank @Email String correo
    ) {}

    public record IngresoReq(
            @NotBlank @Email String correo,
            @NotBlank String contrasena
    ) {}

    @PostMapping("/registro")
    public ResponseEntity<Map<String, Object>> registrar(@Valid @RequestBody RegistroFundacionReq req) {
        Estudiante creado = authCtrl.registrarEstudiante(
                req.correo(), req.contrasena(), req.confirmarContrasena(),
                req.nombres(), req.apellidos(), req.telefono(), req.aceptaTerminos()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "mensaje", "Cuenta creada. Ingrese el codigo de 6 digitos enviado a su correo.",
                "correo", creado.getCorreo(),
                "estado", creado.getEstado()
        ));
    }

    @PostMapping("/verificar-correo")
    public ResponseEntity<Map<String, String>> verificarCorreo(@Valid @RequestBody VerificarOtpReq req) {
        authCtrl.verificarOtp(req.correo(), req.codigoOtp());
        return ResponseEntity.ok(Map.of("mensaje", "Correo verificado correctamente"));
    }

    @PostMapping("/reenviar-codigo")
    public ResponseEntity<Map<String, String>> reenviarCodigo(@Valid @RequestBody ReenviarOtpReq req) {
        authCtrl.reenviarOtp(req.correo());
        return ResponseEntity.ok(Map.of("mensaje", "Se ha enviado un nuevo codigo de 6 digitos a su correo"));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> iniciarSesion(@Valid @RequestBody IngresoReq req) {
        AuthCtrl.ResultadoLogin res = authCtrl.iniciarSesion(req.correo(), req.contrasena());
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("token", res.token());
        cuerpo.put("tipoToken", "Bearer");
        cuerpo.put("usuario", UsuarioResumenDto.desdeEntidad(res.usuario()));
        cuerpo.put("membresiaExpiradaRecien", res.membresiaExpiradaRecien());
        return ResponseEntity.ok(cuerpo);
    }

    @GetMapping("/perfil-actual")
    public ResponseEntity<UsuarioResumenDto> obtenerPerfilActual(@AuthenticationPrincipal Usuario actual) {
        if (actual == null) {
            throw new ExcepcionDominio("CREDENCIALES_INVALIDAS", "Sesion no activa o expirada");
        }
        return ResponseEntity.ok(UsuarioResumenDto.desdeEntidad(actual));
    }

    public record SolicitarRecuperacionReq(@NotBlank @Email String correo) {}

    public record RestablecerClaveReq(
            @NotBlank @Email String correo,
            @NotBlank String codigoOtp,
            @NotBlank String nuevaContrasena,
            @NotBlank String confirmarContrasena
    ) {}

    public record ActualizarPerfilPropioReq(
            @NotBlank String nombres,
            @NotBlank String apellidos,
            String telefono,
            String contrasenaActual,
            String nuevaContrasena,
            String confirmarNuevaContrasena
    ) {}

    @PostMapping("/recuperar-clave/solicitar")
    public ResponseEntity<Map<String, String>> solicitarRecuperacion(
            @Valid @RequestBody SolicitarRecuperacionReq req) {
        authCtrl.solicitarRecuperacionContrasena(req.correo());
        return ResponseEntity.ok(Map.of(
                "mensaje", "Si el correo esta registrado, recibiras un codigo temporal de 6 digitos (vigente 15 minutos)."
        ));
    }

    @PostMapping("/recuperar-clave/restablecer")
    public ResponseEntity<Map<String, String>> restablecerContrasena(
            @Valid @RequestBody RestablecerClaveReq req) {
        authCtrl.restablecerContrasenaConOtp(
                req.correo(), req.codigoOtp(), req.nuevaContrasena(), req.confirmarContrasena()
        );
        return ResponseEntity.ok(Map.of("mensaje", "Contrasena restablecida correctamente. Ya puedes iniciar sesion."));
    }

    @PutMapping("/perfil")
    public ResponseEntity<UsuarioResumenDto> actualizarPerfilPropio(
            @AuthenticationPrincipal Usuario actual,
            @Valid @RequestBody ActualizarPerfilPropioReq req) {
        if (actual == null) {
            throw new ExcepcionDominio("CREDENCIALES_INVALIDAS", "Debe iniciar sesion para editar su perfil");
        }
        Usuario actualizado = usuarioCtrl.actualizarPerfilPropio(
                actual, req.nombres(), req.apellidos(), req.telefono(),
                req.contrasenaActual(), req.nuevaContrasena(), req.confirmarNuevaContrasena()
        );
        return ResponseEntity.ok(UsuarioResumenDto.desdeEntidad(actualizado));
    }

    @PostMapping("/salir")
    public ResponseEntity<Map<String, String>> salir() {
        return ResponseEntity.ok(Map.of("mensaje", "Sesion finalizada correctamente"));
    }
}
