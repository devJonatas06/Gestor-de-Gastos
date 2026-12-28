package com.gastos.shared;

import org.springframework.http.HttpStatus;

/** Regra de negócio violada. {@code detail} é o texto em pt-BR que a interface mostra. */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public BusinessException(HttpStatus status, String code, String detail) {
        super(detail);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
