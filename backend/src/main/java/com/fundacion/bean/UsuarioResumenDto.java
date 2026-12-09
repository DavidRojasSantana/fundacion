package com.fundacion.bean;

import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.Usuario;

import java.time.LocalDateTime;

/**
 * Vista segura de un Usuario hacia el frontend (nunca incluye hash de contrasena).
 */
public record UsuarioResumenDto(
        Long id,
        String correo,
        String nombres,
        String apellidos,
        String nombreCompleto,
        String telefono,
        String rol,
        String estado,
        boolean correoVerificado,
        LocalDateTime fechaCreacion,
        String especialidad,
        String biografia,
        String tipoMembresia,
        boolean esPremium,
        LocalDateTime fechaFinPremium
) {
    public static UsuarioResumenDto desdeEntidad(Usuario u) {
        String esp = null;
        String bio = null;
        String memb = null;
        boolean premium = false;
        LocalDateTime finPrem = null;

        if (u instanceof Docente d) {
            esp = d.getEspecialidad();
            bio = d.getBiografia();
        } else if (u instanceof Estudiante e) {
            memb = e.getTipoMembresia();
            premium = e.esPremiumVigente();
            finPrem = e.getFechaFinPremium();
        }

        return new UsuarioResumenDto(
                u.getId(),
                u.getCorreo(),
                u.getNombres(),
                u.getApellidos(),
                u.getNombreCompleto(),
                u.getTelefono(),
                u.obtenerRol(),
                u.getEstado(),
                u.isCorreoVerificado(),
                u.getFechaCreacion(),
                esp,
                bio,
                memb,
                premium,
                finPrem
        );
    }
}
