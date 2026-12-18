package com.centralatendimento.integration.whatsapp;

import com.centralatendimento.exception.Problema;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GraphTest {
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer http = MockRestServiceServer.bindTo(builder).build();
    private final Graph graph = new Graph("real", "v99.0", "123", "token-ficticio", "verificar", "segredo", new JsonMapper(), builder.build());

    @Test void assinaturaValidaSomenteParaOsBytesOriginais() throws Exception {
        byte[] corpo = "{ \"entry\": [] }".getBytes(StandardCharsets.UTF_8);
        Mac hmac = Mac.getInstance("HmacSHA256");
        hmac.init(new SecretKeySpec("segredo".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String assinatura = "sha256=" + HexFormat.of().formatHex(hmac.doFinal(corpo));
        assertDoesNotThrow(() -> graph.verificar(corpo, assinatura));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(Problema.class, () -> graph.verificar(new byte[0], assinatura)).status());
        assertThrows(Problema.class, () -> graph.verificar(corpo, null));
    }

    @Test void desafioConfereModoTokenEIntegracaoDesativada() {
        assertEquals("108", graph.desafio("subscribe", "verificar", "108"));
        assertThrows(Problema.class, () -> graph.desafio("subscribe", "outro", "108"));
        Graph desligado = new Graph("disabled", "", "", "", "", "", new JsonMapper(), builder.build());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(Problema.class, desligado::exigirAtivo).status());
    }

    @Test void respostaHttpVinculaIdSemConfirmarEntrega() {
        http.expect(requestTo("https://graph.facebook.com/v99.0/123/messages"))
                .andExpect(method(HttpMethod.POST)).andExpect(header("Authorization", "Bearer token-ficticio"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.ficticio\"}]}", MediaType.APPLICATION_JSON));
        Graph.Resultado resultado = graph.enviar("15550101", "Olá", "callback", null, null, null);
        assertEquals("wamid.ficticio", resultado.id());
        assertNull(resultado.falha());
        http.verify();
    }

    @Test void erroTemporarioNaoProvocaReenvioAutomatico() {
        http.expect(requestTo("https://graph.facebook.com/v99.0/123/messages")).andRespond(withServerError());
        var resultado = graph.enviar("15550101", "Olá", "callback", null, null, null);
        assertNull(resultado.id());
        assertTrue(resultado.falha().incerta());
        http.verify();
    }

    @Test void erro429EIdentificadoComoRejeicao() {
        http.expect(requestTo("https://graph.facebook.com/v99.0/123/messages")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertFalse(graph.enviar("15550101", "Olá", "callback", null, null, null).falha().incerta());
        http.verify();
    }

    @Test void documentoUsaUploadEEnviaPorIdentificador() {
        var arquivo = new ByteArrayResource(new byte[]{1, 2, 3});
        http.expect(requestTo("https://graph.facebook.com/v99.0/123/media"))
                .andExpect(method(HttpMethod.POST)).andExpect(header("Authorization", "Bearer token-ficticio"))
                .andExpect(header("Content-Type", org.hamcrest.Matchers.startsWith("multipart/form-data")))
                .andRespond(withSuccess("{\"id\":\"456\"}", MediaType.APPLICATION_JSON));
        http.expect(requestTo("https://graph.facebook.com/v99.0/123/messages"))
                .andExpect(jsonPath("$.type").value("document"))
                .andExpect(jsonPath("$.document.id").value("456"))
                .andExpect(jsonPath("$.document.filename").value("teste.pdf"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.documento\"}]}", MediaType.APPLICATION_JSON));
        var resultado = graph.enviar("15550101", "Legenda", "callback", arquivo, "teste.pdf", "application/pdf");
        assertEquals("wamid.documento", resultado.id());
        http.verify();
    }

    @Test void midiaUsaAutorizacaoNosDoisPedidos() {
        String url = "https://lookaside.fbsbx.com/whatsapp";
        http.expect(requestTo("https://graph.facebook.com/v99.0/456?phone_number_id=123"))
                .andExpect(header("Authorization", "Bearer token-ficticio"))
                .andRespond(withSuccess("{\"url\":\"" + url + "\"}", MediaType.APPLICATION_JSON));
        http.expect(requestTo(url)).andExpect(header("Authorization", "Bearer token-ficticio"))
                .andRespond(withSuccess(new byte[]{1, 2, 3}, MediaType.IMAGE_PNG));
        assertArrayEquals(new byte[]{1, 2, 3}, graph.baixar("456"));
        http.verify();
    }

    @Test void destinoDeMidiaPermiteSomenteHostsConhecidos() {
        assertEquals("lookaside.fbsbx.com", Graph.destinoMidia("https://lookaside.fbsbx.com/whatsapp").getHost());
        assertThrows(IllegalArgumentException.class, () -> Graph.destinoMidia("https://lookaside.fbsbx.com.example.test/arquivo"));
        assertThrows(IllegalArgumentException.class, () -> Graph.destinoMidia("http://lookaside.fbsbx.com/arquivo"));
    }
}
