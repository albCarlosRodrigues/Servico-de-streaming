package br.com.streaming.api;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    private final HttpStatus status;
    public ApiException(HttpStatus status, String mensagem) { super(mensagem); this.status = status; }
    public HttpStatus status() { return status; }
}
