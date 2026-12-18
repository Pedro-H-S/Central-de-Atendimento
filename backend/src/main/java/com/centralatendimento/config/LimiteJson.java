package com.centralatendimento.config;

import com.centralatendimento.exception.Problema;
import java.io.*;
import java.lang.reflect.Type;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

@ControllerAdvice
public class LimiteJson extends RequestBodyAdviceAdapter {
    private static final int LIMITE = 32 * 1024;

    @Override
    public boolean supports(MethodParameter parametro, Type tipo, Class<? extends HttpMessageConverter<?>> conversor) {
        return true;
    }

    @Override
    public HttpInputMessage beforeBodyRead(HttpInputMessage entrada, MethodParameter parametro, Type tipo,
                                           Class<? extends HttpMessageConverter<?>> conversor) throws IOException {
        MediaType mime = entrada.getHeaders().getContentType();
        if (mime == null || !(MediaType.APPLICATION_JSON.isCompatibleWith(mime) || mime.getSubtype().endsWith("+json"))) {
            return entrada;
        }
        if (entrada.getHeaders().getContentLength() > LIMITE) throw excedido();
        byte[] bytes = entrada.getBody().readNBytes(LIMITE + 1);
        if (bytes.length > LIMITE) throw excedido();
        return new HttpInputMessage() {
            @Override public InputStream getBody() { return new ByteArrayInputStream(bytes); }
            @Override public HttpHeaders getHeaders() { return entrada.getHeaders(); }
        };
    }

    private Problema excedido() {
        return new Problema(HttpStatus.CONTENT_TOO_LARGE, "Dados JSON acima do limite de 32 KiB.");
    }
}
