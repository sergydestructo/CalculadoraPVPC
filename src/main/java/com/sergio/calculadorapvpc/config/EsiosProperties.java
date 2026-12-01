package com.sergio.calculadorapvpc.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de acceso a la API pública de ESIOS.
 *
 * @param baseUrl      URL base de la API.
 * @param token        token personal de ESIOS. Si está vacío se usa el modo DEMO.
 * @param geoId        identificador de la zona geográfica. 8741 = Península.
 * @param timeoutMs    tiempo máximo de espera de las peticiones HTTP.
 * @param demoFallback si es true, se generan precios simulados cuando ESIOS no responde.
 */
@ConfigurationProperties(prefix = "esios.api")
public record EsiosProperties(
        String baseUrl,
        String token,
        long geoId,
        int timeoutMs,
        boolean demoFallback
) {

    public boolean tokenConfigurado() {
        return token != null && !token.isBlank();
    }
}
