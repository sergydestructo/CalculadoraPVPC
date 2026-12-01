package com.sergio.calculadorapvpc.domain;

import java.time.YearMonth;

/**
 * Resumen de precios PVPC de un mes.
 *
 * @param mes               mes al que corresponde el resumen.
 * @param precioMedioEurKwh media aritmética de los precios horarios del mes.
 * @param numeroPrecios     número de precios usados en la media.
 * @param fuente            origen de los datos: ESIOS o DEMO.
 */
public record ResumenMensual(
        YearMonth mes,
        double precioMedioEurKwh,
        int numeroPrecios,
        String fuente
) {
}
