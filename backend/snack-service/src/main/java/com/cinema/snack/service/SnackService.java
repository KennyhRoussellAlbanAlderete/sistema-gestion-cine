package com.cinema.snack.service;

import com.cinema.common.security.SecurityUtils;
import com.cinema.common.security.UsuarioToken;
import com.cinema.common.web.Errores;
import com.cinema.snack.kafka.AuditEventPublisher;
import com.cinema.snack.model.SnackOrder;
import com.cinema.snack.model.SnackOrderItem;
import com.cinema.snack.model.SnackProduct;
import com.cinema.snack.repository.SnackOrderRepository;
import com.cinema.snack.repository.SnackProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Dulcería. Estados del pedido: PENDING (stock apartado, sin pagar) → CONFIRMED (pagado,
 * lo confirma sale-service) o CANCELLED (devuelve el stock). Los pedidos PENDING que no
 * se pagan a tiempo se cancelan automáticamente.
 */
@Service
public class SnackService {

    public static final String PENDING = "PENDING";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String CANCELLED = "CANCELLED";
    static final int MAX_UNIDADES_POR_ITEM = 20;

    /** Línea del pedido tal como llega del frontend: {productId, quantity}. */
    public record ItemPedido(Integer productId, Integer quantity) {
    }

    private final SnackProductRepository productRepository;
    private final SnackOrderRepository orderRepository;
    private final AuditEventPublisher auditEventPublisher;

