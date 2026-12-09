package com.fundacion.bean;

import com.fundacion.logica.ConfiguracionCtrl;
import com.fundacion.logica.CursoCtrl;
import com.fundacion.logica.DonacionCtrl;
import com.fundacion.modelo.Curso;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bean de estado, parametros publicos y recursos tecnicos SEO (sitemap.xml y robots.txt).
 */
@RestController
@RequestMapping("/api/v1/sistema")
public class SistemaBean {

    private final DonacionCtrl donacionCtrl;
    private final ConfiguracionCtrl configuracionCtrl;
    private final CursoCtrl cursoCtrl;

    public SistemaBean(DonacionCtrl donacionCtrl,
                       ConfiguracionCtrl configuracionCtrl,
                       CursoCtrl cursoCtrl) {
        this.donacionCtrl = donacionCtrl;
        this.configuracionCtrl = configuracionCtrl;
        this.cursoCtrl = cursoCtrl;
    }

    @GetMapping("/categorias")
    public ResponseEntity<List<String>> listarCategoriasOficiales() {
        return ResponseEntity.ok(configuracionCtrl.obtenerCategoriasCursos());
    }

    @GetMapping("/seo")
    public ResponseEntity<ConfiguracionCtrl.ConfiguracionSeo> obtenerConfiguracionSeo() {
        return ResponseEntity.ok(configuracionCtrl.obtenerConfiguracionSeo());
    }

    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> obtenerRobotsTxt() {
        String baseUrl = configuracionCtrl.obtenerConfiguracionSeo().urlPublica();
        String robots = """
                User-agent: *
                Allow: /
                Allow: /cursos
                Disallow: /superadmin/
                Disallow: /docente/
                Disallow: /estudiante/
                Disallow: /perfil
                Disallow: /mensajes
                Disallow: /api/

                Sitemap: %s/sitemap.xml
                """.formatted(baseUrl);
        return ResponseEntity.ok(robots);
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> obtenerSitemapXml() {
        String baseUrl = configuracionCtrl.obtenerConfiguracionSeo().urlPublica();
        String hoy = LocalDate.now().toString();
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        agregarUrl(xml, baseUrl + "/", hoy, "weekly", "1.0");
        agregarUrl(xml, baseUrl + "/cursos", hoy, "daily", "0.9");

        for (Curso c : cursoCtrl.listarCatalogoPublicado()) {
            String slug = generarSlug(c.getId(), c.getTitulo());
            String fecha = c.getFechaCreacion() != null ? c.getFechaCreacion().toLocalDate().toString() : hoy;
            agregarUrl(xml, baseUrl + "/cursos/" + slug, fecha, "weekly", "0.8");
        }
        xml.append("</urlset>\n");
        return ResponseEntity.ok(xml.toString());
    }

    @GetMapping("/salud")
    public ResponseEntity<Map<String, Object>> verificarSalud() {
        Map<String, Object> estado = new LinkedHashMap<>();
        estado.put("estado", "OPERATIVO");
        estado.put("servicio", "fundacion-backend");
        estado.put("arquitectura", "POO 4 Capas (modelo, persistencia, logica, bean)");
        estado.put("sprintActivo", "Version 1.0 - Completo + SEO");
        estado.put("montoBaseDonacionUsd", donacionCtrl.obtenerMontoFijoBaseActual());
        estado.put("rolesSoportados", List.of("SUPERADMIN", "DOCENTE", "ESTUDIANTE"));
        estado.put("timestamp", LocalDateTime.now().toString());
        return ResponseEntity.ok(estado);
    }

    private static void agregarUrl(StringBuilder xml, String loc, String lastmod, String freq, String priority) {
        xml.append("  <url>\n")
                .append("    <loc>").append(escaparXml(loc)).append("</loc>\n")
                .append("    <lastmod>").append(lastmod).append("</lastmod>\n")
                .append("    <changefreq>").append(freq).append("</changefreq>\n")
                .append("    <priority>").append(priority).append("</priority>\n")
                .append("  </url>\n");
    }

    private static String generarSlug(Long id, String titulo) {
        String base = Normalizer.normalize(titulo == null ? "curso" : titulo, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        return id + (base.isEmpty() ? "" : "-" + base);
    }

    private static String escaparXml(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
