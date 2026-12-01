package com.sergio.calculadorapvpc.exception;

public class ServicioPvpcNoDisponibleException extends RuntimeException {

    public ServicioPvpcNoDisponibleException(String mensaje) {
        super(mensaje);
    }

    public ServicioPvpcNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
