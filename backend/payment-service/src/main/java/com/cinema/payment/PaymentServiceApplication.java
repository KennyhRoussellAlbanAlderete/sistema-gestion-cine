package com.cinema.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/**
 * Cobros en línea de la web de clientes. Abre el pago en la pasarela, confirma el resultado
 * (webhook, retorno del cliente o conciliación periódica), emite la venta en sale-service
 * y devuelve el dinero cuando una venta pagada se anula.
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
@EnableScheduling
public class PaymentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentServiceApplication.class, args);
    }

    @Bean
    Clock reloj() {
        return Clock.systemDefaultZone();
    }
}
