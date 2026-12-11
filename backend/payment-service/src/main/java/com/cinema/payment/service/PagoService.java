package com.cinema.payment.service;

import com.cinema.common.security.SecurityUtils;
import com.cinema.common.security.UsuarioToken;
import com.cinema.common.web.Errores;
import com.cinema.payment.client.SaleClient;
import com.cinema.payment.client.SnackClient;
import com.cinema.payment.client.TicketClient;
import com.cinema.payment.kafka.AuditEventPublisher;
import com.cinema.payment.model.Pago;
import com.cinema.payment.pasarela.Pasarela;
import com.cinema.payment.pasarela.Pasarela.Concepto;
import com.cinema.payment.pasarela.Pasarela.ResultadoPago;
import com.cinema.payment.pasarela.PasarelaMercadoPago;
import com.cinema.payment.pasarela.PasarelaSimulada;
import com.cinema.payment.repository.PagoRepository;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.cinema.payment.model.EstadoPago.*;

/**
 * Cobros en línea. Una compra web pasa por aquí: el cliente reserva sus asientos (y su pedido de
 * dulcería), se abre el pago en la pasarela y, cuando la pasarela lo aprueba, se emite la venta en
 * sale-service. El resultado llega por tres vías (webhook, retorno del cliente y una revisión
 * periódica); {@link PagoRepository#tomarParaEmitir} garantiza que solo una emita la venta.
 * Si la venta no se puede emitir (por ejemplo, la reserva venció mientras el cliente pagaba),
 * el dinero se devuelve automáticamente.
 */
@Service
public class PagoService {

    private static final Logger log = LoggerFactory.getLogger(PagoService.class);
    /** Entre consultas a la pasarela por un mismo pago, para no consultarla en cada refresco de la web. */
    private static final Duration PAUSA_CONSULTA = Duration.ofSeconds(4);

    private final PagoRepository pagos;
    private final TicketClient tickets;
    private final SnackClient snacks;
    private final SaleClient ventas;
    private final Pasarela pasarela;
    private final AuditEventPublisher auditoria;
    private final int minutosParaPagar;
    Clock reloj;

    public PagoService(PagoRepository pagos, TicketClient tickets, SnackClient snacks, SaleClient ventas,
                       Pasarela pasarela, AuditEventPublisher auditoria, Clock reloj,
                       @Value("${pagos.minutos-para-pagar:12}") int minutosParaPagar) {
        this.pagos = pagos;
        this.tickets = tickets;
        this.snacks = snacks;
        this.ventas = ventas;
        this.pasarela = pasarela;
        this.auditoria = auditoria;
        this.reloj = reloj;
        this.minutosParaPagar = minutosParaPagar;
    }

    public String proveedor() {
        return pasarela.codigo();
    }

    // ─── Cliente ─────────────────────────────────────────────────

