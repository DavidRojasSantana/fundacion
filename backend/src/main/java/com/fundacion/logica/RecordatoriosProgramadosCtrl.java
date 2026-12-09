package com.fundacion.logica;

import com.fundacion.modelo.ClaseEnVivo;
import com.fundacion.modelo.Curso;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.Inscripcion;
import com.fundacion.modelo.Modulo;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.InscripcionDao;
import com.fundacion.persistencia.UsuarioDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Tareas programadas de notificaciones automaticas por correo (CU21 / HU21):
 * 1) Aviso 3 dias antes del vencimiento mensual Premium.
 * 2) Recordatorio de clases en vivo proximas (Google Meet / Zoom en las siguientes 24h).
 */
@Service
public class RecordatoriosProgramadosCtrl {

    private static final Logger log = LoggerFactory.getLogger(RecordatoriosProgramadosCtrl.class);

    private final UsuarioDao usuarioDao;
    private final CursoDao cursoDao;
    private final InscripcionDao inscripcionDao;
    private final INotificable notificador;

    public RecordatoriosProgramadosCtrl(UsuarioDao usuarioDao,
                                        CursoDao cursoDao,
                                        InscripcionDao inscripcionDao,
                                        INotificable notificador) {
        this.usuarioDao = usuarioDao;
        this.cursoDao = cursoDao;
        this.inscripcionDao = inscripcionDao;
        this.notificador = notificador;
    }

    @Scheduled(cron = "0 0 8 * * *")
    @Transactional(readOnly = true)
    public int enviarAvisosVencimiento3DiasAntes() {
        LocalDateTime inicioVentana = LocalDateTime.now().plusDays(2).withHour(0).withMinute(0);
        LocalDateTime finVentana = LocalDateTime.now().plusDays(3).withHour(23).withMinute(59);
        List<Estudiante> porVencer = usuarioDao.listarPremiumPorVencer(inicioVentana, finVentana);
        for (Estudiante est : porVencer) {
            notificador.enviarCorreo(
                    est.getCorreo(),
                    "Tu membresia Premium vence en 3 dias - Fundacion",
                    "Hola " + est.getNombres() + ",\n\nTu membresia mensual Premium vence el "
                            + est.getFechaFinPremium().toLocalDate()
                            + ". Realiza tu renovacion mensual para conservar acceso ininterrumpido a los cursos Premium."
            );
        }
        if (!porVencer.isEmpty()) {
            log.info("Enviados {} recordatorios de vencimiento Premium (3 dias antes)", porVencer.size());
        }
        return porVencer.size();
    }

    @Scheduled(cron = "0 30 7 * * *")
    @Transactional(readOnly = true)
    public int enviarRecordatoriosClasesEnVivo24h() {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime limite24h = ahora.plusHours(24);
        int enviados = 0;

        for (Curso curso : cursoDao.listarPublicados()) {
            for (Modulo m : curso.getModulosOrdenados()) {
                if (m.getContenido() instanceof ClaseEnVivo vivo
                        && vivo.getFechaHoraInicio() != null
                        && vivo.getFechaHoraInicio().isAfter(ahora)
                        && vivo.getFechaHoraInicio().isBefore(limite24h)) {

                    for (Inscripcion ins : inscripcionDao.listarPorCurso(curso.getId())) {
                        var aluOpt = usuarioDao.buscarPorId(ins.getEstudianteId());
                        if (aluOpt.isPresent() && aluOpt.get().estaActivo()) {
                            notificador.enviarCorreo(
                                    aluOpt.get().getCorreo(),
                                    "Recordatorio de clase en vivo hoy: " + curso.getTitulo(),
                                    "Hola " + aluOpt.get().getNombres() + ",\n\nTienes programada la sesion en vivo \""
                                            + m.getTitulo() + "\" por " + vivo.getPlataforma()
                                            + " a las " + vivo.getFechaHoraInicio().toString().replace('T', ' ')
                                            + " (" + vivo.getZonaHoraria() + ").\nIngresa al aula virtual para unirte."
                            );
                            enviados++;
                        }
                    }
                }
            }
        }
        return enviados;
    }
}
