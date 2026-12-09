package com.fundacion.logica;

import com.fundacion.modelo.Donacion;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Implementacion hibrida de pasarela de pagos:
 * - Modo SANDBOX: checkout simulado local con verificacion real HMAC-SHA256.
 * - Modo WOMPI: redirige al Web Checkout oficial de Wompi Colombia con firma SHA-256 de integridad.
 */
@Component
public class PasarelaSimuladaImpl implements IPasarelaPago {

    private static final String ALGORITMO_HMAC = "HmacSHA256";
    private final byte[] secretoBytes;
    private final ConfiguracionCtrl configuracionCtrl;

    public PasarelaSimuladaImpl(String secretoWebhook) {
        this(secretoWebhook, null);
    }

    @Autowired
    public PasarelaSimuladaImpl(
            @Value("${app.payment.webhook-secret:SecretoWebhookPasarelaFundacionDesarrollo2026!}") String secretoWebhook,
            ConfiguracionCtrl configuracionCtrl) {
        this.secretoBytes = secretoWebhook.getBytes(StandardCharsets.UTF_8);
        this.configuracionCtrl = configuracionCtrl;
    }

    @Override
    public String procesarPago(Donacion donacion) {
        if (configuracionCtrl != null) {
            ConfiguracionCtrl.ConfigWompiInterna wompi = configuracionCtrl.obtenerConfigWompiInterna();
            if ("WOMPI".equalsIgnoreCase(wompi.modo())
                    && wompi.publicKey() != null && !wompi.publicKey().isBlank()
                    && wompi.integritySecret() != null && !wompi.integritySecret().isBlank()) {
                long montoCentavos = Math.round(donacion.getMontoTotal() * 100.0);
                String moneda = (wompi.moneda() != null && !wompi.moneda().isBlank()) ? wompi.moneda() : "COP";
                String ref = donacion.getReferenciaTransaccion();
                String firmaIntegridad = sha256Hex(ref + montoCentavos + moneda + wompi.integritySecret());
                String redirectUrl = URLEncoder.encode(
                        wompi.urlPublica() + "/estudiante/donaciones/historial", StandardCharsets.UTF_8);
                return "https://checkout.wompi.co/p/?public-key="
                        + URLEncoder.encode(wompi.publicKey(), StandardCharsets.UTF_8)
                        + "&currency=" + moneda
                        + "&amount-in-cents=" + montoCentavos
                        + "&reference=" + URLEncoder.encode(ref, StandardCharsets.UTF_8)
                        + "&signature:integrity=" + firmaIntegridad
                        + "&redirect-url=" + redirectUrl;
            }
        }
        return "/estudiante/pasarela-checkout?ref=" + donacion.getReferenciaTransaccion();
    }

    @Override
    public boolean verificarWebhook(String payload, String firmaRecibida) {
        if (payload == null || payload.isBlank() || firmaRecibida == null || firmaRecibida.isBlank()) {
            return false;
        }
        String esperada = calcularFirmaHmac(payload);
        if (MessageDigest.isEqual(
                esperada.getBytes(StandardCharsets.UTF_8),
                firmaRecibida.trim().toLowerCase().getBytes(StandardCharsets.UTF_8))) {
            return true;
        }
        if (configuracionCtrl != null) {
            String eventsSecret = configuracionCtrl.obtenerConfigWompiInterna().eventsSecret();
            if (eventsSecret != null && !eventsSecret.isBlank()) {
                String esperadaWompi = calcularFirmaHmacConSecreto(payload, eventsSecret.getBytes(StandardCharsets.UTF_8));
                return MessageDigest.isEqual(
                        esperadaWompi.getBytes(StandardCharsets.UTF_8),
                        firmaRecibida.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
                );
            }
        }
        return false;
    }

    public String calcularFirmaHmac(String payload) {
        return calcularFirmaHmacConSecreto(payload, secretoBytes);
    }

    private static String calcularFirmaHmacConSecreto(String payload, byte[] key) {
        try {
            Mac mac = Mac.getInstance(ALGORITMO_HMAC);
            mac.init(new SecretKeySpec(key, ALGORITMO_HMAC));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Error al calcular firma HMAC del webhook", ex);
        }
    }

    private static String sha256Hex(String texto) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Error al calcular firma SHA-256 de Wompi", ex);
        }
    }
}
