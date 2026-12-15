package com.sergio.calculadorapvpc.service;

import com.sergio.calculadorapvpc.client.EsiosClient;
import com.sergio.calculadorapvpc.config.EsiosProperties;
import com.sergio.calculadorapvpc.config.RelojConfig;
import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import com.sergio.calculadorapvpc.domain.ResumenMensual;
import com.sergio.calculadorapvpc.exception.MesInvalidoException;
import com.sergio.calculadorapvpc.exception.ServicioPvpcNoDisponibleException;
import com.sergio.calculadorapvpc.repository.PvpcPrecioRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Obtiene el precio medio PVPC de un mes.
 *
 * <p>Estrategia:</p>
 * <ol>
 *   <li>Si el mes ya está cacheado en SQLite y está completo, se usa la caché.</li>
 *   <li>Si hay token de ESIOS, se descarga el mes y se guarda en SQLite.</li>
 *   <li>Si ESIOS falla pero hay datos en caché, se usan los datos cacheados.</li>
 *   <li>Si no hay datos, se generan precios DEMO (si está permitido).</li>
 * </ol>
 */
@Service
public class PvpcService {

    private static final Logger log = LoggerFactory.getLogger(PvpcService.class);
    private static final ZoneId ZONA_MADRID = RelojConfig.ZONA_MADRID;
    private static final YearMonth PRIMER_MES_DISPONIBLE = YearMonth.of(2014, 1);

    private final PvpcPrecioRepository repository;
    private final EsiosClient esiosClient;
    private final DemoPriceGenerator demoPriceGenerator;
    private final EsiosProperties properties;
    private final Clock clock;

    public PvpcService(PvpcPrecioRepository repository,
                       EsiosClient esiosClient,
                       DemoPriceGenerator demoPriceGenerator,
                       EsiosProperties properties,
                       Clock clock) {
        this.repository = repository;
        this.esiosClient = esiosClient;
        this.demoPriceGenerator = demoPriceGenerator;
        this.properties = properties;
        this.clock = clock;
    }

    public ResumenMensual obtenerResumen(YearMonth mes) {
        validarMes(mes);
        return resumen(mes, cargarPreciosMes(mes));
    }

    /**
     * Devuelve los precios horarios disponibles en un rango de instantes.
     *
     * <p>Se usa para calcular el coste de un consumo horario: el rango puede empezar y
     * terminar en cualquier momento y cruzar varios meses. Los meses futuros o anteriores
     * a la serie histórica de ESIOS simplemente se omiten, de forma que las horas sin
     * precio se puedan informar al usuario en vez de romper el cálculo.</p>
     */
    public Map<Instant, PrecioPvpc> obtenerPrecios(Instant desde, Instant hasta) {
        if (desde == null || hasta == null || !hasta.isAfter(desde)) {
            return Map.of();
        }

        YearMonth primerMes = YearMonth.from(desde.atZone(ZONA_MADRID));
        YearMonth ultimoMes = YearMonth.from(hasta.minusNanos(1).atZone(ZONA_MADRID));
        YearMonth mesActual = YearMonth.now(clock);

        Map<Instant, PrecioPvpc> precios = new TreeMap<>();
        for (YearMonth mes = primerMes; !mes.isAfter(ultimoMes); mes = mes.plusMonths(1)) {
            if (mes.isBefore(PRIMER_MES_DISPONIBLE) || mes.isAfter(mesActual)) {
                continue;
            }
            try {
                for (PrecioPvpc precio : cargarPreciosMes(mes)) {
                    if (!precio.instante().isBefore(desde) && precio.instante().isBefore(hasta)) {
                        precios.put(precio.instante(), precio);
                    }
                }
            } catch (RuntimeException ex) {
                log.warn("No se pudieron obtener los precios de {}: {}", mes, ex.getMessage());
            }
        }
        return precios;
    }

    private List<PrecioPvpc> cargarPreciosMes(YearMonth mes) {
        List<PrecioPvpc> cacheados = repository.buscarMes(properties.geoId(), mes, ZONA_MADRID);
        boolean mesActual = mes.equals(YearMonth.now(clock));

        if (!mesActual && cacheCompleta(mes, cacheados)) {
            return cacheados;
        }

        if (properties.tokenConfigurado()) {
            try {
                List<PrecioPvpc> remotos = esiosClient.obtenerPreciosMes(mes);
                if (!remotos.isEmpty()) {
                    repository.guardarTodos(properties.geoId(), remotos);
                    return remotos;
                }
                log.warn("ESIOS no devolvió precios para {}", mes);
            } catch (RuntimeException ex) {
                log.warn("No se pudo consultar ESIOS para {}: {}", mes, ex.getMessage());
            }
        }

        if (!cacheados.isEmpty()) {
            return cacheados;
        }

        if (!properties.demoFallback()) {
            throw new ServicioPvpcNoDisponibleException(
                    "No hay datos PVPC disponibles para " + mes + ". Configura un token de ESIOS.");
        }

        log.info("Generando precios DEMO para {}", mes);
        return demoPriceGenerator.generar(mes, clock);
    }

    private void validarMes(YearMonth mes) {
        YearMonth actual = YearMonth.now(clock);
        if (mes.isAfter(actual)) {
            throw new MesInvalidoException("No se pueden calcular meses futuros.");
        }
        if (mes.isBefore(PRIMER_MES_DISPONIBLE)) {
            throw new MesInvalidoException("ESIOS no dispone de datos de PVPC anteriores a enero de 2014.");
        }
    }

    private boolean cacheCompleta(YearMonth mes, List<PrecioPvpc> precios) {
        if (precios.isEmpty()) {
            return false;
        }
        int horasEsperadas = horasDelMes(mes);
        // Se toleran un par de horas por los cambios de hora o pequeños huecos de ESIOS.
        return precios.size() >= Math.max(1, horasEsperadas - 2);
    }

    private int horasDelMes(YearMonth mes) {
        ZonedDateTime inicio = mes.atDay(1).atStartOfDay(ZONA_MADRID);
        ZonedDateTime fin = mes.plusMonths(1).atDay(1).atStartOfDay(ZONA_MADRID);
        return (int) Duration.between(inicio, fin).toHours();
    }

    private ResumenMensual resumen(YearMonth mes, List<PrecioPvpc> precios) {
        if (precios.isEmpty()) {
            throw new ServicioPvpcNoDisponibleException("No hay precios PVPC para " + mes + ".");
        }

        double media = precios.stream()
                .mapToDouble(PrecioPvpc::precioEurKwh)
                .average()
                .orElseThrow();

        String fuente = precios.stream()
                .map(PrecioPvpc::fuente)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("DEMO");

        return new ResumenMensual(mes, media, precios.size(), fuente);
    }
}
