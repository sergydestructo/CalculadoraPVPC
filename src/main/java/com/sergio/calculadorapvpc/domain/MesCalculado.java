package com.sergio.calculadorapvpc.domain;

import java.time.YearMonth;

/**
 * Resultado del cálculo para uno de los meses del histórico.
 */
public record MesCalculado(
        YearMonth mes,
        double precioMedioEurKwh,
        double costeEur,
        String fuente
) {
}
