package com.sergio.calculadorapvpc.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import com.sergio.calculadorapvpc.exception.DatosEsiosInvalidosException;
import java.util.List;
import org.junit.jupiter.api.Test;

class EsiosResponseParserTest {

    private final EsiosResponseParser parser = new EsiosResponseParser(new ObjectMapper());

    @Test
    void parseaValoresYFiltraPorZonaGeografica() {
        String json = """
                {
                  "indicator": {
                    "values": [
                      {
                        "datetime": "2026-11-01T00:00:00.000+01:00",
                        "datetime_utc": "2026-10-31T23:00:00.000Z",
                        "geo_id": 8741,
                        "geo_name": "Península",
                        "value": 100.0
                      },
                      {
                        "datetime": "2026-11-01T00:00:00.000+01:00",
                        "datetime_utc": "2026-10-31T23:00:00.000Z",
                        "geo_id": 8742,
                        "geo_name": "Canarias",
                        "value": 999.0
                      },
                      {
                        "datetime": "2026-11-01T01:00:00.000+01:00",
                        "datetime_utc": "2026-11-01T00:00:00.000Z",
                        "geo_id": 8741,
                        "geo_name": "Península",
                        "value": 150.0
                      }
                    ]
                  }
                }
                """;

        List<PrecioPvpc> precios = parser.parsear(json, 8741);

        assertEquals(2, precios.size());
        assertEquals(0.1000, precios.get(0).precioEurKwh(), 1e-9);
        assertEquals(0.1500, precios.get(1).precioEurKwh(), 1e-9);
        assertEquals("ESIOS", precios.get(0).fuente());
    }

    @Test
    void usaDatetimeConDesplazamientoSiNoHayDatetimeUtc() {
        String json = """
                {
                  "indicator": {
                    "values": [
                      {
                        "datetime": "2026-11-01T12:00:00.000+01:00",
                        "geo_id": 8741,
                        "value": 200.0
                      }
                    ]
                  }
                }
                """;

        List<PrecioPvpc> precios = parser.parsear(json, 8741);

        assertEquals(1, precios.size());
        assertEquals(0.2, precios.get(0).precioEurKwh(), 1e-9);
    }

    @Test
    void lanzaExcepcionSiLaRespuestaNoTieneValores() {
        String json = "{\"indicator\":{\"values\":null}}";

        assertThrows(DatosEsiosInvalidosException.class, () -> parser.parsear(json, 8741));
    }
}
