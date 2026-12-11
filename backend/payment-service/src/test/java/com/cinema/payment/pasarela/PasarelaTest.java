package com.cinema.payment.pasarela;

import com.cinema.payment.model.Pago;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PasarelaTest {

    @Test
    void laFirmaDelWebhookSeVerificaConLaClaveSecreta() {
        String secreto = "clave-del-webhook";
        String v1 = FirmaWebhook.hmac("id:123456;request-id:abc-1;ts:1704908010;", secreto);
        String cabecera = "ts=1704908010,v1=" + v1;

        assertTrue(FirmaWebhook.esValida(cabecera, "abc-1", "123456", secreto));
        assertFalse(FirmaWebhook.esValida(cabecera, "abc-1", "999999", secreto));
        assertFalse(FirmaWebhook.esValida(cabecera, "abc-1", "123456", "otra-clave"));
        assertFalse(FirmaWebhook.esValida(null, "abc-1", "123456", secreto));
    }

    @Test
    void traduceLaRespuestaDeMercadoPago() throws Exception {
        var json = new ObjectMapper().readTree("""
                {"id": 1319, "status": "rejected", "status_detail": "cc_rejected_insufficient_amount",
                 "external_reference": "CINE-40", "transaction_amount": 32.5,
                 "payment_method_id": "visa", "card": {"last_four_digits": "6176"}}""");

        Pasarela.ResultadoPago r = PasarelaMercadoPago.aResultado(json);

        assertEquals(Pasarela.Resultado.RECHAZADO, r.resultado());
        assertEquals("Fondos insuficientes", r.detalle());
        assertEquals("visa •••• 6176", r.metodo());
        assertEquals(0, new BigDecimal("32.50").compareTo(r.monto()));
        assertEquals(40, Pasarela.idDesdeReferencia(r.referenciaExterna()));
    }

    @Test
    void mercadoPagoNoAceptaLocalhostParaVolver() {
        assertFalse(PasarelaMercadoPago.esDireccionPublica("http://localhost:4201"));
        assertFalse(PasarelaMercadoPago.esDireccionPublica("http://127.0.0.1:4201"));
        assertTrue(PasarelaMercadoPago.esDireccionPublica("https://cine.ejemplo.pe"));
    }

    @Test
    void laPasarelaDePruebaDecidePorElTitularComoElSandbox() {
        Pago p = new Pago();
        p.setId(40);
        p.setMonto(new BigDecimal("18.50"));
        PasarelaSimulada s = new PasarelaSimulada();

        assertEquals(Pasarela.Resultado.APROBADO, s.cobrar(p, "APRO", "6176", "visa").resultado());
        assertEquals("Fondos insuficientes", s.cobrar(p, "fund", "6176", "visa").detalle());
        assertEquals("visa •••• 6176", s.cobrar(p, "APRO", "6176", "Visa").metodo());
    }
}
