package com.sergio.calculadorapvpc.domain;

import java.time.Instant;

/**
 * Coste de una hora concreta: consumo del CSV cruzado con el precio PVPC de esa hora.
 *
 * @param instante     inicio de la hora (UTC).
 * @param consumoKwh   energía consumida durante la hora.
 * @param precioEurKwh precio PVPC de la hora, o {@code null} si no hay precio disponible.
 * @param costeEur     consumo por precio, o {@code null} si no hay precio disponible.
 * @param fuente       ESIOS, DEMO o {@code null} si no hay precio.
 */
public record TramoHorario(
        Instant instante,
        double consumoKwh,
        Double precioEurKwh,
        Double costeEur,
        String fuente
) {
}
