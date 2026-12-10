package com.cinema.showing.repository;

import com.cinema.showing.model.ProgramacionFuncion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalTime;
import java.util.List;

public interface ProgramacionRepository extends JpaRepository<ProgramacionFuncion, Integer> {

    List<ProgramacionFuncion> findByActivaTrue();

    List<ProgramacionFuncion> findByRoomAndShowTimeAndActivaTrue(String room, LocalTime showTime);
}
