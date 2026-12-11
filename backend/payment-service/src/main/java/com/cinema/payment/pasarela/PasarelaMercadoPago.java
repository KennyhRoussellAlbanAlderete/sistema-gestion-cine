package com.cinema.payment.pasarela;

import com.cinema.payment.model.Pago;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Checkout Pro de Mercado Pago (API REST, sin SDK). Con credenciales de prueba funciona en el sandbox.
 * El resultado nunca se toma de la notificación ni del retorno del navegador: siempre se consulta a la API.
 */
@Component
@ConditionalOnProperty(name = "pagos.proveedor", havingValue = "mercadopago")
public class PasarelaMercadoPago implements Pasarela {

    private static final Logger log = LoggerFactory.getLogger(PasarelaMercadoPago.class);
    private static final DateTimeFormatter ISO_MP = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");

    private final RestClient api;
    private final String accessToken;
    private final String secretoWebhook;
    private final String urlWeb;
    private final String urlNotificaciones;
    private final Clock reloj;

    public PasarelaMercadoPago(RestClient.Builder builder,
                               @Value("${pagos.mercadopago.api-url}") String apiUrl,
                               @Value("${pagos.mercadopago.access-token:}") String accessToken,
                               @Value("${pagos.mercadopago.webhook-secret:}") String secretoWebhook,
                               @Value("${pagos.url-web}") String urlWeb,
                               @Value("${pagos.mercadopago.url-notificaciones:}") String urlNotificaciones,
                               Clock reloj) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalStateException("PAGOS_PROVEEDOR=mercadopago requiere MP_ACCESS_TOKEN (credencial de prueba)");
        }
        this.api = builder.baseUrl(apiUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .build();
        this.accessToken = accessToken;
        this.secretoWebhook = secretoWebhook;
        this.urlWeb = urlWeb.replaceAll("/+$", "");
        this.urlNotificaciones = urlNotificaciones;
        this.reloj = reloj;
    }

    @Override
    public String codigo() {
        return "MERCADOPAGO";
    }

    @Override
    public String nombre() {
        return "Mercado Pago";
    }

    @Override
    public Checkout crear(Pago pago, List<Concepto> conceptos) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("items", conceptos.stream().map(c -> Map.of(
                "id", c.id(), "title", c.titulo(), "quantity", c.cantidad(),
                "unit_price", c.precioUnitario(), "currency_id", "PEN")).toList());
        cuerpo.put("external_reference", Pasarela.referencia(pago));
        cuerpo.put("statement_descriptor", "CINESYSTEM");
        cuerpo.put("metadata", Map.of("pago_id", pago.getId()));
        ZonedDateTime ahora = ZonedDateTime.now(reloj);
        cuerpo.put("expires", true);
        cuerpo.put("expiration_date_from", ahora.format(ISO_MP));
        cuerpo.put("expiration_date_to", pago.getVenceEn().atZone(reloj.getZone()).format(ISO_MP));
        // Mercado Pago no acepta localhost en back_urls: en local el cliente vuelve con su pestaña
        // y la web consulta el estado; con un dominio real, vuelve solo al aprobarse.
        if (esDireccionPublica(urlWeb)) {
            String vuelta = urlWeb + "/pago/" + pago.getId();
            cuerpo.put("back_urls", Map.of("success", vuelta, "pending", vuelta, "failure", vuelta));
            cuerpo.put("auto_return", "approved");
        }
        if (urlNotificaciones != null && urlNotificaciones.startsWith("https://")) {
            cuerpo.put("notification_url", urlNotificaciones.replaceAll("/+$", "")
                    + "/api/payments/webhooks/mercadopago?source_news=webhooks");
        }
        try {
            JsonNode r = api.post().uri("/checkout/preferences")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(JsonNode.class);
            String url = accessToken.startsWith("TEST-") && r.hasNonNull("sandbox_init_point")
                    ? r.get("sandbox_init_point").asText() : r.path("init_point").asText();
            return new Checkout(r.path("id").asText(), url);
        } catch (RestClientException e) {
            throw new PasarelaException("No se pudo abrir el pago en Mercado Pago: " + resumen(e), e);
        }
    }

    @Override
    public Optional<ResultadoPago> consultar(Pago pago, String pagoExternoId) {
        try {
            if (pagoExternoId != null && !pagoExternoId.isBlank()) {
                ResultadoPago r = consultarPorId(pagoExternoId);
                // Un id de pago ajeno (por ejemplo, manipulado en la URL de retorno) se ignora
                return Pasarela.referencia(pago).equals(r.referenciaExterna()) ? Optional.of(r) : Optional.empty();
            }
            JsonNode r = api.get().uri(u -> u.path("/v1/payments/search")
                            .queryParam("external_reference", Pasarela.referencia(pago))
                            .queryParam("sort", "date_created")
                            .queryParam("criteria", "desc")
                            .build())
                    .retrieve().body(JsonNode.class);
            JsonNode elegido = null;
            for (JsonNode p : r.path("results")) {
                if (elegido == null) elegido = p;                       // el más reciente
                if ("approved".equals(p.path("status").asText())) {    // pero un aprobado tiene prioridad
                    elegido = p;
                    break;
                }
            }
            return Optional.ofNullable(elegido).map(PasarelaMercadoPago::aResultado);
        } catch (RestClientException e) {
            throw new PasarelaException("No se pudo consultar Mercado Pago: " + resumen(e), e);
        }
    }

    public ResultadoPago consultarPorId(String pagoExternoId) {
        JsonNode p = api.get().uri("/v1/payments/{id}", pagoExternoId).retrieve().body(JsonNode.class);
        return aResultado(p);
    }

    @Override
    public String reembolsar(Pago pago) {
        if (pago.getPagoExternoId() == null) {
            throw new PasarelaException("El pago " + pago.getId() + " no tiene un cobro aprobado en Mercado Pago");
        }
        try {
            JsonNode r = api.post().uri("/v1/payments/{id}/refunds", pago.getPagoExternoId())
                    .contentType(MediaType.APPLICATION_JSON)
                    // La misma clave en cada reintento: Mercado Pago no devuelve dos veces
                    .header("X-Idempotency-Key", "reembolso-" + Pasarela.referencia(pago))
                    .body(Map.of())
                    .retrieve().body(JsonNode.class);
            return r.path("id").asText();
        } catch (RestClientException e) {
            throw new PasarelaException("Mercado Pago no aceptó la devolución: " + resumen(e), e);
        }
    }

    public boolean firmaValida(String cabecera, String requestId, String dataId) {
        if (secretoWebhook == null || secretoWebhook.isBlank()) {
            // Sin clave configurada no se puede verificar; igual se consulta el pago a la API.
            return true;
        }
        return FirmaWebhook.esValida(cabecera, requestId, dataId, secretoWebhook);
    }

    static ResultadoPago aResultado(JsonNode p) {
        String estado = p.path("status").asText();
        Resultado resultado = switch (estado) {
            case "approved" -> Resultado.APROBADO;
            case "rejected", "cancelled" -> Resultado.RECHAZADO;
            case "refunded", "charged_back" -> Resultado.REEMBOLSADO;
            default -> Resultado.PENDIENTE;   // pending, in_process, authorized, in_mediation
        };
        String marca = p.path("payment_method_id").asText("");
        String ultimos = p.path("card").path("last_four_digits").asText("");
        String metodo = ultimos.isBlank() ? marca : (marca + " •••• " + ultimos).trim();
        BigDecimal monto = p.hasNonNull("transaction_amount") ? p.get("transaction_amount").decimalValue() : null;
        return new ResultadoPago(p.path("id").asText(), resultado, detalle(estado, p.path("status_detail").asText("")),
                metodo, monto, p.path("external_reference").asText(null));
    }

    static String detalle(String estado, String detalle) {
        return switch (detalle) {
            case "accredited" -> "Pago aprobado";
            case "cc_rejected_insufficient_amount" -> "Fondos insuficientes";
            case "cc_rejected_bad_filled_security_code" -> "Código de seguridad inválido";
            case "cc_rejected_bad_filled_date" -> "Fecha de vencimiento inválida";
            case "cc_rejected_bad_filled_other", "cc_rejected_bad_filled_card_number" -> "Revisa los datos de la tarjeta";
            case "cc_rejected_call_for_authorize" -> "Debes autorizar el pago con tu banco";
            case "cc_rejected_duplicated_payment" -> "Pago duplicado";
            case "cc_rejected_high_risk" -> "Rechazado por prevención de fraude";
            case "pending_contingency", "pending_review_manual" -> "Pago en revisión";
            default -> switch (estado) {
                case "approved" -> "Pago aprobado";
                case "rejected" -> "Rechazado por la entidad emisora";
                case "cancelled" -> "Pago cancelado";
                case "refunded" -> "Pago devuelto";
                default -> "Pago en proceso";
            };
        };
    }

    static boolean esDireccionPublica(String url) {
        String u = url.toLowerCase();
        return !(u.contains("://localhost") || u.contains("://127.") || u.contains("://0.0.0.0"));
    }

    private static String resumen(RestClientException e) {
        if (e instanceof RestClientResponseException r) {
            String cuerpo = r.getResponseBodyAsString();
            log.warn("Mercado Pago respondió {}: {}", r.getStatusCode().value(), cuerpo);
            return "HTTP " + r.getStatusCode().value();
        }
        return e.getClass().getSimpleName();
    }
}
