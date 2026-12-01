package com.sergio.calculadorapvpc.client;

import com.sergio.calculadorapvpc.config.EsiosProperties;
import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import com.sergio.calculadorapvpc.exception.ServicioPvpcNoDisponibleException;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Cliente HTTP de la API de ESIOS.
 *
 * <p>Documentación: <a href="https://api.esios.ree.es">https://api.esios.ree.es</a>.
 * El indicador 1001 es el PVPC. La API exige una cabecera {@code x-api-key} con un
 * token personal que se solicita en la web de ESIOS.</p>
 */
@Component
public class EsiosClient {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final RestClient restClient;
    private final EsiosProperties properties;
    private final EsiosResponseParser parser;

    public EsiosClient(RestClient esiosRestClient,
                       EsiosProperties properties,
                       EsiosResponseParser parser) {
        this.restClient = esiosRestClient;
        this.properties = properties;
        this.parser = parser;
    }

    public List<PrecioPvpc> obtenerPreciosMes(YearMonth mes) {
        if (!properties.tokenConfigurado()) {
            throw new ServicioPvpcNoDisponibleException(
                    "No hay token de ESIOS configurado. La aplicación usará datos DEMO.");
        }

        String inicio = mes.atDay(1).atStartOfDay().format(FORMATO_FECHA);
        String fin = mes.atEndOfMonth().atTime(23, 59, 59).format(FORMATO_FECHA);

        String respuesta = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/indicators/1001")
                        .queryParam("start_date", inicio)
                        .queryParam("end_date", fin)
                        .queryParam("time_trunc", "hour")
                        .queryParam("geo_ids[]", properties.geoId())
                        .build())
                .header("x-api-key", properties.token())
                .retrieve()
                .body(String.class);

        if (respuesta == null || respuesta.isBlank()) {
            throw new ServicioPvpcNoDisponibleException("ESIOS devolvió una respuesta vacía.");
        }

        return parser.parsear(respuesta, properties.geoId());
    }
}
