package com.fundacion.logica;

import com.fundacion.modelo.Donacion;
import com.fundacion.modelo.Inscripcion;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generador nativo de documentos PDF validos (estandar ISO %PDF-1.4 con tabla xref exacta)
 * para Recibos de Donacion (RQ19 / HU16) y Certificados de Finalizacion (RQ31 / HU26).
 */
@Service
public class GeneradorPdf {

    public byte[] generarReciboDonacion(Donacion d) {
        List<String> lineas = List.of(
                "COMPROBANTE OFICIAL DE DONACION MENSUAL",
                "Plataforma Web Educativa - Fundacion",
                "------------------------------------------------------------------------",
                "Referencia de Transaccion : " + valorSeguro(d.getReferenciaTransaccion()),
                "Estado del Pago           : " + valorSeguro(d.getEstado()),
                "Fecha de Registro         : " + (d.getFechaCreacion() != null ? d.getFechaCreacion().toString().replace('T', ' ') : "-"),
                "Donante                   : " + valorSeguro(d.getNombreDonante()),
                "Documento                 : " + valorSeguro(d.getTipoDocumento()) + " " + valorSeguro(d.getNumeroDocumento()),
                "Correo Electronico        : " + valorSeguro(d.getCorreoRecibo()),
                "Metodo de Pago            : " + valorSeguro(d.getMetodoPago()),
                "------------------------------------------------------------------------",
                String.format(Locale.US, "Monto Fijo Mensual Base   : $%.2f %s", d.getMontoFijoBase(), d.getMoneda()),
                String.format(Locale.US, "Monto Adicional Voluntario: $%.2f %s", d.getMontoAdicional(), d.getMoneda()),
                String.format(Locale.US, "MONTO TOTAL APORTADO      : $%.2f %s", d.getMontoTotal(), d.getMoneda()),
                "------------------------------------------------------------------------",
                "Periodo Membresia Premium : " + valorSeguro(d.getPeriodoInicio()) + " a " + valorSeguro(d.getPeriodoFin()),
                "",
                "Gracias por apoyar los programas educativos y sociales de la Fundacion."
        );
        return construirPdfUnaPagina(lineas);
    }

    public byte[] generarCertificadoCurso(Inscripcion ins, String nombreEstudiante, String tituloCurso) {
        List<String> lineas = List.of(
                "CERTIFICADO OFICIAL DE APROBACION",
                "La Fundacion otorga la presente constancia a:",
                "------------------------------------------------------------------------",
                "Estudiante                : " + valorSeguro(nombreEstudiante),
                "Curso Completado          : " + valorSeguro(tituloCurso),
                String.format(Locale.US, "Calificacion Examen Final : %.2f%%",
                        ins.getCalificacionFinal() != null ? ins.getCalificacionFinal() : 100.0),
                "Fecha de Aprobacion       : " + (ins.getFechaCompletado() != null
                        ? ins.getFechaCompletado().toLocalDate().toString() : "-"),
                "Codigo Unico Verificacion : " + valorSeguro(ins.getCodigoCertificado()),
                "------------------------------------------------------------------------",
                "Documento emitido digitalmente por la Plataforma Educativa de la Fundacion."
        );
        return construirPdfUnaPagina(lineas);
    }

    private byte[] construirPdfUnaPagina(List<String> lineas) {
        StringBuilder flujoTexto = new StringBuilder();
        flujoTexto.append("BT\n");
        int y = 750;
        for (int i = 0; i < lineas.size(); i++) {
            String fuente = (i == 0) ? "/F2 15 Tf\n" : (i == 1 ? "/F1 11 Tf\n" : "/F1 10 Tf\n");
            flujoTexto.append(fuente);
            flujoTexto.append("1 0 0 1 55 ").append(y).append(" Tm\n");
            flujoTexto.append("(").append(escaparTextoPdf(lineas.get(i))).append(") Tj\n");
            y -= (i <= 1) ? 24 : 18;
        }
        flujoTexto.append("ET\n");

        byte[] contenidoBytes = flujoTexto.toString().getBytes(StandardCharsets.ISO_8859_1);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();

        escribirAscii(out, "%PDF-1.4\n");

        // Objeto 1: Catalog
        offsets.add(out.size());
        escribirAscii(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        // Objeto 2: Pages
        offsets.add(out.size());
        escribirAscii(out, "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");

        // Objeto 3: Page (A4 595 x 842)
        offsets.add(out.size());
        escribirAscii(out,
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                        + "/Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>\nendobj\n");

        // Objeto 4: Fuente Helvetica regular (WinAnsiEncoding soporta tildes y enes)
        offsets.add(out.size());
        escribirAscii(out, "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\nendobj\n");

        // Objeto 5: Fuente Helvetica-Bold
        offsets.add(out.size());
        escribirAscii(out, "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>\nendobj\n");

        // Objeto 6: Stream de contenido
        offsets.add(out.size());
        escribirAscii(out, "6 0 obj\n<< /Length " + contenidoBytes.length + " >>\nstream\n");
        out.writeBytes(contenidoBytes);
        escribirAscii(out, "\nendstream\nendobj\n");

        int xrefPos = out.size();
        escribirAscii(out, "xref\n0 " + (offsets.size() + 1) + "\n");
        escribirAscii(out, "0000000000 65535 f \n");
        for (int pos : offsets) {
            escribirAscii(out, String.format(Locale.US, "%010d 00000 n \n", pos));
        }
        escribirAscii(out, "trailer\n<< /Size " + (offsets.size() + 1) + " /Root 1 0 R >>\n");
        escribirAscii(out, "startxref\n" + xrefPos + "\n%%EOF\n");

        return out.toByteArray();
    }

    private static void escribirAscii(ByteArrayOutputStream out, String s) {
        out.writeBytes(s.getBytes(StandardCharsets.US_ASCII));
    }

    private static String escaparTextoPdf(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private static String valorSeguro(Object v) {
        return v == null ? "-" : String.valueOf(v);
    }
}
