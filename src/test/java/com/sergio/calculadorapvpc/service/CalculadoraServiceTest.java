package com.sergio.calculadorapvpc.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sergio.calculadorapvpc.domain.MesCalculado;
import com.sergio.calculadorapvpc.domain.ResultadoCalculo;
import com.sergio.calculadorapvpc.domain.ResumenMensual;
import com.sergio.calculadorapvpc.exception.MesInvalidoException;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CalculadoraServiceTest {

    @Mock
    private PvpcService pvpcService;

    @InjectMocks
    private CalculadoraService calculadoraService;

    @Test
    void calculaElCosteYLosCincoMesesAnteriores() {
        when(pvpcService.obtenerResumen(any())).thenAnswer(invocacion -> {
            YearMonth mes = invocacion.getArgument(0);
            return new ResumenMensual(mes, 0.10, 720, "ESIOS");
        });

        ResultadoCalculo resultado = calculadoraService.calcular(300, YearMonth.of(2026, 11));

        assertEquals(30.0, resultado.costeEur(), 1e-9);
        assertEquals(0.10, resultado.precioMedioEurKwh(), 1e-9);
        assertEquals(5, resultado.historico().size());

        MesCalculado primero = resultado.historico().get(0);
        MesCalculado ultimo = resultado.historico().get(4);
        assertEquals(YearMonth.of(2026, 6), primero.mes());
        assertEquals(YearMonth.of(2026, 10), ultimo.mes());
        assertEquals(30.0, primero.costeEur(), 1e-9);

        verify(pvpcService, times(6)).obtenerResumen(any());
    }

    @Test
    void rechazaConsumoCeroSinConsultarPrecios() {
        assertThrows(MesInvalidoException.class,
                () -> calculadoraService.calcular(0, YearMonth.of(2026, 11)));

        verifyNoInteractions(pvpcService);
    }

    @Test
    void rechazaConsumoNegativo() {
        assertThrows(MesInvalidoException.class,
                () -> calculadoraService.calcular(-10, YearMonth.of(2026, 11)));
    }
}
