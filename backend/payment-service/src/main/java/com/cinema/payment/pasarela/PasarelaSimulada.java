package com.cinema.payment.pasarela;

import com.cinema.payment.model.Pago;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Pasarela de prueba: imita el comportamiento de Mercado Pago sin salir del sistema, para usar el
 * proyecto sin cuentas externas y para las pruebas automáticas. Como en el sandbox de Mercado Pago,
 * el nombre del titular decide el resultado: APRO aprueba; FUND, SECU, EXPI, CALL y OTHE rechazan.
 * El formulario solo envía el titular y los últimos 4 dígitos: el número completo nunca llega al backend.
 */
@Component
@ConditionalOnProperty(name = "pagos.proveedor", havingValue = "simulado", matchIfMissing = true)
public class PasarelaSimulada implements Pasarela {

    private final SecureRandom azar = new SecureRandom();

    @Override
    public String codigo() {
        return "SIMULADO";
    }

    @Override
    public String nombre() {
        return "Pasarela de prueba";
    }

    @Override
    public Checkout crear(Pago pago, List<Concepto> conceptos) {
        return new Checkout(Pasarela.referencia(pago), null);
    }

    /** El resultado ya se conoce al cobrar: no hay nada que consultar después. */
    @Override
    public Optional<ResultadoPago> consultar(Pago pago, String pagoExternoId) {
        return Optional.empty();
    }

    @Override
    public String reembolsar(Pago pago) {
        return "SIM-R-" + pago.getId();
    }

    public ResultadoPago cobrar(Pago pago, String titular, String ultimos4, String marca) {
        String clave = titular == null ? "" : titular.trim().toUpperCase(Locale.ROOT);
        String digitos = ultimos4 == null ? "" : ultimos4.replaceAll("\\D", "");
        if (digitos.length() != 4) {
            throw new com.cinema.common.web.Errores.ReglaNegocio("Ingresa los datos de la tarjeta");
        }
        String metodo = (marca == null || marca.isBlank() ? "tarjeta" : marca.toLowerCase(Locale.ROOT)) + " •••• " + digitos;
        String id = "SIM-" + (1_000_000_000L + Math.floorMod(azar.nextLong(), 8_999_999_999L));
        String rechazo = switch (clave) {
            case "FUND" -> "Fondos insuficientes";
            case "SECU" -> "Código de seguridad inválido";
            case "EXPI" -> "Fecha de vencimiento inválida";
            case "CALL" -> "Debes autorizar el pago con tu banco";
            case "OTHE" -> "Rechazado por la entidad emisora";
            default -> null;
        };
        return rechazo == null
                ? new ResultadoPago(id, Resultado.APROBADO, "Pago aprobado", metodo, pago.getMonto(), Pasarela.referencia(pago))
                : new ResultadoPago(id, Resultado.RECHAZADO, rechazo, metodo, pago.getMonto(), Pasarela.referencia(pago));
    }
}
