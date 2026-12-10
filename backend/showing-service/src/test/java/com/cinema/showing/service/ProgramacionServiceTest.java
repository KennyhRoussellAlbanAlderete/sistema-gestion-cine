package com.cinema.showing.service;

import com.cinema.common.web.Errores;
import com.cinema.showing.kafka.AuditEventPublisher;
import com.cinema.showing.model.ProgramacionFuncion;
import com.cinema.showing.model.Showing;
import com.cinema.showing.repository.ProgramacionRepository;
import com.cinema.showing.repository.ShowingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProgramacionServiceTest {

    @Mock ProgramacionRepository programaciones;
    @Mock ShowingRepository funciones;
    @Mock AuditEventPublisher auditoria;
    ProgramacionService service;

    // Miércoles 9 de diciembre de 2026, 4:00 p. m.
    static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 9, 16, 0);

    @BeforeEach
    void setUp() {
        service = new ProgramacionService(programaciones, funciones, auditoria, 7);
        service.reloj = Clock.fixed(AHORA.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
    }

    static ProgramacionFuncion plantilla(List<Integer> dias, LocalTime hora) {
        ProgramacionFuncion p = new ProgramacionFuncion();
        p.setId(1);
        p.setMovieId(1);
        p.setMovieTitle("Horizonte Rojo");
        p.setRoom("Sala 1");
        p.setDias(dias);
        p.setShowTime(hora);
        p.setPrice(new BigDecimal("18.50"));
        p.setCapacity(80);
        p.setDesde(LocalDate.of(2026, 12, 1));
        p.setActiva(true);
        return p;
    }

    @Test
    void generaSoloLosDiasDeLaPlantillaYNoLasHorasQueYaPasaron() {
        // Miércoles (3) y sábado (6) a las 3:30 p. m.: hoy miércoles ya pasó la hora
        when(programaciones.findByActivaTrue()).thenReturn(List.of(plantilla(List.of(3, 6), LocalTime.of(15, 30))));

        int creadas = service.generar();

        ArgumentCaptor<Showing> guardadas = ArgumentCaptor.forClass(Showing.class);
        verify(funciones, times(creadas)).save(guardadas.capture());
        // Días evaluados: 9 al 15 de diciembre. Queda solo el sábado 12 (el miércoles 9 ya pasó la hora)
        assertEquals(1, creadas);
        Showing s = guardadas.getValue();
        assertEquals(LocalDate.of(2026, 12, 12), s.getShowDate());
        assertEquals(80, s.getAvailableSeats());
        assertEquals("SCHEDULED", s.getStatus());
    }

    @Test
    void noDuplicaNiRecreaUnaFuncionQueYaExisteAunqueEsteCancelada() {
        when(programaciones.findByActivaTrue()).thenReturn(List.of(plantilla(List.of(1, 2, 3, 4, 5, 6, 7), LocalTime.of(20, 30))));
        when(funciones.existsByRoomAndShowDateAndShowTime(eq("Sala 1"), any(), eq(LocalTime.of(20, 30)))).thenReturn(true);

        assertEquals(0, service.generar());
        verify(funciones, never()).save(any());
    }

    @Test
    void respetaLaVigencia() {
        ProgramacionFuncion p = plantilla(List.of(1, 2, 3, 4, 5, 6, 7), LocalTime.of(20, 30));
        p.setDesde(LocalDate.of(2026, 12, 11));
        p.setHasta(LocalDate.of(2026, 12, 12));
        when(programaciones.findByActivaTrue()).thenReturn(List.of(p));

        assertEquals(2, service.generar());
    }

    @Test
    void dosPlantillasNoPuedenOcuparLaMismaSalaYHora() {
        ProgramacionFuncion existente = plantilla(List.of(5, 6, 7), LocalTime.of(20, 30));
        existente.setId(7);
        when(programaciones.findByRoomAndShowTimeAndActivaTrue("Sala 1", LocalTime.of(20, 30))).thenReturn(List.of(existente));

        ProgramacionFuncion nueva = plantilla(List.of(7), LocalTime.of(20, 30));
        assertThrows(Errores.Conflicto.class, () -> service.crear(nueva));

        ProgramacionFuncion otroDia = plantilla(List.of(1, 2), LocalTime.of(20, 30));
        when(programaciones.save(any())).thenAnswer(i -> i.getArgument(0));
        assertDoesNotThrow(() -> service.crear(otroDia));
    }

    @Test
    void finalizaLasFuncionesQueEmpezaronHaceMasDeTresHoras() {
        service.finalizarPasadas();
        verify(funciones).finalizarAnterioresA(LocalDate.of(2026, 12, 9), LocalTime.of(13, 0));
    }
}
