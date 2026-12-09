package com.fundacion.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Clase abstracta raiz para todos los usuarios del sistema.
 * Pilares POO: Abstraccion, Encapsulamiento, Herencia y Polimorfismo.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class Usuario {

    public static final int MIN_LONGITUD_CLAVE = 8;
    public static final String ESTADO_PENDIENTE = "PENDIENTE";
    public static final String ESTADO_ACTIVO = "ACTIVO";
    public static final String ESTADO_INACTIVO = "INACTIVO";
    public static final String ESTADO_SUSPENDIDO = "SUSPENDIDO";

    private static final Pattern PATRON_CORREO =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Long id;

    @Column(name = "role", insertable = false, updatable = false, length = 20)
    protected String rolColumna;

    @Column(name = "correo", nullable = false, unique = true, length = 150)
    protected String correo;

    @Column(name = "contrasena_hash", nullable = false, length = 255)
    protected String contrasenaHash;

    @Column(name = "nombres", nullable = false, length = 80)
    protected String nombres;

    @Column(name = "apellidos", nullable = false, length = 80)
    protected String apellidos;

    @Column(name = "telefono", length = 30)
    protected String telefono;

    @Column(name = "correo_verificado", nullable = false)
    protected boolean correoVerificado;

    @Column(name = "estado", nullable = false, length = 20)
    protected String estado;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    protected LocalDateTime fechaCreacion;

    protected Usuario() {
        // Requerido por JPA
    }

    protected Usuario(String correo, String contrasenaHash, String nombres, String apellidos) {
        if (correo == null || correo.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El correo electronico es obligatorio");
        }
        if (contrasenaHash == null || contrasenaHash.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El hash de contrasena es obligatorio");
        }
        if (nombres == null || nombres.isBlank() || apellidos == null || apellidos.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Nombres y apellidos son obligatorios");
        }
        this.correo = correo.trim().toLowerCase(Locale.ROOT);
        if (!validarFormatoCorreo()) {
            throw new ExcepcionDominio("CORREO_INVALIDO", "El formato del correo electronico no es valido");
        }
        this.contrasenaHash = contrasenaHash;
        this.nombres = nombres.trim();
        this.apellidos = apellidos.trim();
        this.correoVerificado = false;
        this.estado = ESTADO_PENDIENTE;
        this.fechaCreacion = LocalDateTime.now();
    }

    public final boolean validarFormatoCorreo() {
        return correo != null && PATRON_CORREO.matcher(correo).matches();
    }

    public static boolean cumplePoliticaClavePlana(String clavePlana) {
        if (clavePlana == null || clavePlana.length() < MIN_LONGITUD_CLAVE) {
            return false;
        }
        boolean tieneMayus = clavePlana.chars().anyMatch(Character::isUpperCase);
        boolean tieneMinus = clavePlana.chars().anyMatch(Character::isLowerCase);
        boolean tieneNumero = clavePlana.chars().anyMatch(Character::isDigit);
        return tieneMayus && tieneMinus && tieneNumero;
    }

    public void marcarCorreoVerificado() {
        this.correoVerificado = true;
        if (ESTADO_PENDIENTE.equals(this.estado)) {
            this.estado = ESTADO_ACTIVO;
        }
    }

    public boolean estaActivo() {
        return ESTADO_ACTIVO.equals(this.estado) && this.correoVerificado;
    }

    public void cambiarEstado(String nuevoEstado) {
        if (!ESTADO_ACTIVO.equals(nuevoEstado)
                && !ESTADO_INACTIVO.equals(nuevoEstado)
                && !ESTADO_SUSPENDIDO.equals(nuevoEstado)
                && !ESTADO_PENDIENTE.equals(nuevoEstado)) {
            throw new ExcepcionDominio("ESTADO_INVALIDO", "Estado de usuario no permitido: " + nuevoEstado);
        }
        this.estado = nuevoEstado;
    }

    public void actualizarDatosPerfil(String nombres, String apellidos, String telefono) {
        if (nombres == null || nombres.isBlank() || apellidos == null || apellidos.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "Nombres y apellidos no pueden estar vacios");
        }
        this.nombres = nombres.trim();
        this.apellidos = apellidos.trim();
        this.telefono = (telefono == null || telefono.isBlank()) ? null : telefono.trim();
    }

    public void actualizarContrasenaHash(String nuevoHash) {
        if (nuevoHash == null || nuevoHash.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El hash de la nueva contrasena no puede ser vacio");
        }
        this.contrasenaHash = nuevoHash;
    }

    public void actualizarCorreoPorAdmin(String nuevoCorreo, Superusuario admin) {
        if (admin == null) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "Solo el Superusuario puede modificar directamente el correo");
        }
        if (nuevoCorreo == null || nuevoCorreo.isBlank()) {
            throw new ExcepcionDominio("DATOS_INVALIDOS", "El correo electronico no puede estar vacio");
        }
        String normalizado = nuevoCorreo.trim().toLowerCase(Locale.ROOT);
        if (!PATRON_CORREO.matcher(normalizado).matches()) {
            throw new ExcepcionDominio("CORREO_INVALIDO", "El formato del correo electronico no es valido");
        }
        this.correo = normalizado;
    }

    /** Metodo polimorfico que identifica el rol concreto. */
    public abstract String obtenerRol();

    /** Metodo polimorfico que determina acceso a un curso segun rol y membresia. */
    public abstract boolean puedeAccederCurso(Curso curso);

    public Long getId() {
        return id;
    }

    public String getCorreo() {
        return correo;
    }

    public String getContrasenaHash() {
        return contrasenaHash;
    }

    public String getNombres() {
        return nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public String getNombreCompleto() {
        return nombres + " " + apellidos;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = (telefono == null || telefono.isBlank()) ? null : telefono.trim();
    }

    public boolean isCorreoVerificado() {
        return correoVerificado;
    }

    public String getEstado() {
        return estado;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
}
