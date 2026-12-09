package com.fundacion.bean;

import com.fundacion.logica.AlmacenamientoComprobanteServicio;
import com.fundacion.logica.ConfiguracionCtrl;
import com.fundacion.logica.CursoCtrl;
import com.fundacion.logica.DonacionCtrl;
import com.fundacion.logica.INotificable;
import com.fundacion.logica.UsuarioCtrl;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.LogAuditoria;
import com.fundacion.modelo.Superusuario;
import com.fundacion.modelo.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Bean exclusivo del Superusuario (RBAC: ROLE_SUPERADMIN) (CU05, CU06, CU10, CU15).
 */
@RestController
@RequestMapping("/api/v1/superadmin")
public class SuperusuarioBean {

    private final UsuarioCtrl usuarioCtrl;
    private final CursoCtrl cursoCtrl;
    private final DonacionCtrl donacionCtrl;
    private final AlmacenamientoComprobanteServicio comprobanteServicio;
    private final ConfiguracionCtrl configuracionCtrl;
    private final INotificable notificadorCorreo;

    public SuperusuarioBean(UsuarioCtrl usuarioCtrl,
                            CursoCtrl cursoCtrl,
                            DonacionCtrl donacionCtrl,
                            AlmacenamientoComprobanteServicio comprobanteServicio,
                            ConfiguracionCtrl configuracionCtrl,
                            INotificable notificadorCorreo) {
        this.usuarioCtrl = usuarioCtrl;
        this.cursoCtrl = cursoCtrl;
        this.donacionCtrl = donacionCtrl;
        this.comprobanteServicio = comprobanteServicio;
        this.configuracionCtrl = configuracionCtrl;
        this.notificadorCorreo = notificadorCorreo;
    }

    public record ClasificarCursoSolicitud(
            @NotBlank String tipoAcceso,
            @NotBlank String estadoPublicacion
    ) {}

    public record CrearUsuarioAdminReq(
            @NotBlank String rol,
            @NotBlank @Email String correo,
            @NotBlank String contrasenaTemporal,
            @NotBlank String nombres,
            @NotBlank String apellidos,
            String telefono,
            String estado,
            String especialidad,
            String biografia,
            String tipoMembresia,
            LocalDateTime fechaFinPremium
    ) {}

    public record EditarUsuarioAdminReq(
            @NotBlank @Email String correo,
            @NotBlank String nombres,
            @NotBlank String apellidos,
            String telefono,
            String estado,
            String nuevaContrasena,
            String especialidad,
            String biografia,
            String tipoMembresia,
            LocalDateTime fechaFinPremium
    ) {}

