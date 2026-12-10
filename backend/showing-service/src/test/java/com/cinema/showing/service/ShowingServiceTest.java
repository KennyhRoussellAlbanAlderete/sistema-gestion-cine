package com.cinema.showing.service;

import com.cinema.common.web.Errores;
import com.cinema.showing.kafka.AuditEventPublisher;
import com.cinema.showing.kafka.FuncionCanceladaPublisher;
import com.cinema.showing.model.Showing;
import com.cinema.showing.repository.ShowingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShowingServiceTest {

    @Mock ShowingRepository repo;
    @Mock AuditEventPublisher audit;
    @Mock FuncionCanceladaPublisher cancelaciones;
    @InjectMocks ShowingService service;

    private static Showing funcion(LocalDate fecha, int capacidad, int disponibles) {
        Showing s = new Showing();
        s.setId(1);
        s.setMovieId(10);
        s.setMovieTitle("Dune");
        s.setRoom("Sala 1");
        s.setShowDate(fecha);
        s.setShowTime(LocalTime.of(19, 30));
        s.setCapacity(capacidad);
        s.setAvailableSeats(disponibles);
        s.setPrice(new BigDecimal("18.50"));
        s.setStatus("SCHEDULED");
        return s;
    }

    @Test
    void sinAsientosDisponiblesLaReservaFalla() {
        when(repo.findById(1)).thenReturn(Optional.of(funcion(LocalDate.now().plusDays(2), 80, 0)));
        when(repo.reservarAsiento(1)).thenReturn(0);

        assertThrows(Errores.Conflicto.class, () -> service.reserveSeat(1));
    }

    @Test
    void noSeVendenAsientosDeFuncionesPasadas() {
        when(repo.findById(1)).thenReturn(Optional.of(funcion(LocalDate.now().minusDays(1), 80, 50)));

        assertThrows(Errores.Conflicto.class, () -> service.reserveSeat(1));
        verify(repo, never()).reservarAsiento(any());
    }

    @Test
    void noSeVendenAsientosDeFuncionesCanceladas() {
        Showing s = funcion(LocalDate.now().plusDays(2), 80, 50);
        s.setStatus("CANCELLED");
        when(repo.findById(1)).thenReturn(Optional.of(s));

        assertThrows(Errores.Conflicto.class, () -> service.reserveSeat(1));
    }

    @Test
    void noSeProgramanDosFuncionesEnLaMismaSalaYHora() {
        Showing nueva = funcion(LocalDate.now().plusDays(3), 80, 80);
        when(repo.existsByRoomAndShowDateAndShowTimeAndStatusNot(any(), any(), any(), any())).thenReturn(true);

        assertThrows(Errores.Conflicto.class, () -> service.createShowing(nueva));
        verify(repo, never()).save(any());
    }

    @Test
    void unaFuncionNuevaEmpiezaConLaSalaLibre() {
        Showing nueva = funcion(LocalDate.now().plusDays(3), 80, 3);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));

        assertEquals(80, service.createShowing(nueva).getAvailableSeats());
    }

    @Test
    void alEditarLaCapacidadSeRespetanLosAsientosVendidos() {
        when(repo.findById(1)).thenReturn(Optional.of(funcion(LocalDate.now().plusDays(3), 100, 80)));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));

        Showing cambios = funcion(LocalDate.now().plusDays(3), 50, 999);
        assertEquals(30, service.updateShowing(1, cambios).getAvailableSeats());

        when(repo.findById(1)).thenReturn(Optional.of(funcion(LocalDate.now().plusDays(3), 100, 80)));
        Showing muyChica = funcion(LocalDate.now().plusDays(3), 10, 10);
        assertThrows(Errores.ReglaNegocio.class, () -> service.updateShowing(1, muyChica));
    }

    @Test
    void conBoletosVendidosNoSeMueveLaFuncionNiSeElimina() {
        when(repo.findById(1)).thenReturn(Optional.of(funcion(LocalDate.now().plusDays(3), 100, 80)));

        Showing otraHora = funcion(LocalDate.now().plusDays(3), 100, 80);
        otraHora.setShowTime(LocalTime.of(21, 0));
        assertThrows(Errores.ReglaNegocio.class, () -> service.updateShowing(1, otraHora));

        assertThrows(Errores.Conflicto.class, () -> service.deleteShowing(1));
        verify(repo, never()).delete(any());
    }

    @Test
    void cancelarUnaFuncionConVentasAvisaParaAnularlas() {
        Showing f = funcion(LocalDate.now().plusDays(1), 100, 70);
        when(repo.findById(1)).thenReturn(Optional.of(f));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));

        Showing cancelada = service.cancelarFuncion(1);

        assertEquals("CANCELLED", cancelada.getStatus());
        verify(cancelaciones).publicar(cancelada);
    }

    @Test
    void cancelarDesdeElFormularioUsaElMismoFlujoYNoRepiteElAviso() {
        Showing f = funcion(LocalDate.now().plusDays(1), 100, 70);
        when(repo.findById(1)).thenReturn(Optional.of(f));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        Showing datos = funcion(LocalDate.now().plusDays(1), 100, 70);
        datos.setStatus("CANCELLED");

        service.updateShowing(1, datos);
        service.cancelarFuncion(1);   // segunda vez: ya está cancelada

        verify(cancelaciones, times(1)).publicar(any());
    }
}
