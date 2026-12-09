package com.fundacion.logica;

import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Donacion;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.DonacionDao;
import com.fundacion.persistencia.InscripcionDao;
import com.fundacion.persistencia.UsuarioDao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Controlador de logica para metricas y reportes administrativos exportables (CU27 / HU27).
 * Los CSV usan separador ';' y BOM UTF-8 para abrirse directamente en Microsoft Excel.
 */
@Service
public class ReporteCtrl {

    public static final String REPORTE_USUARIOS = "usuarios";
    public static final String REPORTE_DONACIONES = "donaciones";
    public static final String REPORTE_CURSOS = "cursos";
    private static final char SEPARADOR = ';';
    private static final byte[] BOM_UTF8 = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private final UsuarioDao usuarioDao;
    private final CursoDao cursoDao;
    private final DonacionDao donacionDao;
    private final InscripcionDao inscripcionDao;

    public ReporteCtrl(UsuarioDao usuarioDao, CursoDao cursoDao,
                       DonacionDao donacionDao, InscripcionDao inscripcionDao) {
        this.usuarioDao = usuarioDao;
        this.cursoDao = cursoDao;
        this.donacionDao = donacionDao;
        this.inscripcionDao = inscripcionDao;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> obtenerResumenGeneral() {
        List<Usuario> usuarios = usuarioDao.listarTodos();
        List<Curso> cursos = cursoDao.listarTodos();
        List<Donacion> donaciones = donacionDao.listarTodos();
        List<Inscripcion> inscripciones = inscripcionDao.listarTodos();

        long estudiantes = usuarios.stream().filter(u -> u instanceof Estudiante).count();
        long premium = usuarios.stream()
                .filter(u -> u instanceof Estudiante e && e.esPremiumVigente()).count();
        long docentes = usuarios.stream().filter(u -> u instanceof Docente).count();
        double recaudado = donaciones.stream()
                .filter(d -> "APPROVED".equals(d.getEstado()))
                .mapToDouble(Donacion::getMontoTotal).sum();
        long completadas = inscripciones.stream()
                .filter(i -> Inscripcion.ESTADO_COMPLETADO.equals(i.getEstado())).count();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalUsuarios", usuarios.size());
        m.put("totalEstudiantes", estudiantes);
        m.put("estudiantesPremium", premium);
        m.put("totalDocentes", docentes);
        m.put("totalCursos", cursos.size());
        m.put("cursosPublicados", cursos.stream().filter(c -> Curso.ESTADO_PUBLICADO.equals(c.getEstadoPublicacion())).count());
        m.put("totalInscripciones", inscripciones.size());
        m.put("cursosCompletados", completadas);
        m.put("totalDonaciones", donaciones.size());
        m.put("donacionesPendientes", donaciones.stream().filter(d -> "PENDING".equals(d.getEstado())).count());
        m.put("montoRecaudado", Math.round(recaudado * 100.0) / 100.0);
        return m;
    }

    @Transactional(readOnly = true)
    public byte[] exportarCsv(String tipoReporte) {
        String tipo = tipoReporte == null ? "" : tipoReporte.trim().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        switch (tipo) {
            case REPORTE_USUARIOS -> construirUsuarios(sb);
            case REPORTE_DONACIONES -> construirDonaciones(sb);
            case REPORTE_CURSOS -> construirCursos(sb);
            default -> throw new ExcepcionDominio("REPORTE_NO_SOPORTADO",
                    "Tipo de reporte no soportado. Use usuarios, donaciones o cursos");
        }
        byte[] cuerpo = sb.toString().getBytes(StandardCharsets.UTF_8);
        byte[] salida = new byte[BOM_UTF8.length + cuerpo.length];
        System.arraycopy(BOM_UTF8, 0, salida, 0, BOM_UTF8.length);
        System.arraycopy(cuerpo, 0, salida, BOM_UTF8.length, cuerpo.length);
        return salida;
    }

    private void construirUsuarios(StringBuilder sb) {
        fila(sb, "ID", "Nombre completo", "Correo", "Rol", "Estado", "Membresia", "Fin Premium", "Fecha registro");
        for (Usuario u : usuarioDao.listarTodos()) {
            String rol = u.getClass().getSimpleName();
            String membresia = (u instanceof Estudiante e) ? e.getTipoMembresia() : "-";
            String finPremium = (u instanceof Estudiante e && e.getFechaFinPremium() != null)
                    ? e.getFechaFinPremium().toLocalDate().toString() : "-";
            fila(sb, u.getId(), u.getNombreCompleto(), u.getCorreo(), rol, u.getEstado(),
                    membresia, finPremium, fecha(u.getFechaCreacion()));
        }
    }

    private void construirDonaciones(StringBuilder sb) {
        fila(sb, "ID", "Referencia", "Estudiante ID", "Donante", "Metodo", "Estado",
                "Monto base", "Monto adicional", "Monto total", "Moneda", "Periodo inicio", "Periodo fin", "Fecha");
        for (Donacion d : donacionDao.listarTodos()) {
            fila(sb, d.getId(), d.getReferenciaTransaccion(), d.getEstudianteId(), d.getNombreDonante(),
                    d.getMetodoPago(), d.getEstado(),
                    monto(d.getMontoFijoBase()), monto(d.getMontoAdicional()), monto(d.getMontoTotal()),
                    d.getMoneda(), d.getPeriodoInicio(), d.getPeriodoFin(), fecha(d.getFechaCreacion()));
        }
    }

    private void construirCursos(StringBuilder sb) {
        fila(sb, "ID", "Titulo", "Categoria", "Modalidad", "Acceso", "Estado", "Docente ID",
                "Inscritos", "Completados", "Tasa finalizacion %");
        for (Curso c : cursoDao.listarTodos()) {
            List<Inscripcion> ins = inscripcionDao.listarPorCurso(c.getId());
            long comp = ins.stream().filter(i -> Inscripcion.ESTADO_COMPLETADO.equals(i.getEstado())).count();
            double tasa = ins.isEmpty() ? 0.0 : (comp * 100.0) / ins.size();
            fila(sb, c.getId(), c.getTitulo(), c.getCategoria(), c.getModalidad(), c.getTipoAcceso(),
                    c.getEstadoPublicacion(), c.getDocenteId(), ins.size(), comp, monto(tasa));
        }
    }

    private static void fila(StringBuilder sb, Object... valores) {
        for (int i = 0; i < valores.length; i++) {
            if (i > 0) sb.append(SEPARADOR);
            sb.append(escapar(valores[i]));
        }
        sb.append("\r\n");
    }

    /** Escapa comillas/separadores y neutraliza inyeccion de formulas en Excel (=, +, -, @). */
    static String escapar(Object valor) {
        if (valor == null) return "";
        String s = String.valueOf(valor);
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0 && !s.matches("-?\\d+(\\.\\d+)?")) {
            s = "'" + s;
        }
        if (s.indexOf(SEPARADOR) >= 0 || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static String monto(double v) {
        return String.format(Locale.US, "%.2f", v);
    }

    private static String fecha(java.time.LocalDateTime f) {
        return f == null ? "-" : f.toString().replace('T', ' ').substring(0, Math.min(19, f.toString().length()));
    }
}
