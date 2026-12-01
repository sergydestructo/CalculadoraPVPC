package com.sergio.calculadorapvpc.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class DemoPriceGeneratorTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    private final DemoPriceGenerator generador = new DemoPriceGenerator();

    @Test
    void generaUnaHoraPorCadaHoraDeUnMesCompleto() {
        Clock reloj = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), MADRID);

        List<PrecioPvpc> precios = generador.generar(YearMonth.of(2026, 11), reloj);

        assertEquals(720, precios.size());
        assertTrue(precios.stream().allMatch(precio -> precio.precioEurKwh() > 0));
        assertTrue(precios.stream().allMatch(precio -> "DEMO".equals(precio.fuente())));
    }

    @Test
    void esDeterministaParaElMismoMes() {
        Clock reloj = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), MADRID);

        List<PrecioPvpc> primera = generador.generar(YearMonth.of(2026, 10), reloj);
        List<PrecioPvpc> segunda = generador.generar(YearMonth.of(2026, 10), reloj);

        assertEquals(primera, segunda);
    }

    @Test
    void enElMesActualSoloGeneraHorasTranscurridas() {
        // 15 de diciembre de 2026 a las 12:00 UTC = 13:00 en Madrid.
        Clock reloj = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), MADRID);

        List<PrecioPvpc> precios = generador.generar(YearMonth.of(2026, 12), reloj);

        assertTrue(precios.size() > 24 * 13);
        assertTrue(precios.size() < 24 * 16);
    }
}
