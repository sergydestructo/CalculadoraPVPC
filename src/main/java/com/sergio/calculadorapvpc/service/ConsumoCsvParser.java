package com.sergio.calculadorapvpc.service;

import com.sergio.calculadorapvpc.config.RelojConfig;
import com.sergio.calculadorapvpc.domain.ConsumoHorario;
import com.sergio.calculadorapvpc.exception.CsvInvalidoException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * Lee un CSV con una fila por hora y dos columnas: fecha/hora y consumo en kWh.
 *
 * <p>El parser es deliberadamente tolerante porque los archivos reales no siempre salen
 * de la misma herramienta:</p>
 * <ul>
 *   <li>acepta coma, punto y coma o tabulador como separador, y coma o punto decimal;</li>
 *   <li>ignora el BOM UTF-8, líneas vacías y comentarios que empiezan por {@code #};</li>
 *   <li>permite cabecera o archivos sin ella;</li>
 *   <li>admite fechas ISO con desplazamiento ({@code 2026-01-01T00:00:00+01:00}) o sin él
 *       ({@code 2026-01-01 00:00:00}), en ese caso se interpretan en la zona de Madrid;</li>
 *   <li>no exige que el rango empiece el día 1 a las 00:00 ni que sea un mes completo.</li>
 * </ul>
 *
 * <p>Los instantes se redondean hacia abajo a la hora en punto, porque los precios PVPC
 * son horarios. Si el archivo trae dos filas para la misma hora (por ejemplo, horas
 * locales repetidas en el cambio de hora de octubre) sus consumos se suman.</p>
 */
@Component
public class ConsumoCsvParser {

    private static final ZoneId ZONA_MADRID = RelojConfig.ZONA_MADRID;
    private static final int MAX_FILAS = 10_000;
    private static final int MAX_ERRORES = 6;
    private static final Duration DURACION_MAXIMA = Duration.ofDays(367);
    private static final double CONSUMO_MAXIMO_HORA = 100_000;

    private static final List<DateTimeFormatter> FORMATOS_LOCALES = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            new DateTimeFormatterBuilder()
                    .appendPattern("yyyy-MM-dd HH:mm")
                    .optionalStart().appendPattern(":ss").optionalEnd()
                    .toFormatter(Locale.ROOT),
            new DateTimeFormatterBuilder()
                    .appendPattern("d/M/yyyy H:mm")
                    .optionalStart().appendPattern(":ss").optionalEnd()
                    .toFormatter(Locale.ROOT),
            new DateTimeFormatterBuilder()
                    .appendPattern("d-M-yyyy H:mm")
                    .optionalStart().appendPattern(":ss").optionalEnd()
                    .toFormatter(Locale.ROOT)
    );

    public List<ConsumoHorario> parsear(byte[] contenido) {
        if (contenido == null || contenido.length == 0) {
            throw new CsvInvalidoException("El archivo CSV está vacío.");
        }

        String texto = new String(contenido, StandardCharsets.UTF_8);
        if (!texto.isEmpty() && texto.charAt(0) == '\uFEFF') {
            texto = texto.substring(1);
        }

        String[] lineas = texto.split("\\R", -1);
        int indicePrimera = primeraLineaConContenido(lineas);
        if (indicePrimera < 0) {
            throw new CsvInvalidoException("El archivo CSV no contiene filas de datos.");
        }

        char delimitador = detectarDelimitador(lineas, indicePrimera);
        String[] cabecera = dividir(lineas[indicePrimera], delimitador);
        int columnaFecha = 0;
        int columnaConsumo = 1;
        int inicioDatos = indicePrimera;

        if (pareceCabecera(cabecera)) {
            columnaFecha = buscarColumna(cabecera, "fecha", "date", "hora", "datetime", "timestamp", "dia", "día");
            columnaConsumo = buscarColumna(cabecera, "consumo", "consumption", "kwh", "energia", "energía", "energy");

            if (columnaFecha < 0) {
                columnaFecha = 0;
            }
            if (columnaConsumo < 0) {
                columnaConsumo = 1;
            }
            if (columnaFecha == columnaConsumo) {
                throw new CsvInvalidoException(
                        "La cabecera debe tener una columna de fecha/hora y otra de consumo en kWh.");
            }
            inicioDatos = indicePrimera + 1;
        }

        if (cabecera.length <= Math.max(columnaFecha, columnaConsumo)) {
            throw new CsvInvalidoException(
                    "Cada fila del CSV debe contener la fecha/hora y el consumo en kWh separados por "
                            + describirDelimitador(delimitador) + ".");
        }

        Map<Instant, Double> consumos = new LinkedHashMap<>();
        List<String> errores = new ArrayList<>();
        int filasDatos = 0;

        for (int i = inicioDatos; i < lineas.length && errores.size() < MAX_ERRORES; i++) {
            String linea = lineas[i].trim();
            if (linea.isEmpty() || linea.startsWith("#")) {
                continue;
            }

            filasDatos++;
            if (filasDatos > MAX_FILAS) {
                throw new CsvInvalidoException(
                        "El CSV tiene más de " + MAX_FILAS + " filas. Sube un periodo inferior a un año.");
            }

            String[] campos = dividir(linea, delimitador);
            int necesario = Math.max(columnaFecha, columnaConsumo);
            if (campos.length <= necesario) {
                errores.add("Línea " + (i + 1) + ": faltan columnas.");
                continue;
            }

            Instant instante = null;
            try {
                instante = parsearInstante(campos[columnaFecha]);
            } catch (DateTimeParseException ex) {
                errores.add("Línea " + (i + 1) + ": fecha/hora no válida \"" + recortar(campos[columnaFecha]) + "\".");
            }

            double consumo = Double.NaN;
            boolean consumoParseado = true;
            try {
                consumo = parsearNumero(campos[columnaConsumo]);
            } catch (NumberFormatException ex) {
                consumoParseado = false;
                errores.add("Línea " + (i + 1) + ": consumo no válido \"" + recortar(campos[columnaConsumo]) + "\".");
            }

            if (consumoParseado && !Double.isFinite(consumo)) {
                errores.add("Línea " + (i + 1) + ": el consumo debe ser un número finito.");
            }

            if (instante == null || !Double.isFinite(consumo)) {
                continue;
            }
            if (consumo < 0 || consumo > CONSUMO_MAXIMO_HORA) {
                errores.add("Línea " + (i + 1) + ": el consumo debe estar entre 0 y "
                        + (long) CONSUMO_MAXIMO_HORA + " kWh.");
                continue;
            }

            // Los precios PVPC son horarios: cualquier minuto dentro de la hora se asigna a esa hora.
            Instant hora = instante.truncatedTo(ChronoUnit.HOURS);
            consumos.merge(hora, consumo, Double::sum);
        }

        if (!errores.isEmpty()) {
            throw new CsvInvalidoException("No se pudo interpretar el CSV:\n" + String.join("\n", errores));
        }

        if (consumos.isEmpty()) {
            throw new CsvInvalidoException("El CSV no contiene ninguna fila con fecha y consumo válidos.");
        }

        TreeMap<Instant, Double> ordenados = new TreeMap<>(consumos);
        double total = ordenados.values().stream().mapToDouble(Double::doubleValue).sum();
        if (total <= 0) {
            throw new CsvInvalidoException("El consumo total del CSV debe ser mayor que cero.");
        }

        Instant desde = ordenados.firstKey();
        Instant hasta = ordenados.lastKey().plus(1, ChronoUnit.HOURS);
        if (Duration.between(desde, hasta).compareTo(DURACION_MAXIMA) > 0) {
            throw new CsvInvalidoException(
                    "El CSV cubre más de un año. Sube un archivo con un periodo máximo de 366 días.");
        }

        List<ConsumoHorario> resultado = new ArrayList<>(ordenados.size());
        ordenados.forEach((hora, consumo) -> resultado.add(new ConsumoHorario(hora, consumo)));
        return List.copyOf(resultado);
    }

    private int primeraLineaConContenido(String[] lineas) {
        for (int i = 0; i < lineas.length; i++) {
            String linea = lineas[i].replace("\uFEFF", "").trim();
            if (!linea.isEmpty() && !linea.startsWith("#")) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Elige el separador probando los habituales y quedándose con el primero que aparece
     * el mismo número de veces (fuera de comillas) en todas las líneas. Así una coma
     * decimal no se confunde con el separador de columnas de un CSV con punto y coma.
     */
    private char detectarDelimitador(String[] lineas, int indicePrimera) {
        char[] candidatos = {';', '\t', ','};

        for (char candidato : candidatos) {
            int repeticiones = -1;
            boolean valido = true;
            int revisadas = 0;

            for (int i = indicePrimera; i < lineas.length && revisadas < 10; i++) {
                String linea = lineas[i].replace("\uFEFF", "").trim();
                if (linea.isEmpty() || linea.startsWith("#")) {
                    continue;
                }

                int conteo = contarFueraDeComillas(linea, candidato);
                if (conteo == 0) {
                    valido = false;
                    break;
                }
                if (repeticiones < 0) {
                    repeticiones = conteo;
                } else if (conteo != repeticiones) {
                    valido = false;
                    break;
                }
                revisadas++;
            }

            if (valido && repeticiones > 0) {
                return candidato;
            }
        }

        throw new CsvInvalidoException(
                "No se ha encontrado un separador de columnas. Usa coma, punto y coma o tabulador.");
    }

    private int contarFueraDeComillas(String texto, char caracter) {
        int total = 0;
        boolean entreComillas = false;
        for (int i = 0; i < texto.length(); i++) {
            char actual = texto.charAt(i);
            if (actual == '"') {
                entreComillas = !entreComillas;
            } else if (actual == caracter && !entreComillas) {
                total++;
            }
        }
        return total;
    }

    private String describirDelimitador(char delimitador) {
        return switch (delimitador) {
            case ';' -> "punto y coma";
            case '\t' -> "tabulador";
            default -> "coma";
        };
    }

    private boolean pareceCabecera(String[] campos) {
        if (campos.length == 0) {
            return false;
        }
        String primero = campos[0].replace("\"", "").trim();
        if (primero.isEmpty()) {
            return false;
        }
        char inicial = primero.charAt(0);
        // Un dato empieza por un dígito (año o día); una cabecera, por una letra.
        return !Character.isDigit(inicial);
    }

    private int buscarColumna(String[] cabecera, String... nombres) {
        for (int i = 0; i < cabecera.length; i++) {
            String celda = cabecera[i].replace("\"", "").trim().toLowerCase(Locale.ROOT);
            for (String nombre : nombres) {
                if (celda.contains(nombre)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private Instant parsearInstante(String campo) {
        String valor = campo.replace("\"", "").trim();
        if (valor.isEmpty()) {
            throw new DateTimeParseException("Fecha vacía", valor, 0);
        }

        try {
            return OffsetDateTime.parse(valor).toInstant();
        } catch (DateTimeParseException ignored) {
            // Se prueban los siguientes formatos.
        }
        try {
            return Instant.parse(valor);
        } catch (DateTimeParseException ignored) {
            // Sin zona explícita.
        }
        try {
            return ZonedDateTime.parse(valor).toInstant();
        } catch (DateTimeParseException ignored) {
            // Sin zona explícita.
        }

        String normalizado = valor.replaceFirst("^(\\d{4}-\\d{2}-\\d{2})\\s+", "$1T");
        if (!normalizado.equals(valor)) {
            try {
                return OffsetDateTime.parse(normalizado).toInstant();
            } catch (DateTimeParseException ignored) {
                // La fecha con espacio tampoco traía zona horaria.
            }
        }

        for (DateTimeFormatter formato : FORMATOS_LOCALES) {
            try {
                LocalDateTime local = LocalDateTime.parse(normalizado, formato);
                // ZonedDateTime resuelve los cambios de hora: en primavera adelanta la hora
                // inexistente y en otoño elige la primera de las dos horas repetidas.
                return local.atZone(ZONA_MADRID).toInstant();
            } catch (DateTimeParseException ignored) {
                // Se prueba el siguiente formato.
            }
        }

        throw new DateTimeParseException("Formato de fecha no reconocido", valor, 0);
    }

    private double parsearNumero(String campo) {
        String valor = campo.replace("\"", "").trim().replace(" ", "");
        if (valor.isEmpty()) {
            throw new NumberFormatException("Valor vacío");
        }
        if (valor.contains(",") && valor.contains(".")) {
            // Formato 1.234,56: el punto separa miles y la coma los decimales.
            valor = valor.replace(".", "").replace(",", ".");
        } else if (valor.contains(",")) {
            valor = valor.replace(",", ".");
        }
        return Double.parseDouble(valor);
    }

    private String[] dividir(String linea, char separador) {
        List<String> campos = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean entreComillas = false;

        for (int i = 0; i < linea.length(); i++) {
            char caracter = linea.charAt(i);
            if (caracter == '"') {
                if (entreComillas && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    actual.append('"');
                    i++;
                } else {
                    entreComillas = !entreComillas;
                }
            } else if (caracter == separador && !entreComillas) {
                campos.add(actual.toString());
                actual.setLength(0);
            } else {
                actual.append(caracter);
            }
        }
        campos.add(actual.toString());
        return campos.toArray(String[]::new);
    }

    private String recortar(String valor) {
        String limpio = valor.trim();
        return limpio.length() <= 30 ? limpio : limpio.substring(0, 27) + "…";
    }
}
