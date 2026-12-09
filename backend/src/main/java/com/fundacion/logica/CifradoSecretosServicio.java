package com.fundacion.logica;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Servicio de cifrado simetrico autenticado AES-256-GCM para proteger secretos
 * configurados por el Superusuario (SMTP, llaves Wompi) en base de datos.
 */
@Service
public class CifradoSecretosServicio {

    private static final String PREFIJO = "ENC:v1:";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec claveAes;
    private final SecureRandom random = new SecureRandom();

    public CifradoSecretosServicio(
            @Value("${app.jwt.secret:ClaveSecretaFundacionDesarrolloCambiarEnProduccionMinimo64Caracteres2026!}") String secretoMaestro) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha256.digest(secretoMaestro.getBytes(StandardCharsets.UTF_8));
            this.claveAes = new SecretKeySpec(keyBytes, "AES");
        } catch (Exception ex) {
            throw new IllegalStateException("No fue posible inicializar cifrado AES-256-GCM", ex);
        }
    }

    public String cifrar(String textoPlano) {
        if (textoPlano == null || textoPlano.isBlank()) {
            return "";
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, claveAes, new GCMParameterSpec(TAG_BITS, iv));
            byte[] cifrado = cipher.doFinal(textoPlano.trim().getBytes(StandardCharsets.UTF_8));
            ByteBuffer buf = ByteBuffer.allocate(iv.length + cifrado.length);
            buf.put(iv);
            buf.put(cifrado);
            return PREFIJO + Base64.getEncoder().encodeToString(buf.array());
        } catch (Exception ex) {
            throw new IllegalStateException("Error al cifrar secreto de configuracion", ex);
        }
    }

    public String descifrar(String valorAlmacenado) {
        if (valorAlmacenado == null || valorAlmacenado.isBlank()) {
            return "";
        }
        if (!valorAlmacenado.startsWith(PREFIJO)) {
            return valorAlmacenado.trim();
        }
        try {
            byte[] raw = Base64.getDecoder().decode(valorAlmacenado.substring(PREFIJO.length()));
            byte[] iv = new byte[IV_BYTES];
            byte[] cifrado = new byte[raw.length - IV_BYTES];
            System.arraycopy(raw, 0, iv, 0, IV_BYTES);
            System.arraycopy(raw, IV_BYTES, cifrado, 0, cifrado.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, claveAes, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            return "";
        }
    }

    public static String enmascarar(String valor) {
        if (valor == null || valor.isBlank()) {
            return "";
        }
        String limpio = valor.trim();
        if (limpio.length() <= 8) {
            return "****";
        }
        return limpio.substring(0, 4) + "..." + limpio.substring(limpio.length() - 4);
    }
}
