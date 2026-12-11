package com.cinema.payment.pasarela;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Verifica la cabecera x-signature de las notificaciones de Mercado Pago:
 * "ts=...,v1=..." donde v1 es HMAC-SHA256 (clave secreta del webhook) de
 * "id:{data.id};request-id:{x-request-id};ts:{ts};".
 * Aunque la firma sea válida, el estado del pago siempre se vuelve a consultar a la API.
 */
public final class FirmaWebhook {

    private FirmaWebhook() {
    }

    public static boolean esValida(String cabeceraFirma, String requestId, String dataId, String secreto) {
        if (cabeceraFirma == null || secreto == null || secreto.isBlank()) {
            return false;
        }
        String ts = null;
        String v1 = null;
        for (String parte : cabeceraFirma.split(",")) {
            String[] kv = parte.trim().split("=", 2);
            if (kv.length == 2 && kv[0].equals("ts")) ts = kv[1].trim();
            if (kv.length == 2 && kv[0].equals("v1")) v1 = kv[1].trim();
        }
        if (ts == null || v1 == null) {
            return false;
        }
        StringBuilder manifiesto = new StringBuilder();
        if (dataId != null && !dataId.isBlank()) manifiesto.append("id:").append(dataId.toLowerCase(Locale.ROOT)).append(';');
        if (requestId != null && !requestId.isBlank()) manifiesto.append("request-id:").append(requestId).append(';');
        manifiesto.append("ts:").append(ts).append(';');
        String esperado = hmac(manifiesto.toString(), secreto);
        return MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8),
                v1.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    static String hmac(String texto, String secreto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
