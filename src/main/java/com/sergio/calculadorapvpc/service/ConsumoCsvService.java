package com.sergio.calculadorapvpc.service;

import com.sergio.calculadorapvpc.config.RelojConfig;
import com.sergio.calculadorapvpc.domain.ConsumoHorario;
import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import com.sergio.calculadorapvpc.domain.ResultadoConsumoCsv;
import com.sergio.calculadorapvpc.domain.ResumenDiario;
import com.sergio.calculadorapvpc.domain.TramoHorario;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

/**
 * Calcula el coste de un consumo horario subido en CSV cruzando cada hora con su precio PVPC.
 *
 * <p>A diferencia del cálculo mensual, aquí no se usa un precio medio: cada tramo se cobra
 * al precio de su propia hora. Las horas sin precio (por ejemplo, horas futuras del mes en
 * curso o huecos de ESIOS) se informan aparte y no se incluyen en el total.</p>
 */
@Service
public class ConsumoCsvService {

    private static final ZoneId ZONA_MADRID = RelojConfig.ZONA_MADRID;

    private final ConsumoCsvParser parser;
    private final PvpcService pvpcService;

    public ConsumoCsvService(ConsumoCsvParser parser, PvpcService pvpcService) {
        this.parser = parser;
        this.pvpcService = pvpcService;
    }

    public ResultadoConsumoCsv calcular(String archivo, byte[] contenido) {
        List<ConsumoHorario> consumos = parser.parsear(contenido);

        Instant desde = consumos.get(0).instante();
        Instant hasta = consumos.get(consumos.size() - 1).instante().plus(1, ChronoUnit.HOURS);
        Map<Instant, PrecioPvpc> precios = pvpcService.obtenerPrecios(desde, hasta);

        double consumoTotal = 0;
        double consumoConPrecio = 0;
        double costeTotal = 0;
        int horasConPrecio = 0;
        int horasSinPrecio = 0;
        Set<String> fuentes = new LinkedHashSet<>();

        List<TramoHorario> tramos = new ArrayList<>(consumos.size());
        Map<LocalDate, AcumuladorDia> porDia = new TreeMap<>();

        for (ConsumoHorario consumo : consumos) {
            PrecioPvpc precio = precios.get(consumo.instante());
            Double precioEurKwh = null;
            Double costeEur = null;
            String fuente = null;

            consumoTotal += consumo.consumoKwh();
            if (precio != null) {
                precioEurKwh = precio.precioEurKwh();
                costeEur = consumo.consumoKwh() * precio.precioEurKwh();
                consumoConPrecio += consumo.consumoKwh();
                costeTotal += costeEur;
                horasConPrecio++;
                fuente = precio.fuente();
                if (fuente != null && !fuente.isBlank()) {
                    fuentes.add(fuente);
                }
            } else {
                horasSinPrecio++;
            }

            tramos.add(new TramoHorario(consumo.instante(), consumo.consumoKwh(), precioEurKwh, costeEur, fuente));

            LocalDate dia = consumo.instante().atZone(ZONA_MADRID).toLocalDate();
            porDia.computeIfAbsent(dia, clave -> new AcumuladorDia())
                    .acumular(consumo.consumoKwh(), costeEur, precio != null);
        }

        double precioMedio = consumoConPrecio > 0 ? costeTotal / consumoConPrecio : 0;
        List<ResumenDiario> dias = porDia.entrySet().stream()
                .map(entrada -> entrada.getValue().resumen(entrada.getKey()))
                .toList();

        return new ResultadoConsumoCsv(
                archivo,
                desde,
                hasta,
                consumoTotal,
                consumoConPrecio,
                costeTotal,
                precioMedio,
                consumos.size(),
                horasConPrecio,
                horasSinPrecio,
                fuente(fuentes),
                List.copyOf(tramos),
                dias
        );
    }

    private String fuente(Set<String> fuentes) {
        if (fuentes.isEmpty()) {
            return "SIN DATOS";
        }
        if (fuentes.size() == 1) {
            return fuentes.iterator().next();
        }
        return "MIXTA";
    }

    private static final class AcumuladorDia {

        private double consumo;
        private double coste;
        private int horas;
        private int horasConPrecio;
        private double consumoConPrecio;

        void acumular(double consumoKwh, Double costeEur, boolean tienePrecio) {
            consumo += consumoKwh;
            horas++;
            if (tienePrecio && costeEur != null) {
                coste += costeEur;
                consumoConPrecio += consumoKwh;
                horasConPrecio++;
            }
        }

        ResumenDiario resumen(LocalDate fecha) {
            double precioMedio = consumoConPrecio > 0 ? coste / consumoConPrecio : 0;
            return new ResumenDiario(fecha, consumo, coste, precioMedio, horas, horasConPrecio);
        }
    }
}
