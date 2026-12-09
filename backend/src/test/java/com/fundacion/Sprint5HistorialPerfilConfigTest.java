package com.fundacion;

import com.fundacion.logica.ConfiguracionCtrl;
import com.fundacion.logica.GeneradorPdf;
import com.fundacion.modelo.Donacion;
import com.fundacion.modelo.ExcepcionDominio;
import com.fundacion.modelo.Superusuario;
import com.fundacion.persistencia.ConfiguracionSistemaDao;
import com.fundacion.persistencia.LogAuditoriaDao;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de Sprint 5 (HU16, HU18, HU19, HU22): PDF oficial y Configuracion Global.
 */
class Sprint5HistorialPerfilConfigTest {

    @Test
    void generadorPdfProduceDocumentoIsoValidoConCabeceraYCierreEof() {
        GeneradorPdf pdfService = new GeneradorPdf();
        Donacion d = new Donacion(
                10L, 25.00, 5.00, "PASARELA_ONLINE",
                "Lucia Torres", "CC", "52987654", "lucia@correo.com"
        );
        d.aprobar(30);

        byte[] bytes = pdfService.generarReciboDonacion(d);
        String texto = new String(bytes, StandardCharsets.ISO_8859_1);

        assertTrue(texto.startsWith("%PDF-1.4\n"));
        assertTrue(texto.contains("xref\n"));
        assertTrue(texto.endsWith("%%EOF\n"));
        assertTrue(texto.contains("Lucia Torres"));
    }

    @Test
    void configuracionGlobalValidaMontoPositivoYCategoriasSinDuplicados() {
        ConfiguracionSistemaDao cfgDao = Mockito.mock(ConfiguracionSistemaDao.class);
        LogAuditoriaDao audDao = Mockito.mock(LogAuditoriaDao.class);
        when(cfgDao.buscarPorId(any())).thenReturn(Optional.empty());
        when(cfgDao.guardar(any())).thenAnswer(inv -> inv.getArgument(0));

        ConfiguracionCtrl ctrl = new ConfiguracionCtrl(cfgDao, audDao, 25.00);
        Superusuario admin = new Superusuario("admin@fundacion.org", "hash", "Admin", "Uno");

        // Monto menor o igual a cero -> MONTO_INVALIDO
        ExcepcionDominio exMonto = assertThrows(ExcepcionDominio.class,
                () -> ctrl.actualizarConfiguracionGlobal(admin, 0.0, List.of("Fonoaudiologia")));
        assertEquals("MONTO_INVALIDO", exMonto.getCodigoError());

        // Categorias duplicadas -> CATEGORIA_DUPLICADA
        ExcepcionDominio exDup = assertThrows(ExcepcionDominio.class,
                () -> ctrl.actualizarConfiguracionGlobal(admin, 30.0, List.of("Voz", "voz")));
        assertEquals("CATEGORIA_DUPLICADA", exDup.getCodigoError());

        // Configuracion valida
        ctrl.actualizarConfiguracionGlobal(admin, 35.0, List.of("Fonoaudiologia", "Lenguaje"));
    }
}
