package com.cinema.sale.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;

import java.util.Map;

@FeignClient(name = "snack-service")
public interface SnackClient {

    @GetMapping("/api/snack-orders/{id}")
    Map<String, Object> getSnackOrder(@PathVariable("id") Integer id);

    @PutMapping("/api/snack-orders/{id}/confirm")
    Map<String, Object> confirmSnackOrder(@PathVariable("id") Integer id);

    @PutMapping("/api/snack-orders/{id}/cancel")
    Map<String, Object> cancelSnackOrder(@PathVariable("id") Integer id);
}
