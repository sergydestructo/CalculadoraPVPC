package com.sergio.calculadorapvpc.service;

import com.sergio.calculadorapvpc.domain.MesCalculado;
import com.sergio.calculadorapvpc.domain.ResultadoCalculo;
import com.sergio.calculadorapvpc.domain.ResumenMensual;
import com.sergio.calculadorapvpc.exception.MesInvalidoException;
import com.sergio.calculadorapvpc.exception.ServicioPvpcNoDisponibleException;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.stereotype.Service;

/**
 * Calcula el coste estimado del consumo mensual con PVPC y el histórico de los cinco meses anteriores.
 */
@Service
public class CalculadoraService {

    private static final int MESES_HISTORICO = 5;

    private final PvpcService pvpcService;

    public CalculadoraService(PvpcService pvpcService) {
        this.pvpcService = pvpcService;
    }

    public ResultadoCalculo calcular(double consumoKwh, YearMonth mes) {
        if (!Double.isFinite(consumoKwh) || consumoKwh <= 0) {
            throw new MesInvalidoException("El consumo mensual debe ser mayor que cero.");
        }

        // Los seis meses se consultan en paralelo (hilos virtuales) para que la primera
        // carga no espere a seis peticiones HTTP encadenadas.
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<ResumenMensual> futuroActual = executor.submit(() -> pvpcService.obtenerResumen(mes));

            List<Future<ResumenMensual>> futurosHistorico = new ArrayList<>(MESES_HISTORICO);
            for (int mesesAtras = MESES_HISTORICO; mesesAtras >= 1; mesesAtras--) {
                YearMonth mesHistorico = mes.minusMonths(mesesAtras);
                futurosHistorico.add(executor.submit(() -> pvpcService.obtenerResumen(mesHistorico)));
            }

            ResumenMensual actual = esperar(futuroActual);

            List<MesCalculado> historico = new ArrayList<>(MESES_HISTORICO);
            for (int i = 0; i < futurosHistorico.size(); i++) {
                YearMonth mesHistorico = mes.minusMonths(MESES_HISTORICO - i);
                ResumenMensual resumen = esperar(futurosHistorico.get(i));
                historico.add(new MesCalculado(
                        mesHistorico,
                        resumen.precioMedioEurKwh(),
                        coste(consumoKwh, resumen.precioMedioEurKwh()),
                        resumen.fuente()
                ));
            }

            return new ResultadoCalculo(
                    mes,
                    consumoKwh,
                    actual.precioMedioEurKwh(),
                    coste(consumoKwh, actual.precioMedioEurKwh()),
                    actual.fuente(),
                    List.copyOf(historico)
            );
        }
    }

    private ResumenMensual esperar(Future<ResumenMensual> futuro) {
        try {
            return futuro.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ServicioPvpcNoDisponibleException("El cálculo del PVPC se ha interrumpido.", ex);
        } catch (ExecutionException ex) {
            Throwable causa = ex.getCause();
            if (causa instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new ServicioPvpcNoDisponibleException("No se pudo calcular el PVPC.", causa);
        }
    }

    private double coste(double consumoKwh, double precioEurKwh) {
        return consumoKwh * precioEurKwh;
    }
}
