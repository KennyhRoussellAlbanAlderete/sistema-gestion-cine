package com.cinema.payment.repository;

import com.cinema.payment.model.Pago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface PagoRepository extends JpaRepository<Pago, Integer> {

    List<Pago> findAllByOrderByCreadoEnDesc();

    List<Pago> findByEstado(String estado);

    List<Pago> findByUserIdAndEstado(Integer userId, String estado);

    /**
     * Reserva el pago para emitir su venta. Solo una de las vías que confirman el pago
     * (webhook, retorno del cliente, tarea periódica) lo consigue: las demás reciben 0.
     * Un pago cancelado o vencido que la pasarela igual aprobó también se toma, para devolverlo.
     */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Pago p SET p.estado = 'PROCESANDO', p.pagoExternoId = :externo, p.metodo = :metodo, "
            + "p.pagadoEn = :ahora, p.actualizadoEn = :ahora "
            + "WHERE p.id = :id AND p.estado IN ('PENDIENTE', 'CANCELADO', 'EXPIRADO')")
    int tomarParaEmitir(@Param("id") Integer id, @Param("externo") String externo,
                        @Param("metodo") String metodo, @Param("ahora") LocalDateTime ahora);
}
