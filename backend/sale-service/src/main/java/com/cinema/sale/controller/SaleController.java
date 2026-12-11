package com.cinema.sale.controller;

import com.cinema.sale.dto.SaleResponseDTO;
import com.cinema.sale.model.Sale;
import com.cinema.sale.repository.SaleReportRepository;
import com.cinema.sale.service.SaleService;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    @Autowired
    private SaleService saleService;

    @Autowired
    private SaleReportRepository saleReportRepository;

    // GET - Todas las ventas (con detalle de boletos/dulcería y tipo)
    @GetMapping
    public ResponseEntity<List<SaleResponseDTO>> getAllSales() {
        return ResponseEntity.ok(saleService.getAllSales());
    }

    // GET - Venta por ID (con detalle)
    @GetMapping("/{id}")
    public ResponseEntity<SaleResponseDTO> getSaleById(@PathVariable Integer id) {
        return ResponseEntity.ok(saleService.getSaleResponseById(id));
    }

    // GET - Ventas por usuario (cliente ve su historial, con detalle)
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<SaleResponseDTO>> getSalesByUser(@PathVariable Integer userId) {
        return ResponseEntity.ok(saleService.getSalesByUserDTO(userId));
    }

    // GET - Ventas por cajero (con detalle)
    @GetMapping("/cashier/{cashierId}")
    public ResponseEntity<List<SaleResponseDTO>> getSalesByCashier(
            @PathVariable Integer cashierId) {
        return ResponseEntity.ok(saleService.getSalesByCashierDTO(cashierId));
    }

    // GET - Resumen para reportes (ingresos totales y cantidad de ventas)
    @GetMapping("/reports/summary")
    public ResponseEntity<Map<String, Object>> getSummary() {
        Map<String, Object> summary = new HashMap<>();
        summary.put("totalRevenue", saleService.getTotalRevenue());
        summary.put("totalSales", saleService.getTotalSales());
        return ResponseEntity.ok(summary);
    }

    // ───────── Procesos de negocio vía procedimientos almacenados ─────────
    // (no son CRUD: ejecutan lógica analítica directamente en la BD)

    // GET - Reporte de ingresos por período (sp_reporte_ingresos_periodo)
    @GetMapping("/reports/periodo")
    public ResponseEntity<Map<String, Object>> getReportePeriodo(
            @RequestParam("desde") String desde,
            @RequestParam("hasta") String hasta) {
        Map<String, Object> reporte = saleReportRepository
                .getReporteIngresosPeriodo(
                        LocalDate.parse(desde), LocalDate.parse(hasta));
        return ResponseEntity.ok(reporte);
    }

    // GET - Ingresos diarios para gráfico de tendencia (sp_ingresos_diarios_periodo)
    @GetMapping("/reports/diarios")
    public ResponseEntity<List<Map<String, Object>>> getIngresosDiarios(
            @RequestParam("desde") String desde,
            @RequestParam("hasta") String hasta) {
        return ResponseEntity.ok(saleReportRepository
                .getIngresosDiarios(LocalDate.parse(desde), LocalDate.parse(hasta)));
    }

    // GET - Ranking de cajeros por monto vendido (sp_ranking_cajeros)
    @GetMapping("/reports/cajeros")
    public ResponseEntity<List<Map<String, Object>>> getRankingCajeros(
            @RequestParam("desde") String desde,
            @RequestParam("hasta") String hasta) {
        return ResponseEntity.ok(saleReportRepository
                .getRankingCajeros(LocalDate.parse(desde), LocalDate.parse(hasta)));
    }

    // POST - Crear venta
    @PostMapping
    public ResponseEntity<Sale> createSale(@RequestBody CreateSaleRequest req) {
        return ResponseEntity.ok(saleService.createSale(
                req.getUserId(), req.getUsername(), req.getTicketIds(), req.getSnackOrderId()));
    }

    // POST - Venta web: solo la llama payment-service cuando la pasarela aprueba el pago
    @PostMapping("/web")
    public ResponseEntity<Sale> registrarVentaWeb(@RequestBody VentaWebRequest req) {
        return ResponseEntity.ok(saleService.registrarVentaWeb(req.getUserId(), req.getUsername(),
                req.getTicketIds(), req.getSnackOrderId(), req.getPagoId(), req.getMonto(), req.getMedioPago()));
    }

    // PUT - Cancelar venta
    @PutMapping("/{id}/cancel")
    public ResponseEntity<Sale> cancelSale(@PathVariable Integer id) {
        return ResponseEntity.ok(saleService.cancelSale(id));
    }

    // DELETE - Eliminar venta
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteSale(@PathVariable Integer id) {
        saleService.deleteSale(id);
        return ResponseEntity.ok("Venta eliminada correctamente");
    }

    // ─── DTO interno ─────────────────────────────────────────
    @Data
    static class VentaWebRequest {
        private Integer userId;
        private String username;
        private List<Integer> ticketIds;
        private Integer snackOrderId;
        private Integer pagoId;
        private java.math.BigDecimal monto;
        private String medioPago;
    }

    /**
     * userId/username: cliente al que se le cobra en boletería.
     * El cajero siempre es el usuario autenticado; cashierId/cashierName del body se ignoran.
     */
    @Data
    static class CreateSaleRequest {
        private Integer userId;
        private String username;
        private Integer cashierId;
        private String cashierName;
        private List<Integer> ticketIds;
        private Integer snackOrderId;
    }
}
