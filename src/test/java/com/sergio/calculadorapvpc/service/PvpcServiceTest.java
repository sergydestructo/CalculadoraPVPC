package com.sergio.calculadorapvpc.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sergio.calculadorapvpc.client.EsiosClient;
import com.sergio.calculadorapvpc.config.EsiosProperties;
import com.sergio.calculadorapvpc.domain.PrecioPvpc;
import com.sergio.calculadorapvpc.domain.ResumenMensual;
import com.sergio.calculadorapvpc.exception.MesInvalidoException;
import com.sergio.calculadorapvpc.repository.PvpcPrecioRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PvpcServiceTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), MADRID);

    @Mock
    private PvpcPrecioRepository repository;

    @Mock
    private EsiosClient esiosClient;

    private final DemoPriceGenerator demoPriceGenerator = new DemoPriceGenerator();

    @Test
    void usaPreciosDemoCuandoNoHayToken() {
        EsiosProperties properties = new EsiosProperties(
                "https://api.esios.ree.es", "", 8741L, 1000, true);
        PvpcService service = new PvpcService(repository, esiosClient, demoPriceGenerator, properties, RELOJ);
        YearMonth mes = YearMonth.of(2026, 11);

        when(repository.buscarMes(8741L, mes, MADRID)).thenReturn(List.of());

        ResumenMensual resumen = service.obtenerResumen(mes);

        assertEquals("DEMO", resumen.fuente());
        assertEquals(720, resumen.numeroPrecios());
        verify(esiosClient, never()).obtenerPreciosMes(any());
    }

    @Test
    void guardaEnCacheLosPreciosDeEsios() {
        EsiosProperties properties = new EsiosProperties(
                "https://api.esios.ree.es", "token-de-prueba", 8741L, 1000, true);
        PvpcService service = new PvpcService(repository, esiosClient, demoPriceGenerator, properties, RELOJ);
        YearMonth mes = YearMonth.of(2026, 11);
        List<PrecioPvpc> precios = List.of(
                new PrecioPvpc(Instant.parse("2026-11-01T00:00:00Z"), 0.10, "ESIOS"),
                new PrecioPvpc(Instant.parse("2026-11-01T01:00:00Z"), 0.20, "ESIOS")
        );

        when(repository.buscarMes(8741L, mes, MADRID)).thenReturn(List.of());
        when(esiosClient.obtenerPreciosMes(mes)).thenReturn(precios);

        ResumenMensual resumen = service.obtenerResumen(mes);

        assertEquals("ESIOS", resumen.fuente());
        assertEquals(0.15, resumen.precioMedioEurKwh(), 1e-9);
        verify(repository).guardarTodos(eq(8741L), eq(precios));
    }

    @Test
    void rechazaMesesFuturos() {
        EsiosProperties properties = new EsiosProperties(
                "https://api.esios.ree.es", "", 8741L, 1000, true);
        PvpcService service = new PvpcService(repository, esiosClient, demoPriceGenerator, properties, RELOJ);

        MesInvalidoException excepcion = org.junit.jupiter.api.Assertions.assertThrows(
                MesInvalidoException.class,
                () -> service.obtenerResumen(YearMonth.of(2027, 1)));

        assertEquals("No se pueden calcular meses futuros.", excepcion.getMessage());
    }
}
