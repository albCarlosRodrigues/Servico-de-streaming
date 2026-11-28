package br.com.streaming.api;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.util.Map;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(ApiException.class)
    ResponseEntity<?> regra(ApiException erro) { return ResponseEntity.status(erro.status()).body(Map.of("mensagem", erro.getMessage())); }
    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    ResponseEntity<?> entrada(Exception erro) { return ResponseEntity.badRequest().body(Map.of("mensagem", "Dados invalidos. Confira os campos, tipos e limites documentados.")); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<?> conflito(DataIntegrityViolationException erro) { return ResponseEntity.status(409).body(Map.of("mensagem", "Dados em conflito com um registro existente.")); }
}
