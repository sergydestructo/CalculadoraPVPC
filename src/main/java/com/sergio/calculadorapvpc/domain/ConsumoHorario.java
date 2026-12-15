package com.sergio.calculadorapvpc.domain;

import java.time.Instant;

/**
 * Consumo de una hora concreta leído de un CSV.
 *
 * @param instante    inicio de la hora (en UTC, redondeado a la hora en punto).
 * @param consumoKwh  energía consumida durante esa hora.
 */
public record ConsumoHorario(Instant instante, double consumoKwh) {
}
