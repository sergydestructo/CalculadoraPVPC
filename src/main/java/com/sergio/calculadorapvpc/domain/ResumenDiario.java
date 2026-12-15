package com.sergio.calculadorapvpc.domain;

import java.time.LocalDate;

/**
 * Agregado diario del consumo de un CSV.
 *
 * @param fecha            día en la zona horaria de Madrid.
 * @param consumoKwh       consumo total del día.
 * @param costeEur         coste de las horas que tienen precio.
 * @param precioMedioEurKwh precio medio ponderado por consumo del día.
 * @param horas            número de horas con datos de consumo.
 * @param horasConPrecio   número de horas que tienen precio PVPC.
 */
public record ResumenDiario(
        LocalDate fecha,
        double consumoKwh,
        double costeEur,
        double precioMedioEurKwh,
        int horas,
        int horasConPrecio
) {
}