    @GetMapping("/usuarios")
    public ResponseEntity<Page<UsuarioResumenDto>> gestionarUsuarios(
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) String rol,
            @RequestParam(required = false) String estado,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "10") int tamano) {
        Page<UsuarioResumenDto> resultado = usuarioCtrl
                .buscarUsuarios(busqueda, rol, estado, pagina, tamano)
                .map(UsuarioResumenDto::desdeEntidad);
        return ResponseEntity.ok(resultado);
    }

    @PostMapping("/usuarios")
    public ResponseEntity<UsuarioResumenDto> crearUsuario(
            @AuthenticationPrincipal Superusuario admin,
            @Valid @RequestBody CrearUsuarioAdminReq req) {
        Usuario creado;
        if (Docente.ROL.equalsIgnoreCase(req.rol())) {
            creado = usuarioCtrl.crearDocentePorAdmin(
                    admin, req.correo(), req.contrasenaTemporal(),
                    req.nombres(), req.apellidos(), req.telefono(),
                    req.especialidad(), req.biografia(), req.estado()
            );
        } else if (Estudiante.ROL.equalsIgnoreCase(req.rol())) {
            creado = usuarioCtrl.crearEstudiantePorAdmin(
                    admin, req.correo(), req.contrasenaTemporal(),
                    req.nombres(), req.apellidos(), req.telefono(),
                    req.tipoMembresia(), req.fechaFinPremium(), req.estado()
            );
        } else {
            throw new ExcepcionDominio("ROL_INVALIDO", "El rol a crear debe ser DOCENTE o ESTUDIANTE");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(UsuarioResumenDto.desdeEntidad(creado));
    }

    @PutMapping("/usuarios/{id}")
    public ResponseEntity<UsuarioResumenDto> editarUsuario(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long id,
            @Valid @RequestBody EditarUsuarioAdminReq req) {
        Usuario editado = usuarioCtrl.editarUsuarioPorAdmin(
                admin, id, req.correo(), req.nombres(), req.apellidos(), req.telefono(),
                req.estado(), req.nuevaContrasena(), req.especialidad(), req.biografia(),
                req.tipoMembresia(), req.fechaFinPremium()
        );
        return ResponseEntity.ok(UsuarioResumenDto.desdeEntidad(editado));
    }

    @PatchMapping("/usuarios/{id}/estado")
    public ResponseEntity<UsuarioResumenDto> alternarActivacionUsuario(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long id) {
        Usuario actualizado = usuarioCtrl.alternarActivacion(admin, id);
        return ResponseEntity.ok(UsuarioResumenDto.desdeEntidad(actualizado));
    }

    @DeleteMapping("/usuarios/{id}")
    public ResponseEntity<Map<String, String>> eliminarUsuario(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long id) {
        usuarioCtrl.eliminarUsuario(admin, id);
        return ResponseEntity.ok(Map.of("mensaje", "Usuario eliminado correctamente"));
    }

    @GetMapping("/cursos")
    public ResponseEntity<java.util.List<CursoVistaDto.CursoDetalle>> listarTodosLosCursos(
            @AuthenticationPrincipal Superusuario admin) {
        var lista = cursoCtrl.listarTodosParaSuperadmin(admin).stream()
                .map(c -> CursoVistaDto.CursoDetalle.desdeEntidad(
                        c, cursoCtrl.obtenerNombreDocente(c.getDocenteId()), true))
                .toList();
        return ResponseEntity.ok(lista);
    }

    @PatchMapping("/cursos/{cursoId}/clasificacion")
    public ResponseEntity<CursoVistaDto.CursoDetalle> clasificarCurso(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long cursoId,
            @Valid @RequestBody ClasificarCursoSolicitud req) {
        Curso c = cursoCtrl.clasificarYPublicar(admin, cursoId, req.tipoAcceso(), req.estadoPublicacion());
        return ResponseEntity.ok(
                CursoVistaDto.CursoDetalle.desdeEntidad(c, cursoCtrl.obtenerNombreDocente(c.getDocenteId()), true)
        );
    }

    @GetMapping("/donaciones")
    public ResponseEntity<java.util.List<DonacionVistaDto>> listarDonaciones(
            @AuthenticationPrincipal Superusuario admin,
            @RequestParam(required = false) String estado) {
        var lista = donacionCtrl.listarDonacionesSuperadmin(admin, estado).stream()
                .map(d -> DonacionVistaDto.desdeEntidad(
                        d, donacionCtrl.obtenerCorreoEstudiante(d.getEstudianteId())))
                .toList();
        return ResponseEntity.ok(lista);
    }

    @PostMapping("/donaciones/{donacionId}/aprobar")
    public ResponseEntity<DonacionVistaDto> validarPagoManual(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long donacionId) {
        var d = donacionCtrl.aprobarPagoManual(admin, donacionId);
        return ResponseEntity.ok(
                DonacionVistaDto.desdeEntidad(d, donacionCtrl.obtenerCorreoEstudiante(d.getEstudianteId()))
        );
    }

    @PostMapping("/donaciones/{donacionId}/rechazar")
    public ResponseEntity<DonacionVistaDto> rechazarPagoManual(
            @AuthenticationPrincipal Superusuario admin,
            @PathVariable Long donacionId) {
        var d = donacionCtrl.rechazarPagoManual(admin, donacionId);
        return ResponseEntity.ok(
                DonacionVistaDto.desdeEntidad(d, donacionCtrl.obtenerCorreoEstudiante(d.getEstudianteId()))
        );
    }

    @GetMapping("/comprobantes/{nombreArchivo}")
    public ResponseEntity<byte[]> verComprobantePago(@PathVariable String nombreArchivo) {
        byte[] bytes = comprobanteServicio.leerComprobante(nombreArchivo);
        MediaType tipo = MediaType.APPLICATION_PDF;
        if (nombreArchivo.endsWith(".jpg")) {
            tipo = MediaType.IMAGE_JPEG;
        } else if (nombreArchivo.endsWith(".png")) {
            tipo = MediaType.IMAGE_PNG;
        }
        return ResponseEntity.ok().contentType(tipo).body(bytes);
    }

    public record GuardarConfigGlobalReq(
            double montoFijoBase,
            java.util.List<String> categorias
    ) {}

    @GetMapping("/configuracion")
    public ResponseEntity<Map<String, Object>> obtenerConfiguracionGlobal() {
        return ResponseEntity.ok(Map.of(
                "montoFijoBase", configuracionCtrl.obtenerMontoBaseDonacion(),
                "categorias", configuracionCtrl.obtenerCategoriasCursos()
        ));
    }

    @PutMapping("/configuracion")
    public ResponseEntity<Map<String, Object>> guardarConfiguracionGlobal(
            @AuthenticationPrincipal Superusuario admin,
            @RequestBody GuardarConfigGlobalReq req) {
        configuracionCtrl.actualizarConfiguracionGlobal(admin, req.montoFijoBase(), req.categorias());
        return ResponseEntity.ok(Map.of(
                "mensaje", "Configuracion global guardada correctamente",
                "montoFijoBase", configuracionCtrl.obtenerMontoBaseDonacion(),
                "categorias", configuracionCtrl.obtenerCategoriasCursos()
        ));
    }

    @PutMapping("/configuracion/seo")
    public ResponseEntity<ConfiguracionCtrl.ConfiguracionSeo> guardarConfiguracionSeo(
            @AuthenticationPrincipal Superusuario admin,
            @RequestBody ConfiguracionCtrl.ConfiguracionSeo req) {
        return ResponseEntity.ok(configuracionCtrl.actualizarConfiguracionSeo(admin, req));
    }

    @GetMapping("/integraciones")
    public ResponseEntity<ConfiguracionCtrl.ConfiguracionIntegracionesVista> obtenerIntegraciones(
            @AuthenticationPrincipal Superusuario admin) {
        return ResponseEntity.ok(configuracionCtrl.obtenerIntegracionesAdmin(admin));
    }

    @PutMapping("/integraciones")
    public ResponseEntity<ConfiguracionCtrl.ConfiguracionIntegracionesVista> guardarIntegraciones(
            @AuthenticationPrincipal Superusuario admin,
            @RequestBody ConfiguracionCtrl.GuardarIntegracionesReq req) {
        return ResponseEntity.ok(configuracionCtrl.guardarIntegracionesAdmin(admin, req));
    }

    @PostMapping("/integraciones/probar-smtp")
    public ResponseEntity<Map<String, String>> probarCorreoSmtp(
            @AuthenticationPrincipal Superusuario admin,
            @RequestBody Map<String, String> body) {
        String destino = body.getOrDefault("destino", admin.getCorreo());
        notificadorCorreo.enviarCorreoPruebaDirecto(destino);
        return ResponseEntity.ok(Map.of("mensaje", "Correo de prueba enviado correctamente a " + destino));
    }

    @GetMapping("/auditoria")
    public ResponseEntity<Page<LogAuditoria>> consultarLogsAuditoria(
            @AuthenticationPrincipal Superusuario admin,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "15") int tamano) {
        return ResponseEntity.ok(usuarioCtrl.listarLogsAuditoria(admin, pagina, tamano));
    }
}
