package com.sergio.calculadorapvpc.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Utilidades de presentación compartidas por los DTO de la API.
 */
public final class Formato {

    private static final Locale LOCALE_ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter FORMATO_MES =
            DateTimeFormatter.ofPattern("MMM yyyy", LOCALE_ES);
    private static final DateTimeFormatter FORMATO_DIA =
            DateTimeFormatter.ofPattern("d MMM yyyy", LOCALE_ES);
    private static final DateTimeFormatter FORMATO_DIA_HORA =
            DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", LOCALE_ES);

    private Formato() {
    }

    public static String etiquetaMes(YearMonth mes) {
        String texto = mes.atDay(1).format(FORMATO_MES);
        if (texto.isEmpty()) {
            return texto;
        }
        return texto.substring(0, 1).toUpperCase(LOCALE_ES) + texto.substring(1);
    }

    public static String etiquetaDia(LocalDate dia) {
        return dia.format(FORMATO_DIA);
    }

    public static String etiquetaDiaHora(ZonedDateTime instante) {
        return instante.format(FORMATO_DIA_HORA);
    }

    public static double redondear(double valor, int decimales) {
        return BigDecimal.valueOf(valor)
                .setScale(decimales, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
