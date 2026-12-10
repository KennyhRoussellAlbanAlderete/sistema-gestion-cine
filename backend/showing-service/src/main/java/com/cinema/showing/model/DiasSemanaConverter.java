package com.cinema.showing.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.List;

/** Guarda la lista de días como "1,2,3" en una sola columna. */
@Converter
public class DiasSemanaConverter implements AttributeConverter<List<Integer>, String> {

    @Override
    public String convertToDatabaseColumn(List<Integer> dias) {
        if (dias == null) return "";
        return String.join(",", dias.stream().distinct().sorted().map(String::valueOf).toList());
    }

    @Override
    public List<Integer> convertToEntityAttribute(String valor) {
        if (valor == null || valor.isBlank()) return List.of();
        return Arrays.stream(valor.split(",")).map(String::trim).map(Integer::valueOf).toList();
    }
}
