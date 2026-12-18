package com.centralatendimento.exception;

import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class ErrosApi {
    @ExceptionHandler(Problema.class)
    ResponseEntity<Map<String, String>> problema(Problema e) {
        return resposta(e.status(), e.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class,
            HandlerMethodValidationException.class, HttpMessageNotReadableException.class,
            ServletRequestBindingException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Map<String, String>> invalidos() {
        return resposta(HttpStatus.BAD_REQUEST, "Revise os dados informados e os limites dos campos.");
    }

    @ExceptionHandler({DataIntegrityViolationException.class, PessimisticLockingFailureException.class, OptimisticLockingFailureException.class})
    ResponseEntity<Map<String, String>> conflito() {
        return resposta(HttpStatus.CONFLICT, "Registro duplicado ou alteração concorrente. Atualize e tente novamente.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, String>> tamanho() {
        return resposta(HttpStatus.CONTENT_TOO_LARGE, "Arquivo acima do limite de 5 MB.");
    }

    private ResponseEntity<Map<String, String>> resposta(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(Map.of("mensagem", mensagem));
    }
}
