package com.fundacion.logica;

import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.LogAuditoria;
import com.fundacion.modelo.Superusuario;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.LogAuditoriaDao;
import com.fundacion.persistencia.UsuarioDao;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/**
 * Controlador de logica para administracion integral CRUD de Estudiantes y Docentes (CU05, CU06).
 */
@Service
public class UsuarioCtrl {

    private final UsuarioDao usuarioDao;
    private final LogAuditoriaDao auditoriaDao;
    private final PasswordEncoder passwordEncoder;

    public UsuarioCtrl(UsuarioDao usuarioDao,
                       LogAuditoriaDao auditoriaDao,
                       PasswordEncoder passwordEncoder) {
        this.usuarioDao = usuarioDao;
        this.auditoriaDao = auditoriaDao;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Docente crearDocentePorAdmin(Superusuario admin, String correo, String claveTemporal,
                                        String nombres, String apellidos, String telefono,
                                        String especialidad, String biografia, String estado) {
        validarSuperusuario(admin);
        validarClaveYCorreoUnico(correo, claveTemporal);

        Docente docente = new Docente(correo, passwordEncoder.encode(claveTemporal), nombres, apellidos, especialidad);
        docente.setTelefono(telefono);
        docente.setBiografia(biografia);
        if (estado != null && !estado.isBlank()) {
            docente.cambiarEstado(estado.trim().toUpperCase(Locale.ROOT));
        }
        Docente guardado = (Docente) usuarioDao.guardar(docente);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "CREAR_DOCENTE", "Usuario:" + guardado.getId(), guardado.getCorreo()));
        return guardado;
    }

    @Transactional
    public Estudiante crearEstudiantePorAdmin(Superusuario admin, String correo, String claveTemporal,
                                              String nombres, String apellidos, String telefono,
                                              String tipoMembresia, LocalDateTime fechaFinPremium, String estado) {
        validarSuperusuario(admin);
        validarClaveYCorreoUnico(correo, claveTemporal);

        Estudiante estudiante = new Estudiante(correo, passwordEncoder.encode(claveTemporal), nombres, apellidos);
        estudiante.marcarCorreoVerificado();
        estudiante.setTelefono(telefono);
        if (tipoMembresia != null && !tipoMembresia.isBlank()) {
            estudiante.configurarMembresiaPorAdmin(
                    tipoMembresia.trim().toUpperCase(Locale.ROOT), fechaFinPremium, admin);
        }
        if (estado != null && !estado.isBlank()) {
            estudiante.cambiarEstado(estado.trim().toUpperCase(Locale.ROOT));
        }
        Estudiante guardado = (Estudiante) usuarioDao.guardar(estudiante);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "CREAR_ESTUDIANTE", "Usuario:" + guardado.getId(), guardado.getCorreo()));
        return guardado;
    }

    @Transactional
    public Usuario editarUsuarioPorAdmin(Superusuario admin, Long idObjetivo,
                                         String correo, String nombres, String apellidos, String telefono,
                                         String estado, String nuevaClaveOpcional,
                                         String especialidad, String biografia,
                                         String tipoMembresia, LocalDateTime fechaFinPremium) {
        validarSuperusuario(admin);
        Usuario objetivo = usuarioDao.buscarPorId(idObjetivo)
                .orElseThrow(() -> new ExcepcionDominio("USUARIO_NO_ENCONTRADO", "El usuario a editar no existe"));

        if (correo != null && !correo.trim().equalsIgnoreCase(objetivo.getCorreo())) {
            if (usuarioDao.existePorCorreo(correo)) {
                throw new ExcepcionDominio("CORREO_DUPLICADO",
                        "Ya existe otro usuario registrado con ese correo electronico");
            }
            objetivo.actualizarCorreoPorAdmin(correo, admin);
        }

        objetivo.actualizarDatosPerfil(nombres, apellidos, telefono);

        if (estado != null && !estado.isBlank()) {
            String estadoNorm = estado.trim().toUpperCase(Locale.ROOT);
            if (admin.getId() != null && admin.getId().equals(idObjetivo)
                    && !Usuario.ESTADO_ACTIVO.equals(estadoNorm)) {
                throw new ExcepcionDominio("ACCION_NO_PERMITIDA",
                        "No puede desactivar ni suspender su propia cuenta de Superusuario");
            }
            objetivo.cambiarEstado(estadoNorm);
            if (Usuario.ESTADO_ACTIVO.equals(estadoNorm) && !objetivo.isCorreoVerificado()) {
                objetivo.marcarCorreoVerificado();
            }
        }

        if (nuevaClaveOpcional != null && !nuevaClaveOpcional.isBlank()) {
            if (!Usuario.cumplePoliticaClavePlana(nuevaClaveOpcional)) {
                throw new ExcepcionDominio("CLAVE_DEBIL",
                        "La nueva contrasena debe tener minimo 8 caracteres, mayuscula, minuscula y numero");
            }
            objetivo.actualizarContrasenaHash(passwordEncoder.encode(nuevaClaveOpcional));
        }

        if (objetivo instanceof Docente doc) {
            if (especialidad != null && !especialidad.isBlank()) {
                doc.setEspecialidad(especialidad);
            }
            doc.setBiografia(biografia);
        } else if (objetivo instanceof Estudiante est && tipoMembresia != null && !tipoMembresia.isBlank()) {
            est.configurarMembresiaPorAdmin(
                    tipoMembresia.trim().toUpperCase(Locale.ROOT), fechaFinPremium, admin);
        }

        Usuario actualizado = usuarioDao.guardar(objetivo);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "EDITAR_USUARIO", "Usuario:" + idObjetivo, actualizado.getCorreo()));
        return actualizado;
    }

    @Transactional
    public Usuario alternarActivacion(Superusuario admin, Long idObjetivo) {
        validarSuperusuario(admin);
        if (admin.getId() != null && admin.getId().equals(idObjetivo)) {
            throw new ExcepcionDominio("ACCION_NO_PERMITIDA",
                    "No puede desactivar su propia cuenta de Superusuario");
        }
        Usuario objetivo = usuarioDao.buscarPorId(idObjetivo)
                .orElseThrow(() -> new ExcepcionDominio("USUARIO_NO_ENCONTRADO", "Usuario no encontrado"));

        String nuevoEstado = Usuario.ESTADO_ACTIVO.equals(objetivo.getEstado())
                ? Usuario.ESTADO_INACTIVO
                : Usuario.ESTADO_ACTIVO;
        objetivo.cambiarEstado(nuevoEstado);
        if (Usuario.ESTADO_ACTIVO.equals(nuevoEstado) && !objetivo.isCorreoVerificado()) {
            objetivo.marcarCorreoVerificado();
        }

        Usuario guardado = usuarioDao.guardar(objetivo);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "CAMBIAR_ESTADO_USUARIO", "Usuario:" + idObjetivo, nuevoEstado));
        return guardado;
    }

    @Transactional
    public void eliminarUsuario(Superusuario admin, Long idObjetivo) {
        validarSuperusuario(admin);
        if (admin.getId() != null && admin.getId().equals(idObjetivo)) {
            throw new ExcepcionDominio("ACCION_NO_PERMITIDA", "No puede eliminar su propia cuenta de Superusuario");
        }
        if (usuarioDao.buscarPorId(idObjetivo).isEmpty()) {
            throw new ExcepcionDominio("USUARIO_NO_ENCONTRADO", "El usuario que intenta eliminar no existe");
        }
        usuarioDao.eliminarPorId(idObjetivo);
        auditoriaDao.guardar(new LogAuditoria(
                admin.getId(), "ELIMINAR_USUARIO", "Usuario:" + idObjetivo, "Eliminado por Superusuario"));
    }

    @Transactional(readOnly = true)
    public Page<Usuario> buscarUsuarios(String busqueda, String rol, String estado, int pagina, int tamano) {
        String patron = (busqueda == null || busqueda.isBlank())
                ? ""
                : "%" + busqueda.trim().toLowerCase(Locale.ROOT) + "%";
        String rolFiltro = (rol == null || rol.isBlank() || "TODOS".equalsIgnoreCase(rol))
                ? ""
                : rol.trim().toUpperCase(Locale.ROOT);
        String estadoFiltro = (estado == null || estado.isBlank() || "TODOS".equalsIgnoreCase(estado))
                ? ""
                : estado.trim().toUpperCase(Locale.ROOT);

        var pageable = PageRequest.of(Math.max(0, pagina), Math.max(1, Math.min(tamano, 100)));
        return usuarioDao.buscarConFiltros(patron, rolFiltro, estadoFiltro, pageable);
    }

    @Transactional(readOnly = true)
    public Page<LogAuditoria> listarLogsAuditoria(Superusuario admin, int pagina, int tamano) {
        validarSuperusuario(admin);
        var pageable = PageRequest.of(Math.max(0, pagina), Math.max(1, Math.min(tamano, 100)));
        return auditoriaDao.findAllByOrderByIdDesc(pageable);
    }

    @Transactional(readOnly = true)
    public Optional<Usuario> buscarActivoPorCorreo(String correo) {
        return usuarioDao.buscarPorCorreo(correo).filter(Usuario::estaActivo);
    }

    @Transactional
    public Usuario actualizarPerfilPropio(Usuario autenticado,
                                          String nombres, String apellidos, String telefono,
                                          String claveActual, String nuevaClave, String confirmarNuevaClave) {
        if (autenticado == null || autenticado.getId() == null) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Sesion invalida");
        }
        Usuario gestionado = usuarioDao.buscarPorId(autenticado.getId())
                .orElseThrow(() -> new ExcepcionDominio("USUARIO_NO_ENCONTRADO", "Usuario no encontrado"));

        gestionado.actualizarDatosPerfil(nombres, apellidos, telefono);

        if (nuevaClave != null && !nuevaClave.isBlank()) {
            if (claveActual == null || !passwordEncoder.matches(claveActual, gestionado.getContrasenaHash())) {
                throw new ExcepcionDominio("CLAVE_ACTUAL_INCORRECTA",
                        "La contrasena actual ingresada no es correcta");
            }
            if (!nuevaClave.equals(confirmarNuevaClave) || !Usuario.cumplePoliticaClavePlana(nuevaClave)) {
                throw new ExcepcionDominio("CLAVE_DEBIL",
                        "La nueva contrasena debe tener minimo 8 caracteres, mayuscula, minuscula y numero, y coincidir");
            }
            gestionado.actualizarContrasenaHash(passwordEncoder.encode(nuevaClave));
        }

        return usuarioDao.guardar(gestionado);
    }

    private void validarClaveYCorreoUnico(String correo, String claveTemporal) {
        if (!Usuario.cumplePoliticaClavePlana(claveTemporal)) {
            throw new ExcepcionDominio("CLAVE_DEBIL",
                    "La contrasena temporal debe tener minimo 8 caracteres, mayuscula, minuscula y numero");
        }
        if (usuarioDao.existePorCorreo(correo)) {
            throw new ExcepcionDominio("CORREO_DUPLICADO",
                    "Ya existe un usuario registrado con ese correo electronico");
        }
    }

    private void validarSuperusuario(Superusuario admin) {
        if (admin == null || !admin.estaActivo()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Operacion exclusiva del Superusuario activo");
        }
    }
}
