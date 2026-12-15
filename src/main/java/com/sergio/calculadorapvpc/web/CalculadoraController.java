package com.sergio.calculadorapvpc.web;

import com.sergio.calculadorapvpc.config.EsiosProperties;
import com.sergio.calculadorapvpc.exception.CsvInvalidoException;
import com.sergio.calculadorapvpc.exception.MesInvalidoException;
import com.sergio.calculadorapvpc.service.CalculadoraService;
import com.sergio.calculadorapvpc.service.ConsumoCsvService;
import com.sergio.calculadorapvpc.web.dto.CalculoCsvResponse;
import com.sergio.calculadorapvpc.web.dto.CalculoResponse;
import com.sergio.calculadorapvpc.web.dto.EstadoResponse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.io.IOException;
import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
@Validated
public class CalculadoraController {

    private final CalculadoraService calculadoraService;
    private final ConsumoCsvService consumoCsvService;
    private final EsiosProperties esiosProperties;
    private final Clock clock;

    public CalculadoraController(CalculadoraService calculadoraService,
                                 ConsumoCsvService consumoCsvService,
                                 EsiosProperties esiosProperties,
                                 Clock clock) {
        this.calculadoraService = calculadoraService;
        this.consumoCsvService = consumoCsvService;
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

    @PostMapping(path = "/calcular-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CalculoCsvResponse calcularCsv(@RequestParam("archivo") MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new CsvInvalidoException("Selecciona un archivo CSV con el consumo horario.");
        }

        String nombre = archivo.getOriginalFilename();
        if (nombre != null && !nombre.isBlank()) {
            String minusculas = nombre.toLowerCase(Locale.ROOT);
            if (!minusculas.endsWith(".csv") && !minusculas.endsWith(".txt")) {
                throw new CsvInvalidoException("El archivo debe tener extensión .csv.");
            }
        } else {
            nombre = "consumo.csv";
        }

        try {
            return CalculoCsvResponse.desde(consumoCsvService.calcular(nombre, archivo.getBytes()));
        } catch (IOException ex) {
            throw new CsvInvalidoException("No se pudo leer el archivo CSV.");
        }
    }

    private YearMonth parsearMes(String mes) {
        try {
            return YearMonth.parse(mes);
        } catch (DateTimeParseException ex) {
            throw new MesInvalidoException("El mes debe tener el formato AAAA-MM, por ejemplo 2026-11.");
        }
    }
}
