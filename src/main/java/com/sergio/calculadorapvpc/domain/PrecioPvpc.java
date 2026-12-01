package com.sergio.calculadorapvpc.domain;

import java.time.Instant;

/**
 * Precio PVPC de una hora concreta.
 *
 * @param instante     instante UTC al que corresponde el precio.
 * @param precioEurKwh precio en euros por kWh.
 * @param fuente       ESIOS o DEMO.
 */
public record PrecioPvpc(Instant instante, double precioEurKwh, String fuente) {
}
