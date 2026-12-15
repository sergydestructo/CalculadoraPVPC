package com.sergio.calculadorapvpc.web.dto;

import com.sergio.calculadorapvpc.config.RelojConfig;
import com.sergio.calculadorapvpc.domain.ResultadoConsumoCsv;
import com.sergio.calculadorapvpc.domain.ResumenDiario;
import com.sergio.calculadorapvpc.domain.TramoHorario;
import com.sergio.calculadorapvpc.web.Formato;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Respuesta de la API al calcular el coste de un consumo horario subido en CSV.
 */
public record CalculoCsvResponse(
        String archivo,
        String desde,
        String hasta,
        String periodo,
        double consumoTotalKwh,
        double costeTotalEur,
        double precioMedioEurKwh,
        int horas,
        int horasConPrecio,
        int horasSinPrecio,
        String fuente,
        List<Tramo> tramos,
        List<Dia> dias
) {

    private static final ZoneId ZONA_MADRID = RelojConfig.ZONA_MADRID;
    private static final DateTimeFormatter FORMATO_ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    public static CalculoCsvResponse desde(ResultadoConsumoCsv resultado) {
        ZonedDateTime primero = resultado.desde().atZone(ZONA_MADRID);
        ZonedDateTime ultimo = resultado.hasta().minus(1, ChronoUnit.HOURS).atZone(ZONA_MADRID);

        String desde = Formato.etiquetaDiaHora(primero);
        String hasta = Formato.etiquetaDiaHora(ultimo);

        return new CalculoCsvResponse(
                resultado.archivo(),
                desde,
                hasta,
                desde + " — " + hasta,
                Formato.redondear(resultado.consumoTotalKwh(), 2),
                Formato.redondear(resultado.costeTotalEur(), 2),
                Formato.redondear(resultado.precioMedioEurKwh(), 5),
                resultado.horas(),
                resultado.horasConPrecio(),
                resultado.horasSinPrecio(),
                resultado.fuente(),
                resultado.tramos().stream().map(Tramo::desde).toList(),
                resultado.dias().stream().map(Dia::desde).toList()
        );
    }

    public record Tramo(
            String fechaHora,
            String etiqueta,
            double consumoKwh,
            Double precioEurKwh,
            Double costeEur,
            String fuente
    ) {

        public static Tramo desde(TramoHorario tramo) {
            ZonedDateTime instante = tramo.instante().atZone(ZONA_MADRID);
            return new Tramo(
                    instante.format(FORMATO_ISO),
                    Formato.etiquetaDiaHora(instante),
                    Formato.redondear(tramo.consumoKwh(), 3),
                    tramo.precioEurKwh() == null ? null : Formato.redondear(tramo.precioEurKwh(), 5),
                    tramo.costeEur() == null ? null : Formato.redondear(tramo.costeEur(), 4),
                    tramo.fuente()
            );
        }
    }

    public record Dia(
            String fecha,
            String etiqueta,
            double consumoKwh,
            double costeEur,
            double precioMedioEurKwh,
            int horas,
            int horasConPrecio
    ) {

        public static Dia desde(ResumenDiario dia) {
            return new Dia(
                    dia.fecha().toString(),
                    Formato.etiquetaDia(dia.fecha()),
                    Formato.redondear(dia.consumoKwh(), 2),
                    Formato.redondear(dia.costeEur(), 2),
                    Formato.redondear(dia.precioMedioEurKwh(), 5),
                    dia.horas(),
                    dia.horasConPrecio()
            );
        }
    }
}
