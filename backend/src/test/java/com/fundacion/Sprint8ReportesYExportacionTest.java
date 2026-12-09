package com.fundacion;

import com.fundacion.logica.ReporteCtrl;
import com.fundacion.modelo.Docente;
import com.fundacion.modelo.Estudiante;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Usuario;
import com.fundacion.persistencia.CursoDao;
import com.fundacion.persistencia.DonacionDao;
import com.fundacion.persistencia.InscripcionDao;
import com.fundacion.persistencia.UsuarioDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de Sprint 8 (HU27): metricas y exportacion CSV segura para Excel.
 */
class Sprint8ReportesYExportacionTest {

    private UsuarioDao usuarioDao;
    private ReporteCtrl reporteCtrl;

    @BeforeEach
    void preparar() {
        usuarioDao = Mockito.mock(UsuarioDao.class);
        CursoDao cursoDao = Mockito.mock(CursoDao.class);
        DonacionDao donacionDao = Mockito.mock(DonacionDao.class);
        InscripcionDao inscripcionDao = Mockito.mock(InscripcionDao.class);
        reporteCtrl = new ReporteCtrl(usuarioDao, cursoDao, donacionDao, inscripcionDao);

        List<Usuario> usuarios = List.of(
                new Estudiante("ana@correo.com", "hash", "=CMD()", "Ruiz"),
                new Docente("doc@fundacion.org", "hash", "Luis", "Paz; Gil", "Voz")
        );
        when(usuarioDao.listarTodos()).thenReturn(usuarios);
        when(cursoDao.listarTodos()).thenReturn(List.of());
        when(donacionDao.listarTodos()).thenReturn(List.of());
        when(inscripcionDao.listarTodos()).thenReturn(List.of());
    }

    @Test
    void resumenCuentaEstudiantesYDocentes() {
        Map<String, Object> m = reporteCtrl.obtenerResumenGeneral();
        assertEquals(2, m.get("totalUsuarios"));
        assertEquals(1L, m.get("totalEstudiantes"));
        assertEquals(1L, m.get("totalDocentes"));
    }

    @Test
    void csvIncluyeBomEscapaSeparadorYNeutralizaFormulas() {
        byte[] csv = reporteCtrl.exportarCsv("usuarios");
        assertEquals((byte) 0xEF, csv[0]);
        String texto = new String(csv, 3, csv.length - 3, StandardCharsets.UTF_8);
        assertTrue(texto.startsWith("ID;Nombre completo;Correo"));
        assertTrue(texto.contains("'=CMD() Ruiz"));
        assertFalse(texto.contains(";=CMD()"));
        assertTrue(texto.contains("\"Luis Paz; Gil\""));
    }

    @Test
    void tipoDeReporteDesconocidoEsRechazado() {
        ExcepcionDominio ex = assertThrows(ExcepcionDominio.class, () -> reporteCtrl.exportarCsv("salarios"));
        assertEquals("REPORTE_NO_SOPORTADO", ex.getCodigoError());
    }
}
