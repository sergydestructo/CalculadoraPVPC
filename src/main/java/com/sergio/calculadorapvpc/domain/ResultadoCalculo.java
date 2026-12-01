package com.sergio.calculadorapvpc.domain;

import java.time.YearMonth;
import java.util.List;

/**
 * Resultado completo de la calculadora: mes solicitado e histórico de los cinco meses anteriores.
 */
public record ResultadoCalculo(
        YearMonth mes,
        double consumoKwh,
        double precioMedioEurKwh,
        double costeEur,
        String fuente,
        List<MesCalculado> historico
) {
}
