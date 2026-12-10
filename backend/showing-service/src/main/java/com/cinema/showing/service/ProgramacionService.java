package com.cinema.showing.service;

import com.cinema.common.web.Errores;
import com.cinema.showing.kafka.AuditEventPublisher;
import com.cinema.showing.model.ProgramacionFuncion;
import com.cinema.showing.model.Showing;
import com.cinema.showing.repository.ProgramacionRepository;
import com.cinema.showing.repository.ShowingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Programación automática: a partir de las plantillas activas crea las funciones de los
 * próximos días y da por terminadas las que ya pasaron. Se puede ejecutar cuantas veces se
 * quiera: nunca duplica una función ni recrea una que el administrador canceló.
 */
@Service
public class ProgramacionService {

    private static final Logger log = LoggerFactory.getLogger(ProgramacionService.class);
    /** Una función se considera terminada 3 horas después de empezar. */
    static final int HORAS_PARA_FINALIZAR = 3;

    private final ProgramacionRepository programaciones;
    private final ShowingRepository funciones;
    private final AuditEventPublisher auditoria;
    private final int diasAdelante;
    Clock reloj = Clock.systemDefaultZone();

    public ProgramacionService(ProgramacionRepository programaciones, ShowingRepository funciones,
                               AuditEventPublisher auditoria,
                               @Value("${programacion.dias-adelante:7}") int diasAdelante) {
        this.programaciones = programaciones;
        this.funciones = funciones;
        this.auditoria = auditoria;
        this.diasAdelante = diasAdelante;
    }

    public List<ProgramacionFuncion> listar() {
        return programaciones.findAll();
    }

    @Transactional
    public ProgramacionFuncion crear(ProgramacionFuncion p) {
        p.setId(null);
        validar(p, null);
        ProgramacionFuncion guardada = programaciones.save(p);
        auditoria.publicar("Programacion", String.valueOf(guardada.getId()), "CREATE", usuario(),
                "Programación creada: " + guardada.getMovieTitle() + " - " + guardada.getRoom() + " " + guardada.getShowTime());
        return guardada;
    }

    @Transactional
    public ProgramacionFuncion actualizar(Integer id, ProgramacionFuncion datos) {
        ProgramacionFuncion p = buscar(id);
        validar(datos, id);
        p.setMovieId(datos.getMovieId());
        p.setMovieTitle(datos.getMovieTitle());
        p.setRoom(datos.getRoom());
        p.setDias(datos.getDias());
        p.setShowTime(datos.getShowTime());
        p.setPrice(datos.getPrice());
        p.setCapacity(datos.getCapacity());
        p.setDesde(datos.getDesde());
        p.setHasta(datos.getHasta());
        p.setActiva(datos.getActiva() == null || datos.getActiva());
        auditoria.publicar("Programacion", String.valueOf(id), "UPDATE", usuario(), "Programación actualizada: " + p.getMovieTitle());
        // Las funciones ya generadas no cambian: solo se aplica a las que se generen desde ahora.
        return programaciones.save(p);
    }

    @Transactional
    public void eliminar(Integer id) {
        ProgramacionFuncion p = buscar(id);
        programaciones.delete(p);
        auditoria.publicar("Programacion", String.valueOf(id), "DELETE", usuario(), "Programación eliminada: " + p.getMovieTitle());
    }

    private ProgramacionFuncion buscar(Integer id) {
        return programaciones.findById(id)
                .orElseThrow(() -> new Errores.NoEncontrado("Programación no encontrada con ID: " + id));
    }

    /** Dos plantillas activas no pueden ocupar la misma sala a la misma hora en un mismo día. */
    private void validar(ProgramacionFuncion p, Integer id) {
        if (p.getHasta() != null && p.getHasta().isBefore(p.getDesde())) {
            throw new Errores.ReglaNegocio("La fecha de fin no puede ser anterior a la de inicio");
        }
        if (p.getDias().stream().anyMatch(d -> d == null || d < 1 || d > 7)) {
            throw new Errores.ReglaNegocio("Los días deben ir de 1 (lunes) a 7 (domingo)");
        }
        if (Boolean.FALSE.equals(p.getActiva())) {
            return;
        }
        for (ProgramacionFuncion otra : programaciones.findByRoomAndShowTimeAndActivaTrue(p.getRoom(), p.getShowTime())) {
            if (otra.getId().equals(id)) continue;
            boolean mismoDia = !Collections.disjoint(otra.getDias(), p.getDias());
            boolean seCruzan = (otra.getHasta() == null || !otra.getHasta().isBefore(p.getDesde()))
                    && (p.getHasta() == null || !p.getHasta().isBefore(otra.getDesde()));
            if (mismoDia && seCruzan) {
                throw new Errores.Conflicto("La " + p.getRoom() + " ya tiene programada \"" + otra.getMovieTitle()
                        + "\" a esa hora en alguno de esos días");
            }
        }
    }

    /**
     * Crea las funciones que faltan desde hoy hasta {@code diasAdelante} días.
     * @return cuántas funciones se crearon
     */
    @Transactional
    public int generar() {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        LocalDate hoy = ahora.toLocalDate();
        int creadas = 0;
        for (ProgramacionFuncion p : programaciones.findByActivaTrue()) {
            for (int d = 0; d < diasAdelante; d++) {
                LocalDate fecha = hoy.plusDays(d);
                if (fecha.isBefore(p.getDesde()) || (p.getHasta() != null && fecha.isAfter(p.getHasta()))) continue;
                if (!p.getDias().contains(fecha.getDayOfWeek().getValue())) continue;
                if (!LocalDateTime.of(fecha, p.getShowTime()).isAfter(ahora)) continue;
                if (funciones.existsByRoomAndShowDateAndShowTime(p.getRoom(), fecha, p.getShowTime())) continue;

                Showing s = new Showing();
                s.setMovieId(p.getMovieId());
                s.setMovieTitle(p.getMovieTitle());
                s.setRoom(p.getRoom());
                s.setShowDate(fecha);
                s.setShowTime(p.getShowTime());
                s.setCapacity(p.getCapacity());
                s.setAvailableSeats(p.getCapacity());
                s.setPrice(p.getPrice());
                s.setStatus("SCHEDULED");
                funciones.save(s);
                creadas++;
            }
        }
        if (creadas > 0) {
            log.info("Programación automática: {} funciones nuevas", creadas);
            auditoria.publicar("Showing", "-", "CREATE", usuario(),
                    "Programación automática: " + creadas + " funciones generadas");
        }
        return creadas;
    }

    /** Pasa a FINISHED las funciones programadas que empezaron hace más de 3 horas. */
    @Transactional
    public int finalizarPasadas() {
        LocalDateTime corte = LocalDateTime.now(reloj).minusHours(HORAS_PARA_FINALIZAR);
        int n = funciones.finalizarAnterioresA(corte.toLocalDate(), corte.toLocalTime());
        if (n > 0) {
            log.info("Programación automática: {} funciones finalizadas", n);
        }
        return n;
    }

    private static String usuario() {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() != null ? auth.getPrincipal().toString() : "sistema";
    }
}
