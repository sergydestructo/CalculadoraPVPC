package com.sergio.calculadorapvpc.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sergio.calculadorapvpc.domain.ConsumoHorario;
import com.sergio.calculadorapvpc.exception.CsvInvalidoException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConsumoCsvParserTest {

    private final ConsumoCsvParser parser = new ConsumoCsvParser();

    @Test
    void parseaCsvConDesplazamientoYOrdenaLasFilas() {
        byte[] csv = """
                fecha_hora,consumo_kwh
                2026-01-01T02:00:00+01:00,0.30
                2026-01-01T00:00:00+01:00,0.20
                2026-01-01T01:00:00+01:00,0.10
                """.getBytes(StandardCharsets.UTF_8);

        List<ConsumoHorario> consumos = parser.parsear(csv);

        assertEquals(3, consumos.size());
        assertEquals(Instant.parse("2025-12-31T23:00:00Z"), consumos.get(0).instante());
        assertEquals(0.20, consumos.get(0).consumoKwh(), 1e-9);
        assertEquals(Instant.parse("2026-01-01T01:00:00Z"), consumos.get(2).instante());
        assertEquals(0.30, consumos.get(2).consumoKwh(), 1e-9);
    }

    @Test
    void interpretaFechasLocalesEnMadridYRedondeaALaHora() {
        byte[] csv = """
                2026-01-01 00:20:00,0.50
                2026-07-01 12:00:00,0.75
                """.getBytes(StandardCharsets.UTF_8);

        List<ConsumoHorario> consumos = parser.parsear(csv);

        assertEquals(Instant.parse("2025-12-31T23:00:00Z"), consumos.get(0).instante());
        assertEquals(Instant.parse("2026-07-01T10:00:00Z"), consumos.get(1).instante());
        assertTrue(consumos.get(0).instante().equals(consumos.get(0).instante().truncatedTo(java.time.temporal.ChronoUnit.HOURS)));
    }

    @Test
    void aceptaPuntoYComaYComaDecimalSinCabecera() {
        byte[] csv = """
                2026-01-01 00:00:00;0,25
                2026-01-01 01:00:00;0,75
                """.getBytes(StandardCharsets.UTF_8);

        List<ConsumoHorario> consumos = parser.parsear(csv);

        assertEquals(2, consumos.size());
        assertEquals(0.25, consumos.get(0).consumoKwh(), 1e-9);
        assertEquals(0.75, consumos.get(1).consumoKwh(), 1e-9);
    }

    @Test
    void admiteCabeceraEnInglesYNumerosConMiles() {
        byte[] csv = """
                datetime;consumption
                2026-01-01T00:00:00+01:00;"1.234,5"
                """.getBytes(StandardCharsets.UTF_8);

        List<ConsumoHorario> consumos = parser.parsear(csv);

        assertEquals(1, consumos.size());
        assertEquals(1234.5, consumos.get(0).consumoKwh(), 1e-9);
    }

    @Test
    void sumaConsumosDeLaMismaHoraYDescartaElBom() {
        byte[] csv = ("\uFEFFfecha_hora,consumo_kwh\n"
                + "2026-10-25 02:00:00,0.40\n"
                + "2026-10-25 02:00:00,0.60\n")
                .getBytes(StandardCharsets.UTF_8);

        List<ConsumoHorario> consumos = parser.parsear(csv);

        assertEquals(1, consumos.size());
        assertEquals(1.0, consumos.get(0).consumoKwh(), 1e-9);
    }

    @Test
    void permiteUnRangoParcialQueCruzaDeMes() {
        byte[] csv = """
                fecha_hora,consumo_kwh
                2026-01-31T23:00:00+01:00,0.30
                2026-02-01T00:00:00+01:00,0.45
                """.getBytes(StandardCharsets.UTF_8);

        List<ConsumoHorario> consumos = parser.parsear(csv);

        assertEquals(2, consumos.size());
        assertEquals(Instant.parse("2026-01-31T22:00:00Z"), consumos.get(0).instante());
        assertEquals(Instant.parse("2026-01-31T23:00:00Z"), consumos.get(1).instante());
    }

    @Test
    void informaDeLaLineaConFechaInvalida() {
        byte[] csv = """
                fecha_hora,consumo_kwh
                2026-01-01T00:00:00+01:00,0.20
                31/31/2026 25:00,0.30
                """.getBytes(StandardCharsets.UTF_8);

        CsvInvalidoException excepcion = assertThrows(CsvInvalidoException.class,
                () -> parser.parsear(csv));

        assertTrue(excepcion.getMessage().contains("Línea 3"));
        assertTrue(excepcion.getMessage().contains("fecha/hora no válida"));
    }

    @Test
    void rechazaConsumosNegativos() {
        byte[] csv = """
                fecha_hora,consumo_kwh
                2026-01-01T00:00:00+01:00,-0.20
                """.getBytes(StandardCharsets.UTF_8);

        CsvInvalidoException excepcion = assertThrows(CsvInvalidoException.class,
                () -> parser.parsear(csv));

        assertTrue(excepcion.getMessage().contains("Línea 2"));
    }

    @Test
    void rechazaConsumosNoFinitos() {
        byte[] csv = """
                fecha_hora,consumo_kwh
                2026-01-01T00:00:00+01:00,Infinity
                """.getBytes(StandardCharsets.UTF_8);

        CsvInvalidoException excepcion = assertThrows(CsvInvalidoException.class,
                () -> parser.parsear(csv));

        assertTrue(excepcion.getMessage().contains("número finito"));
    }

    @Test
    void rechazaUnArchivoVacio() {
        assertThrows(CsvInvalidoException.class, () -> parser.parsear(new byte[0]));
    }

    @Test
    void rechazaUnCsvSinConsumoMayorQueCero() {
        byte[] csv = """
                fecha_hora,consumo_kwh
                2026-01-01T00:00:00+01:00,0
                2026-01-01T01:00:00+01:00,0
                """.getBytes(StandardCharsets.UTF_8);

        CsvInvalidoException excepcion = assertThrows(CsvInvalidoException.class,
                () -> parser.parsear(csv));

        assertEquals("El consumo total del CSV debe ser mayor que cero.", excepcion.getMessage());
    }

    @Test
    void rechazaUnPeriodoSuperiorAUnAnio() {
        byte[] csv = """
                fecha_hora,consumo_kwh
                2025-01-01T00:00:00+01:00,0.20
                2026-03-01T00:00:00+01:00,0.20
                """.getBytes(StandardCharsets.UTF_8);

        CsvInvalidoException excepcion = assertThrows(CsvInvalidoException.class,
                () -> parser.parsear(csv));

        assertTrue(excepcion.getMessage().contains("más de un año"));
    }
}
