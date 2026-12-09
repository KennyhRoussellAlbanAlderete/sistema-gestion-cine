package com.cinema.snack.controller;

import com.cinema.snack.model.SnackOrder;
import com.cinema.snack.model.SnackProduct;
import com.cinema.snack.service.SnackService;
import jakarta.validation.Valid;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class SnackController {

    @Autowired
    private SnackService snackService;

    // ═══════════════════════════════════════════════════
    //  PRODUCTOS  →  /api/snacks
    // ═══════════════════════════════════════════════════

    @GetMapping("/api/snacks")
    public ResponseEntity<List<SnackProduct>> getAllProducts() {
        return ResponseEntity.ok(snackService.getAllProducts());
    }

    @GetMapping("/api/snacks/{id}")
    public ResponseEntity<SnackProduct> getProductById(@PathVariable Integer id) {
        return ResponseEntity.ok(snackService.getProductById(id));
    }

    @GetMapping("/api/snacks/active")
    public ResponseEntity<List<SnackProduct>> getActiveProducts() {
        return ResponseEntity.ok(snackService.getActiveProducts());
    }

    @GetMapping("/api/snacks/category/{category}")
    public ResponseEntity<List<SnackProduct>> getByCategory(
            @PathVariable String category) {
        return ResponseEntity.ok(snackService.getProductsByCategory(category));
    }

    @PostMapping("/api/snacks")
    public ResponseEntity<SnackProduct> createProduct(
            @Valid @RequestBody SnackProduct product) {
        return ResponseEntity.ok(snackService.createProduct(product));
    }

    @PutMapping("/api/snacks/{id}")
    public ResponseEntity<SnackProduct> updateProduct(
            @PathVariable Integer id,
            @Valid @RequestBody SnackProduct product) {
        return ResponseEntity.ok(snackService.updateProduct(id, product));
    }

    @DeleteMapping("/api/snacks/{id}")
    public ResponseEntity<String> deleteProduct(@PathVariable Integer id) {
        snackService.deleteProduct(id);
        return ResponseEntity.ok("Producto eliminado correctamente");
    }

    // ═══════════════════════════════════════════════════
    //  ÓRDENES  →  /api/snack-orders
    // ═══════════════════════════════════════════════════

    @GetMapping("/api/snack-orders")
    public ResponseEntity<List<SnackOrder>> getAllOrders() {
        return ResponseEntity.ok(snackService.getAllOrders());
    }

    @GetMapping("/api/snack-orders/{id}")
    public ResponseEntity<SnackOrder> getOrderById(@PathVariable Integer id) {
        return ResponseEntity.ok(snackService.getOrderById(id));
    }

    @GetMapping("/api/snack-orders/user/{userId}")
    public ResponseEntity<List<SnackOrder>> getOrdersByUser(
            @PathVariable Integer userId) {
        return ResponseEntity.ok(snackService.getOrdersByUser(userId));
    }

    @PostMapping("/api/snack-orders")
    public ResponseEntity<SnackOrder> createOrder(@RequestBody CreateOrderRequest req) {
        return ResponseEntity.ok(snackService.createOrder(
                req.getUserId(), req.getUsername(), req.getItems()));
    }

    @PutMapping("/api/snack-orders/{id}/confirm")
    public ResponseEntity<SnackOrder> confirmOrder(@PathVariable Integer id) {
        return ResponseEntity.ok(snackService.confirmOrder(id));
    }

    @PutMapping("/api/snack-orders/{id}/cancel")
    public ResponseEntity<SnackOrder> cancelOrder(@PathVariable Integer id) {
        return ResponseEntity.ok(snackService.cancelOrder(id));
    }

    // ─── DTO interno ─────────────────────────────────────────
    @Data
    static class CreateOrderRequest {
        private Integer userId;
        private String username;
        private List<Map<String, Object>> items;
    }
}
