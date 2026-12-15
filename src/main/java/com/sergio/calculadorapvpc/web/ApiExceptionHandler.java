package com.sergio.calculadorapvpc.web;

import com.sergio.calculadorapvpc.exception.CsvInvalidoException;
import com.sergio.calculadorapvpc.exception.MesInvalidoException;
import com.sergio.calculadorapvpc.exception.ServicioPvpcNoDisponibleException;
import com.sergio.calculadorapvpc.web.dto.ApiError;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MesInvalidoException.class)
    public ResponseEntity<ApiError> manejarMesInvalido(MesInvalidoException ex) {
        return ResponseEntity.badRequest().body(new ApiError(ex.getMessage()));
    }

    @ExceptionHandler(CsvInvalidoException.class)
    public ResponseEntity<ApiError> manejarCsvInvalido(CsvInvalidoException ex) {
        return ResponseEntity.badRequest().body(new ApiError(ex.getMessage()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> manejarArchivoDemasiadoGrande(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(new ApiError("El archivo supera el tamaño máximo permitido (5 MB)."));
    }

    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    public ResponseEntity<ApiError> manejarArchivoFaltante(Exception ex) {
        return ResponseEntity.badRequest()
                .body(new ApiError("Adjunta el archivo CSV en el campo \"archivo\"."));
    }

    @ExceptionHandler(ServicioPvpcNoDisponibleException.class)
    public ResponseEntity<ApiError> manejarServicioNoDisponible(ServicioPvpcNoDisponibleException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiError(ex.getMessage()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> manejarValidacion(ConstraintViolationException ex) {
        String mensaje = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .sorted()
                .collect(Collectors.joining(" "));
        return ResponseEntity.badRequest().body(new ApiError(mensaje));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ApiError> manejarParametroInvalido(Exception ex) {
        if (ex instanceof MissingServletRequestParameterException parametro
                && "archivo".equals(parametro.getParameterName())) {
            return ResponseEntity.badRequest()
                    .body(new ApiError("Adjunta el archivo CSV en el campo \"archivo\"."));
        }
        return ResponseEntity.badRequest()
                .body(new ApiError("Parámetros no válidos. Indica el consumo en kWh y, si quieres, el mes en formato AAAA-MM."));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> manejarRecursoNoEncontrado(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError("El recurso solicitado no existe."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> manejarErrorInesperado(Exception ex) {
        log.error("Error inesperado en la API", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("Ha ocurrido un error inesperado. Inténtalo de nuevo."));
    }
}