    /**
     * Abre el pago de lo que el cliente reservó. El monto lo calcula el servidor con los precios de
     * los boletos y del pedido; si ya hay un pago pendiente por lo mismo, se reutiliza.
     */
    public Pago iniciar(List<Integer> ticketIds, Integer snackOrderId) {
        UsuarioToken u = SecurityUtils.usuarioActual();
        if (u.id() == null) {
            throw new Errores.ReglaNegocio("Sesión desactualizada: vuelve a iniciar sesión");
        }
        List<Integer> boletos = ticketIds == null ? List.of() : List.copyOf(ticketIds);
        if (boletos.isEmpty() && snackOrderId == null) {
            throw new Errores.ReglaNegocio("No hay nada que pagar");
        }
        if (new HashSet<>(boletos).size() != boletos.size()) {
            throw new Errores.ReglaNegocio("Hay boletos repetidos");
        }

        List<Concepto> conceptos = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Integer id : boletos) {
            Map<String, Object> t = tickets.getTicket(id);
            if (!"RESERVED".equals(t.get("status"))) {
                throw new Errores.Conflicto("El boleto " + id + " ya no está reservado; vuelve a elegir tu asiento");
            }
            if (!Objects.equals(entero(t.get("userId")), u.id())) {
                throw new Errores.ReglaNegocio("El boleto " + id + " no es tuyo");
            }
            BigDecimal precio = new BigDecimal(String.valueOf(t.get("price")));
            conceptos.add(new Concepto("boleto-" + id,
                    "Entrada " + t.get("movieTitle") + ", asiento " + t.get("seat"), 1, precio));
            total = total.add(precio);
        }
        if (snackOrderId != null) {
            Map<String, Object> o = snacks.getSnackOrder(snackOrderId);
            if (!"PENDING".equals(o.get("status"))) {
                throw new Errores.Conflicto("El pedido de dulcería ya fue pagado o cancelado");
            }
            if (!Objects.equals(entero(o.get("userId")), u.id())) {
                throw new Errores.ReglaNegocio("El pedido de dulcería no es tuyo");
            }
            BigDecimal monto = new BigDecimal(String.valueOf(o.get("total")));
            List<Concepto> productos = productosDelPedido(snackOrderId, o.get("items"));
            BigDecimal suma = productos.stream().map(c -> c.precioUnitario().multiply(BigDecimal.valueOf(c.cantidad())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            // El detalle por producto solo se usa si cuadra con el total del pedido
            conceptos.addAll(!productos.isEmpty() && suma.compareTo(monto) == 0 ? productos
                    : List.of(new Concepto("pedido-" + snackOrderId, "Dulcería (pedido " + snackOrderId + ")", 1, monto)));
            total = total.add(monto);
        }

        Set<Integer> pedidos = new HashSet<>(boletos);
        for (Pago enCurso : pagos.findByUserIdAndEstado(u.id(), PENDIENTE)) {
            boolean mismos = new HashSet<>(enCurso.getTicketIds()).equals(pedidos)
                    && Objects.equals(enCurso.getSnackOrderId(), snackOrderId);
            if (mismos && !vencido(enCurso) && enCurso.getMonto().compareTo(total) == 0) {
                return enCurso;   // p. ej. el cliente recargó la página: se retoma el mismo pago
            }
            boolean comparte = enCurso.getTicketIds().stream().anyMatch(pedidos::contains)
                    || (snackOrderId != null && snackOrderId.equals(enCurso.getSnackOrderId()));
            if (comparte) {
                throw new Errores.Conflicto("Ya tienes un pago en curso con esos boletos");
            }
        }

        Pago pago = new Pago();
        pago.setUserId(u.id());
        pago.setUsername(u.username());
        pago.setTicketIds(new ArrayList<>(boletos));
        pago.setSnackOrderId(snackOrderId);
        pago.setMonto(total);
        pago.setDescripcion(descripcion(boletos.size(), snackOrderId != null));
        pago.setConceptosTexto(String.join("\n", conceptos.stream()
                .map(c -> c.titulo().replace('\t', ' ').replace('\n', ' ') + "\t" + c.cantidad() + "\t" + c.precioUnitario().toPlainString())
                .toList()));
        pago.setProveedor(pasarela.codigo());
        pago.setEstado(PENDIENTE);
        pago.setCreadoEn(ahora());
        pago.setVenceEn(ahora().plusMinutes(minutosParaPagar));
        pago = pagos.save(pago);

        try {
            Pasarela.Checkout checkout = pasarela.crear(pago, conceptos);
            pago.setPreferenciaId(checkout.referencia());
            pago.setUrlPago(checkout.url());
        } catch (RuntimeException e) {
            log.error("No se pudo abrir el pago {} en {}", pago.getId(), pasarela.nombre(), e);
            pago.setEstado(CANCELADO);
            pago.setDetalle("No se pudo abrir la pasarela");
            pagos.save(pago);
            throw new Errores.Conflicto("No se pudo conectar con " + pasarela.nombre() + ". Intenta de nuevo en unos minutos.");
        }
        pago = pagos.save(pago);
        auditoria.publicar("Pago", String.valueOf(pago.getId()), "CREATE", u.username(),
                "Pago iniciado con " + pasarela.nombre() + " - " + pago.getDescripcion() + " - S/" + total);
        return pago;
    }

    /** Estado del pago para la web; si sigue pendiente, pregunta a la pasarela (como mucho cada pocos segundos). */
    public Pago consultar(Integer id, String pagoExternoId) {
        Pago pago = propio(id);
        if (PENDIENTE.equals(pago.getEstado())) {
            boolean toca = pagoExternoId != null || pago.getUltimaConsulta() == null
                    || pago.getUltimaConsulta().plus(PAUSA_CONSULTA).isBefore(ahora());
            if (toca) {
                pago = conciliar(pago, pagoExternoId);
            }
            if (PENDIENTE.equals(pago.getEstado()) && vencido(pago)) {
                pago = expirar(pago);
            }
        }
        return pago;
    }

    /** Cobro con la pasarela de prueba (solo cuando es la pasarela activa). */
    public Pago pagarConPasarelaDePrueba(Integer id, String titular, String ultimos4, String marca) {
        if (!(pasarela instanceof PasarelaSimulada simulada)) {
            throw new Errores.ReglaNegocio("La pasarela de prueba no está activa");
        }
        Pago pago = propio(id);
        if (!PENDIENTE.equals(pago.getEstado())) {
            throw new Errores.Conflicto("Este pago ya no está pendiente");
        }
        if (vencido(pago)) {
            expirar(pago);
            throw new Errores.Conflicto("Se acabó el tiempo para pagar; vuelve a elegir tus asientos");
        }
        return aplicar(pago, simulada.cobrar(pago, titular, ultimos4, marca));
    }

    /** El cliente desiste antes de pagar: se liberan sus asientos y su pedido. */
    public Pago cancelar(Integer id) {
        Pago pago = propio(id);
        if (!PENDIENTE.equals(pago.getEstado())) {
            throw new Errores.Conflicto("Este pago ya no se puede cancelar");
        }
        pago.setEstado(CANCELADO);
        pago.setDetalle("Cancelado por el cliente");
        pago = pagos.save(pago);
        liberarReservas(pago);
        auditoria.publicar("Pago", String.valueOf(id), "UPDATE", SecurityUtils.nombreActual(), "Pago cancelado por el cliente");
        return pago;
    }

    // ─── Notificaciones de la pasarela ──────────────────────────

    /** Webhook de Mercado Pago. Devuelve false si la firma no es válida. */
    public boolean notificacionMercadoPago(String tipo, String dataId, String firma, String requestId) {
        if (!(pasarela instanceof PasarelaMercadoPago mp)) {
            return true;   // otra pasarela activa: se ignora sin error para que Mercado Pago no reintente
        }
        if (dataId == null || dataId.isBlank() || (tipo != null && !tipo.equals("payment"))) {
            return true;
        }
        if (!mp.firmaValida(firma, requestId, dataId)) {
            log.warn("Notificación de Mercado Pago con firma inválida (data.id={})", dataId);
            return false;
        }
        ResultadoPago r = mp.consultarPorId(dataId);
        Integer pagoId = Pasarela.idDesdeReferencia(r.referenciaExterna());
        if (pagoId == null) {
            log.info("Notificación de un pago ajeno al cine: {}", r.referenciaExterna());
            return true;
        }
        pagos.findById(pagoId).ifPresentOrElse(p -> aplicar(p, r),
                () -> log.warn("Notificación para el pago {} que no existe", pagoId));
        return true;
    }

    // ─── Devoluciones ────────────────────────────────────────────

    /** Llega por Kafka cuando se anula una venta pagada en línea. */
    public void reembolsarPorAnulacion(Integer pagoId, Integer saleId, String motivo) {
        Pago pago = pagos.findById(pagoId).orElse(null);
        if (pago == null) {
            log.warn("Venta {} anulada con un pago {} que no existe", saleId, pagoId);
            return;
        }
        if (REEMBOLSADO.equals(pago.getEstado())) {
            return;   // aviso repetido
        }
        if (!APROBADO.equals(pago.getEstado()) && !REEMBOLSO_PENDIENTE.equals(pago.getEstado())) {
            log.warn("Venta {} anulada con el pago {} en estado {}: no se devuelve", saleId, pagoId, pago.getEstado());
            return;
        }
        devolver(pago, motivo);
    }

    // ─── Panel y tarea periódica ─────────────────────────────────

    public List<Pago> listar() {
        return pagos.findAllByOrderByCreadoEnDesc();
    }

    /** Soporte fuerza el siguiente paso de un pago atascado. */
    public Pago reintentar(Integer id) {
        Pago pago = obtener(id);
        return switch (pago.getEstado()) {
            case PENDIENTE -> conciliar(pago, null);
            case PROCESANDO -> emitirVenta(pago);
            case REEMBOLSO_PENDIENTE -> devolver(pago, pago.getMotivoReembolso());
            default -> throw new Errores.Conflicto("No hay nada que reintentar en un pago " + pago.getEstado());
        };
    }

    /**
     * Revisión periódica: concilia los pendientes con la pasarela (cubre webhooks perdidos y el
     * desarrollo local, donde Mercado Pago no puede avisar), vence los que pasaron el plazo, emite
     * ventas de pagos aprobados que quedaron a medias y reintenta devoluciones pendientes.
     */
    public void revisar() {
        for (Pago p : pagos.findByEstado(PENDIENTE)) {
            seguro(p, () -> {
                Pago actual = p;
                if (!(pasarela instanceof PasarelaSimulada)) {
                    actual = conciliar(actual, null);
                }
                if (PENDIENTE.equals(actual.getEstado()) && vencido(actual)) {
                    expirar(actual);
                }
            });
        }
        for (Pago p : pagos.findByEstado(PROCESANDO)) {
            if (p.getActualizadoEn().plusSeconds(15).isBefore(ahora())) {
                seguro(p, () -> emitirVenta(p));
            }
        }
        for (Pago p : pagos.findByEstado(REEMBOLSO_PENDIENTE)) {
            seguro(p, () -> devolver(p, p.getMotivoReembolso()));
        }
    }

    // ─── Núcleo ──────────────────────────────────────────────────

    Pago conciliar(Pago pago, String pagoExternoId) {
        pago.setUltimaConsulta(ahora());
        pago = pagos.save(pago);
        try {
            var resultado = pasarela.consultar(pago, pagoExternoId);
            if (resultado.isPresent()) {
                return aplicar(pago, resultado.get());
            }
        } catch (RuntimeException e) {
            log.warn("No se pudo consultar el pago {} en {}: {}", pago.getId(), pasarela.nombre(), e.getMessage());
        }
        return pago;
    }

    Pago aplicar(Pago pago, ResultadoPago r) {
        return switch (r.resultado()) {
            case APROBADO -> confirmar(pago, r);
            case RECHAZADO -> {
                if (PENDIENTE.equals(pago.getEstado()) && !Objects.equals(r.pagoExternoId(), pago.getUltimoRechazoId())) {
                    pago.setIntentosRechazados(pago.getIntentosRechazados() + 1);
                    pago.setUltimoRechazoId(r.pagoExternoId());
                    pago.setMetodo(r.metodo());
                    pago.setDetalle(r.detalle());
                    pago = pagos.save(pago);
                    auditoria.publicar("Pago", String.valueOf(pago.getId()), "UPDATE", pago.getUsername(),
                            "Intento rechazado (" + r.detalle() + ") con " + r.metodo());
                }
                yield pago;
            }
            case PENDIENTE -> {
                if (PENDIENTE.equals(pago.getEstado()) && !Objects.equals(pago.getDetalle(), r.detalle())) {
                    pago.setDetalle(r.detalle());
                    pago = pagos.save(pago);
                }
                yield pago;
            }
            case REEMBOLSADO -> {
                // Devuelto desde el panel de la pasarela: se refleja, pero la venta la anula una persona
                if (APROBADO.equals(pago.getEstado())) {
                    pago.setEstado(REEMBOLSADO);
                    pago.setReembolsadoEn(ahora());
                    pago.setDetalle("Devuelto desde " + pasarela.nombre() + "; revisar la venta " + pago.getSaleId());
                    pago = pagos.save(pago);
                }
                yield pago;
            }
        };
    }

    private Pago confirmar(Pago pago, ResultadoPago r) {
        int tomado = pagos.tomarParaEmitir(pago.getId(), r.pagoExternoId(), r.metodo(), ahora());
        Pago actual = obtener(pago.getId());
        if (tomado == 0) {
            return actual;   // otra vía ya lo está procesando o ya terminó
        }
        auditoria.publicar("Pago", String.valueOf(actual.getId()), "UPDATE", actual.getUsername(),
                "Pago aprobado por " + pasarela.nombre() + " (" + r.pagoExternoId() + ", " + r.metodo() + ")");
        if (r.monto() != null && r.monto().compareTo(actual.getMonto()) != 0) {
            return devolver(actual, "La pasarela cobró S/ " + r.monto() + " en vez de S/ " + actual.getMonto());
        }
        return emitirVenta(actual);
    }

    Pago emitirVenta(Pago pago) {
        try {
            Map<String, Object> venta = ventas.registrarVentaWeb(new SaleClient.VentaWeb(
                    pago.getUserId(), pago.getUsername(), pago.getTicketIds(), pago.getSnackOrderId(),
                    pago.getId(), pago.getMonto(), pasarela.nombre()));
            pago.setSaleId(entero(venta.get("id")));
            pago.setEstado(APROBADO);
            pago.setDetalle("Pago aprobado");
            return pagos.save(pago);
        } catch (FeignException e) {
            if (e.status() >= 400 && e.status() < 500) {
                // La compra ya no se puede emitir (reserva vencida, asiento tomado, precio distinto…)
                return devolver(pago, "No se pudo emitir la compra: " + mensaje(e));
            }
            return esperarVenta(pago, e);
        } catch (RuntimeException e) {
            return esperarVenta(pago, e);
        }
    }

    /** sale-service no respondió: el pago queda PROCESANDO y la tarea periódica vuelve a intentar. */
    private Pago esperarVenta(Pago pago, RuntimeException e) {
        log.warn("Pago {} aprobado, pero la venta no se pudo emitir todavía: {}", pago.getId(), e.getMessage());
        pago.setDetalle("Pago aprobado; emitiendo tus boletos");
        return pagos.save(pago);
    }

    Pago devolver(Pago pago, String motivo) {
        pago.setMotivoReembolso(recortar(motivo));
        try {
            pago.setReembolsoId(pasarela.reembolsar(pago));
            pago.setEstado(REEMBOLSADO);
            pago.setReembolsadoEn(ahora());
            pago.setDetalle("Dinero devuelto");
        } catch (RuntimeException e) {
            log.error("No se pudo devolver el pago {}: {}", pago.getId(), e.getMessage());
            pago.setEstado(REEMBOLSO_PENDIENTE);
            pago.setDetalle("Devolución en curso");
        }
        pago = pagos.save(pago);
        if (pago.getSaleId() == null) {
            liberarReservas(pago);
        }
        auditoria.publicar("Pago", String.valueOf(pago.getId()), "UPDATE", "sistema",
                (REEMBOLSADO.equals(pago.getEstado()) ? "Devolución de S/" : "Devolución pendiente de S/")
                        + pago.getMonto() + " - " + pago.getMotivoReembolso());
        return pago;
    }

    private Pago expirar(Pago pago) {
        pago.setEstado(EXPIRADO);
        pago.setDetalle("Venció sin un pago aprobado");
        pago = pagos.save(pago);
        liberarReservas(pago);
        auditoria.publicar("Pago", String.valueOf(pago.getId()), "UPDATE", "sistema", "Pago vencido; se liberan las reservas");
        return pago;
    }

    /** Libera lo que siga reservado (best effort: ticket-service también vence las reservas solo). */
    private void liberarReservas(Pago pago) {
        for (Integer id : pago.getTicketIds()) {
            try {
                if ("RESERVED".equals(tickets.getTicket(id).get("status"))) {
                    tickets.cancel(id);
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo liberar el boleto {} del pago {}: {}", id, pago.getId(), e.getMessage());
            }
        }
        if (pago.getSnackOrderId() != null) {
            try {
                if ("PENDING".equals(snacks.getSnackOrder(pago.getSnackOrderId()).get("status"))) {
                    snacks.cancelSnackOrder(pago.getSnackOrderId());
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo liberar el pedido {} del pago {}: {}", pago.getSnackOrderId(), pago.getId(), e.getMessage());
            }
        }
    }

    // ─── Utilidades ──────────────────────────────────────────────

    public Pago obtener(Integer id) {
        return pagos.findById(id).orElseThrow(() -> new Errores.NoEncontrado("Pago no encontrado: " + id));
    }

    private Pago propio(Integer id) {
        Pago pago = obtener(id);
        SecurityUtils.verificarPropietario(pago.getUserId());
        return pago;
    }

    private boolean vencido(Pago pago) {
        return pago.getVenceEn().isBefore(ahora());
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }

    private void seguro(Pago p, Runnable paso) {
        try {
            paso.run();
        } catch (RuntimeException e) {
            log.error("Revisión del pago {} falló: {}", p.getId(), e.getMessage());
        }
    }

    private static List<Concepto> productosDelPedido(Integer pedidoId, Object items) {
        List<Concepto> productos = new ArrayList<>();
        if (items instanceof List<?> lista) {
            for (Object o : lista) {
                if (o instanceof Map<?, ?> item && item.get("productName") != null && item.get("unitPrice") != null) {
                    Integer cantidad = entero(item.get("quantity"));
                    productos.add(new Concepto("pedido-" + pedidoId + "-" + item.get("id"), String.valueOf(item.get("productName")),
                            cantidad == null ? 1 : cantidad, new BigDecimal(String.valueOf(item.get("unitPrice")))));
                }
            }
        }
        return productos;
    }

    static String descripcion(int boletos, boolean dulceria) {
        String entradas = boletos == 0 ? "" : boletos == 1 ? "1 entrada" : boletos + " entradas";
        if (!dulceria) return entradas;
        return entradas.isEmpty() ? "Pedido de dulcería" : entradas + " y dulcería";
    }

    private static String mensaje(FeignException e) {
        String cuerpo = e.contentUTF8();
        if (cuerpo != null) {
            int i = cuerpo.indexOf("\"error\":\"");
            if (i >= 0) {
                int fin = cuerpo.indexOf('"', i + 9);
                if (fin > i) return cuerpo.substring(i + 9, fin);
            }
        }
        return "HTTP " + e.status();
    }

    private static String recortar(String texto) {
        if (texto == null) return null;
        return texto.length() <= 200 ? texto : texto.substring(0, 197) + "...";
    }

    private static Integer entero(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.intValue();
        return Integer.valueOf(v.toString());
    }
}
