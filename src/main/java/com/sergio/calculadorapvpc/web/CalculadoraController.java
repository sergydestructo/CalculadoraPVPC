package com.sergio.calculadorapvpc.web;

import com.sergio.calculadorapvpc.config.EsiosProperties;
import com.sergio.calculadorapvpc.exception.MesInvalidoException;
import com.sergio.calculadorapvpc.service.CalculadoraService;
import com.sergio.calculadorapvpc.web.dto.CalculoResponse;
import com.sergio.calculadorapvpc.web.dto.EstadoResponse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Validated
public class CalculadoraController {

    private final CalculadoraService calculadoraService;
    private final EsiosProperties esiosProperties;
    private final Clock clock;

    public CalculadoraController(CalculadoraService calculadoraService,
                                 EsiosProperties esiosProperties,
                                 Clock clock) {
        this.calculadoraService = calculadoraService;
        this.esiosProperties = esiosProperties;
        this.clock = clock;
    }

    @GetMapping("/calcular")
    public CalculoResponse calcular(
            @RequestParam
            @DecimalMin(value = "0.01", message = "El consumo mensual debe ser mayor que cero.")
            @DecimalMax(value = "100000", message = "El consumo mensual no puede superar los 100000 kWh.")
            double consumoKwh,
            @RequestParam(required = false) String mes) {

        YearMonth mesCalculo = (mes == null || mes.isBlank())
                ? YearMonth.now(clock)
                : parsearMes(mes);

        return CalculoResponse.desde(calculadoraService.calcular(consumoKwh, mesCalculo));
    }

    @GetMapping("/estado")
    public EstadoResponse estado() {
        return new EstadoResponse(
                esiosProperties.tokenConfigurado() ? "ESIOS" : "DEMO",
                esiosProperties.tokenConfigurado(),
                esiosProperties.geoId()
        );
    }

    private YearMonth parsearMes(String mes) {
        try {
            return YearMonth.parse(mes);
        } catch (DateTimeParseException ex) {
            throw new MesInvalidoException("El mes debe tener el formato AAAA-MM, por ejemplo 2026-11.");
        }
    }
}
