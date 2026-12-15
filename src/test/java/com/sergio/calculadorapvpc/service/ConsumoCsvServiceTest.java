package com.sergio.calculadorapvpc.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import com.sergio.calculadorapvpc.domain.ResultadoConsumoCsv;
import com.sergio.calculadorapvpc.domain.TramoHorario;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConsumoCsvServiceTest {

    private static final String CSV = """
            fecha_hora,consumo_kwh
            2026-01-01T00:00:00+01:00,2.0
            2026-01-01T01:00:00+01:00,3.0
            2026-01-01T02:00:00+01:00,4.0
            """;

    @Mock
    private PvpcService pvpcService;

    @Test
    void cobraCadaHoraASuPropioPrecioYOmiteLasQueNoTienenPrecio() {
        Map<Instant, PrecioPvpc> precios = new LinkedHashMap<>();
        precios.put(Instant.parse("2025-12-31T23:00:00Z"),
                new PrecioPvpc(Instant.parse("2025-12-31T23:00:00Z"), 0.10, "ESIOS"));
        precios.put(Instant.parse("2026-01-01T00:00:00Z"),
                new PrecioPvpc(Instant.parse("2026-01-01T00:00:00Z"), 0.20, "ESIOS"));
        when(pvpcService.obtenerPrecios(any(), any())).thenReturn(precios);

        ResultadoConsumoCsv resultado = servicio().calcular("consumo.csv", bytes(CSV));

        assertEquals(9.0, resultado.consumoTotalKwh(), 1e-9);
        assertEquals(5.0, resultado.consumoConPrecioKwh(), 1e-9);
        assertEquals(0.8, resultado.costeTotalEur(), 1e-9);
        assertEquals(0.16, resultado.precioMedioEurKwh(), 1e-9);
        assertEquals(3, resultado.horas());
        assertEquals(2, resultado.horasConPrecio());
        assertEquals(1, resultado.horasSinPrecio());
        assertEquals("ESIOS", resultado.fuente());

        assertEquals(3, resultado.tramos().size());
        TramoHorario sinPrecio = resultado.tramos().get(2);
        assertNull(sinPrecio.precioEurKwh());
        assertNull(sinPrecio.costeEur());

        assertEquals(1, resultado.dias().size());
        assertEquals(9.0, resultado.dias().get(0).consumoKwh(), 1e-9);
        assertEquals(0.8, resultado.dias().get(0).costeEur(), 1e-9);
        assertEquals(2, resultado.dias().get(0).horasConPrecio());
    }

    @Test
    void marcaFuenteMixtaSiConvivenPreciosRealesYDemo() {
        Map<Instant, PrecioPvpc> precios = Map.of(
                Instant.parse("2025-12-31T23:00:00Z"), new PrecioPvpc(Instant.parse("2025-12-31T23:00:00Z"), 0.10, "ESIOS"),
                Instant.parse("2026-01-01T00:00:00Z"), new PrecioPvpc(Instant.parse("2026-01-01T00:00:00Z"), 0.20, "DEMO")
        );
        when(pvpcService.obtenerPrecios(any(), any())).thenReturn(precios);

        ResultadoConsumoCsv resultado = servicio().calcular("consumo.csv", bytes(CSV));

        assertEquals("MIXTA", resultado.fuente());
        assertEquals(0.8, resultado.costeTotalEur(), 1e-9);
    }

    @Test
    void informaSinPreciosSiNoHayNingunPrecioDisponible() {
        when(pvpcService.obtenerPrecios(any(), any())).thenReturn(Map.of());

        ResultadoConsumoCsv resultado = servicio().calcular("consumo.csv", bytes(CSV));

        assertEquals(0.0, resultado.costeTotalEur(), 1e-9);
        assertEquals(0.0, resultado.precioMedioEurKwh(), 1e-9);
        assertEquals(0, resultado.horasConPrecio());
        assertEquals(3, resultado.horasSinPrecio());
        assertEquals("SIN DATOS", resultado.fuente());
    }

    private ConsumoCsvService servicio() {
        return new ConsumoCsvService(new ConsumoCsvParser(), pvpcService);
    }

    private byte[] bytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }
}
