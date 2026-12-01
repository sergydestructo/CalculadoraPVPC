package com.sergio.calculadorapvpc.web.dto;

import com.sergio.calculadorapvpc.domain.MesCalculado;
import com.sergio.calculadorapvpc.domain.ResultadoCalculo;
import com.sergio.calculadorapvpc.web.Formato;
import java.util.List;

/**
 * Respuesta de la API con el cálculo del mes solicitado y el histórico de cinco meses.
 */
public record CalculoResponse(
        String mes,
        String etiqueta,
        double consumoKwh,
        double precioMedioEurKwh,
        double costeEstimadoEur,
        String fuente,
        List<MesResultado> historico
) {

    public static CalculoResponse desde(ResultadoCalculo resultado) {
        List<MesResultado> historico = resultado.historico().stream()
                .map(MesResultado::desde)
                .toList();

        return new CalculoResponse(
                resultado.mes().toString(),
                Formato.etiquetaMes(resultado.mes()),
                Formato.redondear(resultado.consumoKwh(), 2),
                Formato.redondear(resultado.precioMedioEurKwh(), 4),
                Formato.redondear(resultado.costeEur(), 2),
                resultado.fuente(),
                historico
        );
    }

    public record MesResultado(
            String mes,
            String etiqueta,
            double precioMedioEurKwh,
            double costeEstimadoEur,
            String fuente
    ) {

        public static MesResultado desde(MesCalculado calculado) {
            return new MesResultado(
                    calculado.mes().toString(),
                    Formato.etiquetaMes(calculado.mes()),
                    Formato.redondear(calculado.precioMedioEurKwh(), 4),
                    Formato.redondear(calculado.costeEur(), 2),
                    calculado.fuente()
            );
        }
    }
}
