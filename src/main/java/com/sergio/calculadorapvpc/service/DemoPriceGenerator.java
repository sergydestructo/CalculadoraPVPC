package com.sergio.calculadorapvpc.service;

import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Genera precios PVPC simulados y deterministas para poder usar la aplicación sin token de ESIOS.
 *
 * <p>El perfil imita el comportamiento habitual del PVPC: precios más bajos de madrugada,
 * un valle en las horas centrales del día (producción solar) y puntas por la mañana y,
 * sobre todo, al final de la tarde. Para un mismo mes y hora siempre se obtiene el mismo
 * precio, de forma que el histórico es coherente entre peticiones.</p>
 */
@Component
public class DemoPriceGenerator {

    private static final ZoneId ZONA_MADRID = ZoneId.of("Europe/Madrid");

    public List<PrecioPvpc> generar(YearMonth mes, Clock clock) {
        ZonedDateTime inicio = mes.atDay(1).atStartOfDay(ZONA_MADRID);
        ZonedDateTime fin = mes.plusMonths(1).atDay(1).atStartOfDay(ZONA_MADRID);

        ZonedDateTime ahora = ZonedDateTime.now(clock);
        if (YearMonth.from(ahora).equals(mes) && fin.isAfter(ahora)) {
            // En el mes en curso solo se simulan las horas ya transcurridas.
            fin = ahora.withMinute(0).withSecond(0).withNano(0).plusHours(1);
        }

        List<PrecioPvpc> precios = new ArrayList<>();
        for (ZonedDateTime instante = inicio; instante.isBefore(fin); instante = instante.plusHours(1)) {
            LocalDateTime local = instante.toLocalDateTime();
            precios.add(new PrecioPvpc(instante.toInstant(), precio(local), "DEMO"));
        }
        return precios;
    }

    static double precio(LocalDateTime instante) {
        double estacional = switch (instante.getMonthValue()) {
            case 12, 1, 2 -> 0.135;
            case 3, 4, 5 -> 0.105;
            case 6, 7, 8 -> 0.115;
            default -> 0.110;
        };

        double perfilHorario = switch (instante.getHour()) {
            case 0, 1, 2, 3, 4, 5, 6 -> -0.035;
            case 7, 8 -> 0.005;
            case 9, 10 -> 0.025;
            case 11, 12, 13, 14, 15, 16 -> -0.020;
            case 17 -> 0.010;
            case 18, 19, 20, 21 -> 0.045;
            case 22 -> 0.015;
            default -> -0.005;
        };

        boolean finDeSemana = instante.getDayOfWeek().getValue() >= 6;
        double ajusteFinDeSemana = finDeSemana ? -0.008 : 0.0;

        // Ruido determinista: depende de la hora absoluta y del mes.
        double horaAbsoluta = instante.toEpochSecond(java.time.ZoneOffset.UTC) / 3600.0;
        double ruido = 0.010 * Math.sin(horaAbsoluta * 0.7 + instante.getMonthValue());

        return Math.max(0.02, estacional + perfilHorario + ajusteFinDeSemana + ruido);
    }
}
