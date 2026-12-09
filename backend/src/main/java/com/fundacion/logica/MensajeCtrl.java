package com.fundacion.logica;

import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Mensaje;
import com.fundacion.modelo.Superusuario;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.InscripcionDao;
import com.fundacion.persistencia.MensajeDao;
import com.fundacion.persistencia.UsuarioDao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Controlador de logica para mensajeria interna asincrona vinculada a cursos (CU17 / HU17).
 */
@Service
public class MensajeCtrl {

    private final MensajeDao mensajeDao;
    private final CursoDao cursoDao;
    private final InscripcionDao inscripcionDao;
    private final UsuarioDao usuarioDao;
    private final INotificable notificador;

    public record ContactoMensajeria(
            Long cursoId,
            String tituloCurso,
            Long destinatarioId,
            String nombreDestinatario,
            String correoDestinatario,
            String rolDestinatario
    ) {}

    public record MensajeEnriquecido(
            Long id,
            Long cursoId,
            Long remitenteId,
            String nombreRemitente,
            Long destinatarioId,
            String nombreDestinatario,
            String asunto,
            String contenido,
            String adjuntoUrl,
            boolean leido,
            LocalDateTime fechaEnvio
    ) {}

    public MensajeCtrl(MensajeDao mensajeDao,
                       CursoDao cursoDao,
                       InscripcionDao inscripcionDao,
                       UsuarioDao usuarioDao,
                       INotificable notificador) {
        this.mensajeDao = mensajeDao;
        this.cursoDao = cursoDao;
        this.inscripcionDao = inscripcionDao;
        this.usuarioDao = usuarioDao;
        this.notificador = notificador;
    }

    @Transactional(readOnly = true)
    public List<ContactoMensajeria> listarContactosPermitidos(Usuario actual) {
        List<ContactoMensajeria> contactos = new ArrayList<>();

        if (actual instanceof Estudiante est) {
            for (Inscripcion ins : inscripcionDao.findByEstudianteIdOrderByIdDesc(est.getId())) {
                cursoDao.buscarPorId(ins.getCursoId()).ifPresent(curso ->
                        usuarioDao.buscarPorId(curso.getDocenteId()).ifPresent(doc ->
                                contactos.add(new ContactoMensajeria(
                                        curso.getId(), curso.getTitulo(),
                                        doc.getId(), doc.getNombreCompleto(), doc.getCorreo(), doc.obtenerRol()
                                ))
                        )
                );
            }
        } else if (actual instanceof Docente || actual instanceof Superusuario) {
            List<Curso> cursos = (actual instanceof Superusuario)
                    ? cursoDao.listarTodos()
                    : cursoDao.listarPorDocente(actual.getId());
            for (Curso curso : cursos) {
                for (Inscripcion ins : inscripcionDao.listarPorCurso(curso.getId())) {
                    usuarioDao.buscarPorId(ins.getEstudianteId()).ifPresent(alu ->
                            contactos.add(new ContactoMensajeria(
                                    curso.getId(), curso.getTitulo(),
                                    alu.getId(), alu.getNombreCompleto(), alu.getCorreo(), alu.obtenerRol()
                            ))
                    );
                }
            }
        }
        return contactos;
    }

    @Transactional
    public MensajeEnriquecido enviarMensaje(Usuario remitente, Long cursoId, Long destinatarioId,
                                            String asunto, String contenido, String adjuntoUrl) {
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso no existe"));
        Usuario destinatario = usuarioDao.buscarPorId(destinatarioId)
                .orElseThrow(() -> new ExcepcionDominio("USUARIO_NO_ENCONTRADO", "El destinatario no existe"));

        if (remitente instanceof Estudiante) {
            if (inscripcionDao.buscarPorEstudianteYCurso(remitente.getId(), cursoId).isEmpty()) {
                throw new ExcepcionDominio("NO_INSCRITO",
                        "Solo puede enviar mensajes en cursos en los que se encuentra inscrito");
            }
            if (!destinatarioId.equals(curso.getDocenteId())) {
                throw new ExcepcionDominio("DESTINATARIO_INVALIDO",
                        "El estudiante solo puede escribir al docente titular del curso");
            }
        } else if (remitente instanceof Docente) {
            if (!remitente.getId().equals(curso.getDocenteId())) {
                throw new ExcepcionDominio("ACCESO_DENEGADO", "Este curso no pertenece a su cuenta docente");
            }
            if (inscripcionDao.buscarPorEstudianteYCurso(destinatarioId, cursoId).isEmpty()) {
                throw new ExcepcionDominio("DESTINATARIO_INVALIDO",
                        "El estudiante destinatario no esta inscrito en este curso");
            }
        }

        Mensaje guardado = mensajeDao.guardar(new Mensaje(
                cursoId, remitente.getId(), destinatarioId, asunto, contenido, adjuntoUrl
        ));

        notificador.enviarCorreo(
                destinatario.getCorreo(),
                "Nuevo mensaje en el curso \"" + curso.getTitulo() + "\": " + guardado.getAsunto(),
                "Has recibido un mensaje de " + remitente.getNombreCompleto() + ":\n\n" + guardado.getContenido()
        );

        return enriquecer(guardado);
    }

    @Transactional
    public List<MensajeEnriquecido> listarHilosYMarcarLeidos(Long cursoId, Usuario actual) {
        Curso curso = cursoDao.buscarPorId(cursoId)
                .orElseThrow(() -> new ExcepcionDominio("CURSO_NO_ENCONTRADO", "El curso no existe"));
        if (actual instanceof Estudiante
                && inscripcionDao.buscarPorEstudianteYCurso(actual.getId(), cursoId).isEmpty()) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "No esta inscrito en este curso");
        }
        if (actual instanceof Docente && !actual.getId().equals(curso.getDocenteId())) {
            throw new ExcepcionDominio("ACCESO_DENEGADO", "No es el docente titular de este curso");
        }

        List<Mensaje> mensajes = mensajeDao.listarPorCursoYUsuario(cursoId, actual.getId());
        for (Mensaje m : mensajes) {
            if (m.getDestinatarioId().equals(actual.getId()) && !m.isLeido()) {
                m.marcarLeido();
                mensajeDao.guardar(m);
            }
        }
        return mensajes.stream().map(this::enriquecer).toList();
    }

    private MensajeEnriquecido enriquecer(Mensaje m) {
        String nomRem = usuarioDao.buscarPorId(m.getRemitenteId())
                .map(Usuario::getNombreCompleto).orElse("Usuario #" + m.getRemitenteId());
        String nomDest = usuarioDao.buscarPorId(m.getDestinatarioId())
                .map(Usuario::getNombreCompleto).orElse("Usuario #" + m.getDestinatarioId());
        return new MensajeEnriquecido(
                m.getId(), m.getCursoId(), m.getRemitenteId(), nomRem,
                m.getDestinatarioId(), nomDest, m.getAsunto(), m.getContenido(),
                m.getAdjuntoUrl(), m.isLeido(), m.getFechaEnvio()
        );
    }
}
