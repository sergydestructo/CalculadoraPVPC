package com.sergio.calculadorapvpc.exception;

public class DatosEsiosInvalidosException extends RuntimeException {

    public DatosEsiosInvalidosException(String mensaje) {
        super(mensaje);
    }

    public DatosEsiosInvalidosException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
