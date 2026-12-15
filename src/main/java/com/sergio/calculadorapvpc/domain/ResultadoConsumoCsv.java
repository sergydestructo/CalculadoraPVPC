package com.sergio.calculadorapvpc.domain;

import java.time.Instant;
import java.util.List;

/**
 * Resultado de calcular el coste de un consumo horario subido en CSV.
 *
 * @param archivo             nombre del archivo original.
 * @param desde               primer instante con consumo.
 * @param hasta               instante siguiente al último tramo (exclusivo).
 * @param consumoTotalKwh     suma de todo el consumo del archivo.
 * @param consumoConPrecioKwh suma del consumo de las horas que tienen precio.
 * @param costeTotalEur       coste de las horas que tienen precio.
 * @param precioMedioEurKwh   precio medio ponderado por consumo (coste / consumo con precio).
 * @param horas               número de tramos horarios leídos.
 * @param horasConPrecio      número de tramos con precio PVPC.
 * @param horasSinPrecio      número de tramos sin precio disponible.
 * @param fuente              ESIOS, DEMO, MIXTA o SIN DATOS.
 * @param tramos              detalle hora a hora.
 * @param dias                agregado por día.
 */
public record ResultadoConsumoCsv(
        String archivo,
        Instant desde,
        Instant hasta,
        double consumoTotalKwh,
        double consumoConPrecioKwh,
        double costeTotalEur,
        double precioMedioEurKwh,
        int horas,
        int horasConPrecio,
        int horasSinPrecio,
        String fuente,
        List<TramoHorario> tramos,
        List<ResumenDiario> dias
) {
}
