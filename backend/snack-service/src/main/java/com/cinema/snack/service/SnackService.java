package com.cinema.snack.service;

import com.cinema.snack.kafka.AuditEventPublisher;
import com.cinema.snack.model.*;
import com.cinema.snack.repository.*;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class SnackService {

    @Autowired
    private SnackProductRepository productRepository;

    @Autowired
    private SnackOrderRepository orderRepository;

    @Autowired
    private AuditEventPublisher auditEventPublisher;

    private String currentUsername() {
        try {
            Object principal = SecurityContextHolder.getContext()
                    .getAuthentication().getPrincipal();
            return principal != null ? principal.toString() : "sistema";
        } catch (Exception e) {
            return "sistema";
        }
    }

    // ─── PRODUCTOS ───────────────────────────────────────────

    public List<SnackProduct> getAllProducts() {
        return productRepository.findAll();
    }

    public SnackProduct getProductById(Integer id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Producto no encontrado: " + id));
    }

    public List<SnackProduct> getActiveProducts() {
        return productRepository.findByStatus("ACTIVE");
    }

    public List<SnackProduct> getProductsByCategory(String category) {
        return productRepository.findByStatusAndCategory("ACTIVE", category);
    }

    public SnackProduct createProduct(SnackProduct product) {
        SnackProduct saved = productRepository.save(product);
        auditEventPublisher.publicar("SnackProduct", String.valueOf(saved.getId()),
                "CREATE", currentUsername(), "Producto creado: " + saved.getName());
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
                "UPDATE", currentUsername(), "Producto actualizado: " + saved.getName());
        return saved;
    }

    public void deleteProduct(Integer id) {
        SnackProduct product = getProductById(id);
        productRepository.delete(product);
        auditEventPublisher.publicar("SnackProduct", String.valueOf(id),
                "DELETE", currentUsername(), "Producto eliminado: " + product.getName());
    }

    // ─── ÓRDENES ─────────────────────────────────────────────

    public List<SnackOrder> getAllOrders() {
        return orderRepository.findAll();
    }

    public SnackOrder getOrderById(Integer id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Orden no encontrada: " + id));
    }

    public List<SnackOrder> getOrdersByUser(Integer userId) {
        return orderRepository.findByUserId(userId);
    }

    public SnackOrder createOrder(Integer userId, String username,
                                  List<Map<String, Object>> itemsData) {
        SnackOrder order = new SnackOrder();
        order.setUserId(userId);
        order.setUsername(username);
        order.setStatus("PENDING");

        List<SnackOrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (Map<String, Object> itemData : itemsData) {
            Integer productId = (Integer) itemData.get("productId");
            Integer quantity  = (Integer) itemData.get("quantity");

            SnackProduct product = getProductById(productId);

            if (product.getStock() < quantity) {
                throw new RuntimeException("Stock insuficiente para: " + product.getName());
            }

            // Descontar stock
            product.setStock(product.getStock() - quantity);
            productRepository.save(product);

            BigDecimal subtotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(quantity));

            SnackOrderItem item = new SnackOrderItem();
            item.setSnackOrder(order);
            item.setSnackProductId(productId);
            item.setProductName(product.getName());
            item.setQuantity(quantity);
            item.setUnitPrice(product.getPrice());
            item.setSubtotal(subtotal);

            items.add(item);
            total = total.add(subtotal);
        }

        order.setItems(items);
        order.setTotal(total);

        SnackOrder saved = orderRepository.save(order);

        auditEventPublisher.publicar("SnackOrder", String.valueOf(saved.getId()),
                "CREATE", username, "Orden creada - total S/" + saved.getTotal());

        return saved;
    }

    public SnackOrder confirmOrder(Integer id) {
        SnackOrder order = getOrderById(id);
        order.setStatus("CONFIRMED");
        SnackOrder saved = orderRepository.save(order);
        auditEventPublisher.publicar("SnackOrder", String.valueOf(saved.getId()),
                "UPDATE", order.getUsername(), "Orden confirmada (consolidada como venta)");
        return saved;
    }

    public SnackOrder cancelOrder(Integer id) {
        SnackOrder order = getOrderById(id);
        if ("CONFIRMED".equals(order.getStatus())) {
            // Devolver stock
            for (SnackOrderItem item : order.getItems()) {
                SnackProduct product = getProductById(item.getSnackProductId());
                product.setStock(product.getStock() + item.getQuantity());
                productRepository.save(product);
            }
        }
        order.setStatus("CANCELLED");
        SnackOrder saved = orderRepository.save(order);
        auditEventPublisher.publicar("SnackOrder", String.valueOf(saved.getId()),
                "UPDATE", order.getUsername(), "Orden cancelada, stock devuelto");
        return saved;
    }
}
