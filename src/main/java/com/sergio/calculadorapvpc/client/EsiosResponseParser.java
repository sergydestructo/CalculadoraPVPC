package com.sergio.calculadorapvpc.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import com.sergio.calculadorapvpc.exception.DatosEsiosInvalidosException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * Convierte la respuesta JSON de ESIOS en una lista de precios horarios en €/kWh.
 *
 * <p>El indicador 1001 de ESIOS devuelve el PVPC en €/MWh, por eso se divide entre 1000.
 * La respuesta contiene valores de varias zonas geográficas; solo se conserva la
 * zona configurada (por defecto 8741, Península).</p>
 */
@Component
public class EsiosResponseParser {

    private static final ZoneId ZONA_MADRID = ZoneId.of("Europe/Madrid");
    private static final DateTimeFormatter FORMATO_LOCAL_SIN_ZONA =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ObjectMapper objectMapper;

    public EsiosResponseParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<PrecioPvpc> parsear(String json, long geoId) {
        JsonNode raiz;
        try {
            raiz = objectMapper.readTree(json);
        } catch (JsonProcessingException ex) {
            throw new DatosEsiosInvalidosException("ESIOS devolvió una respuesta que no es JSON válido.", ex);
        }

        JsonNode valores = raiz.path("indicator").path("values");
        if (!valores.isArray()) {
            valores = raiz.path("values");
        }
        if (!valores.isArray()) {
            throw new DatosEsiosInvalidosException("La respuesta de ESIOS no contiene la lista de precios.");
        }

        // El TreeMap elimina posibles duplicados y deja los precios ordenados por instante.
        Map<Instant, PrecioPvpc> precios = new TreeMap<>();

        for (JsonNode nodo : valores) {
            long geoIdNodo = nodo.path("geo_id").asLong(geoId);
            if (geoIdNodo != geoId) {
                continue;
            }

            double valor = nodo.path("value").asDouble(Double.NaN);
            if (!Double.isFinite(valor)) {
                continue;
            }

            Instant instante = parsearInstante(nodo);
            if (instante == null) {
                continue;
            }

            precios.put(instante, new PrecioPvpc(instante, valor / 1000.0, "ESIOS"));
        }

        return List.copyOf(precios.values());
    }

    private Instant parsearInstante(JsonNode nodo) {
        String datetimeUtc = texto(nodo, "datetime_utc");
        if (datetimeUtc != null) {
            try {
                return Instant.parse(datetimeUtc);
            } catch (DateTimeParseException ignored) {
                // Se prueban los siguientes formatos.
            }
        }

        String datetime = texto(nodo, "datetime");
        if (datetime != null) {
            try {
                return OffsetDateTime.parse(datetime).toInstant();
            } catch (DateTimeParseException ignored) {
                // Puede venir sin zona horaria.
            }
            try {
                return LocalDateTime.parse(datetime, FORMATO_LOCAL_SIN_ZONA)
                        .atZone(ZONA_MADRID)
                        .toInstant();
            } catch (DateTimeParseException ignored) {
                // Se prueba el formato ISO local.
            }
            try {
                return LocalDateTime.parse(datetime).atZone(ZONA_MADRID).toInstant();
            } catch (DateTimeParseException ignored) {
                // Sin más alternativas para este campo.
            }
        }

        String tzTime = texto(nodo, "tz_time");
        if (tzTime != null) {
            try {
                return Instant.parse(tzTime);
            } catch (DateTimeParseException ignored) {
                // Se ignora este precio.
            }
        }

        return null;
    }

    private String texto(JsonNode nodo, String campo) {
        JsonNode valor = nodo.get(campo);
        if (valor == null || valor.isNull()) {
            return null;
        }
        String texto = valor.asText();
        return texto.isBlank() ? null : texto;
    }
}