    public SnackService(SnackProductRepository productRepository, SnackOrderRepository orderRepository,
                        AuditEventPublisher auditEventPublisher) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.auditEventPublisher = auditEventPublisher;
    }

    // ─── Productos ──────────────────────────────────────────

    public List<SnackProduct> getAllProducts() {
        return productRepository.findAll();
    }

    public SnackProduct getProductById(Integer id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new Errores.NoEncontrado("Producto no encontrado: " + id));
    }

    public List<SnackProduct> getActiveProducts() {
        return productRepository.findByStatus("ACTIVE");
    }

    public List<SnackProduct> getProductsByCategory(String category) {
        return productRepository.findByStatusAndCategory("ACTIVE", category);
    }

    public SnackProduct createProduct(SnackProduct product) {
        product.setId(null);
        SnackProduct saved = productRepository.save(product);
        auditEventPublisher.publicar("SnackProduct", String.valueOf(saved.getId()),
                "CREATE", SecurityUtils.nombreActual(), "Producto creado: " + saved.getName());
        return saved;
    }

    public SnackProduct updateProduct(Integer id, SnackProduct data) {
        SnackProduct product = getProductById(id);
        product.setName(data.getName());
        product.setDescription(data.getDescription());
        product.setPrice(data.getPrice());
        product.setStock(data.getStock());
        product.setCategory(data.getCategory());
        product.setStatus(data.getStatus());
        product.setImageUrl(data.getImageUrl());
        SnackProduct saved = productRepository.save(product);
        auditEventPublisher.publicar("SnackProduct", String.valueOf(saved.getId()),
                "UPDATE", SecurityUtils.nombreActual(), "Producto actualizado: " + saved.getName());
        return saved;
    }

    public void deleteProduct(Integer id) {
        SnackProduct product = getProductById(id);
        productRepository.delete(product);
        auditEventPublisher.publicar("SnackProduct", String.valueOf(id),
                "DELETE", SecurityUtils.nombreActual(), "Producto eliminado: " + product.getName());
    }

    // ─── Pedidos ────────────────────────────────────────────

    public List<SnackOrder> getAllOrders() {
        return orderRepository.findAll();
    }

    public SnackOrder getOrderById(Integer id) {
        SnackOrder order = buscarPedido(id);
        SecurityUtils.verificarPropietario(order.getUserId());
        return order;
    }

    public List<SnackOrder> getOrdersByUser(Integer userId) {
        SecurityUtils.verificarPropietario(userId);
        return orderRepository.findByUserId(userId);
    }

    /**
     * Crea el pedido apartando el stock. Es transaccional: si un producto no tiene stock,
     * no queda descontado ningún otro producto del mismo pedido.
     */
    @Transactional
    public SnackOrder createOrder(Integer userIdSolicitado, String usernameSolicitado, List<ItemPedido> itemsData) {
        UsuarioToken actual = SecurityUtils.usuarioActual();
        Integer userId;
        String username;
        if (SecurityUtils.esPersonal()) {
            if (userIdSolicitado == null || usernameSolicitado == null || usernameSolicitado.isBlank()) {
                throw new Errores.ReglaNegocio("Indique el cliente del pedido");
            }
            userId = userIdSolicitado;
            username = usernameSolicitado;
        } else {
            if (actual.id() == null) {
                throw new Errores.ReglaNegocio("Sesión desactualizada: vuelva a iniciar sesión");
            }
            userId = actual.id();
            username = actual.username();
        }
        if (itemsData == null || itemsData.isEmpty()) {
            throw new Errores.ReglaNegocio("El pedido debe tener al menos un producto");
        }

        SnackOrder order = new SnackOrder();
        order.setUserId(userId);
        order.setUsername(username);
        order.setStatus(PENDING);

        List<SnackOrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (ItemPedido itemData : itemsData) {
            if (itemData == null || itemData.productId() == null || itemData.quantity() == null) {
                throw new Errores.ReglaNegocio("Cada producto debe indicar productId y quantity");
            }
            int cantidad = itemData.quantity();
            if (cantidad < 1 || cantidad > MAX_UNIDADES_POR_ITEM) {
                throw new Errores.ReglaNegocio("La cantidad debe estar entre 1 y " + MAX_UNIDADES_POR_ITEM);
            }
            SnackProduct product = getProductById(itemData.productId());
            if (!"ACTIVE".equals(product.getStatus())) {
                throw new Errores.ReglaNegocio("El producto " + product.getName() + " no está disponible");
            }
            if (productRepository.descontarStock(product.getId(), cantidad) == 0) {
                throw new Errores.Conflicto("Stock insuficiente para: " + product.getName());
            }

            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(cantidad));
            SnackOrderItem item = new SnackOrderItem();
            item.setSnackOrder(order);
            item.setSnackProductId(product.getId());
            item.setProductName(product.getName());
            item.setQuantity(cantidad);
            item.setUnitPrice(product.getPrice());
            item.setSubtotal(subtotal);
            items.add(item);
            total = total.add(subtotal);
        }
        order.setItems(items);
        order.setTotal(total);
        SnackOrder saved = orderRepository.save(order);

        auditEventPublisher.publicar("SnackOrder", String.valueOf(saved.getId()), "CREATE", actual.username(),
                "Orden creada para " + username + " - total S/" + saved.getTotal());
        return saved;
    }

    /** PENDING → CONFIRMED. Lo invoca sale-service al registrar la venta. */
    @Transactional
    public SnackOrder confirmOrder(Integer id) {
        SnackOrder order = buscarPedido(id);
        if (CONFIRMED.equals(order.getStatus())) {
            return order;
        }
        if (!PENDING.equals(order.getStatus())) {
            throw new Errores.Conflicto("La orden " + id + " no está pendiente (estado " + order.getStatus() + ")");
        }
        order.setStatus(CONFIRMED);
        SnackOrder saved = orderRepository.save(order);
        auditEventPublisher.publicar("SnackOrder", String.valueOf(saved.getId()), "UPDATE",
                SecurityUtils.nombreActual(), "Orden confirmada (consolidada como venta)");
        return saved;
    }

    /**
     * Cancela el pedido y devuelve el stock, tanto si estaba pendiente como confirmado.
     * Un cliente solo puede cancelar sus pedidos pendientes; los pagados se anulan en caja.
     */
    @Transactional
    public SnackOrder cancelOrder(Integer id) {
        SnackOrder order = buscarPedido(id);
        SecurityUtils.verificarPropietario(order.getUserId());
        if (CANCELLED.equals(order.getStatus())) {
            throw new Errores.Conflicto("La orden ya está cancelada");
        }
        // Igual que los boletos: un pedido pagado se anula anulando su venta.
        if (CONFIRMED.equals(order.getStatus()) && !SecurityUtils.esInterno()) {
            throw new Errores.Conflicto(SecurityUtils.esPersonal()
                    ? "El pedido está pagado: anula la venta desde Ventas"
                    : "Los pedidos pagados solo se anulan en caja");
        }
        return cancelar(order, SecurityUtils.nombreActual());
    }

    /** Cancela los pedidos pendientes que no se pagaron dentro del plazo. */
    @Transactional
    public int expirarPendientes(int minutos) {
        List<SnackOrder> vencidos = orderRepository.findByStatusAndCreatedAtBefore(PENDING,
                LocalDateTime.now().minusMinutes(minutos));
        vencidos.forEach(o -> cancelar(o, "sistema"));
        return vencidos.size();
    }

    private SnackOrder cancelar(SnackOrder order, String usuario) {
        for (SnackOrderItem item : order.getItems()) {
            productRepository.devolverStock(item.getSnackProductId(), item.getQuantity());
        }
        order.setStatus(CANCELLED);
        SnackOrder saved = orderRepository.save(order);
        auditEventPublisher.publicar("SnackOrder", String.valueOf(saved.getId()), "UPDATE", usuario,
                "Orden cancelada, stock devuelto");
        return saved;
    }

    private SnackOrder buscarPedido(Integer id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new Errores.NoEncontrado("Orden no encontrada: " + id));
    }
}
