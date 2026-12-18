package com.centralatendimento.integration.whatsapp;

import com.centralatendimento.exception.Problema;
import com.centralatendimento.service.Anexos;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.*;
import tools.jackson.databind.*;

@Component
public class Graph {
    public record Falha(boolean incerta, String mensagem) {}
    public record Resultado(String id, Falha falha) {}
    private final boolean habilitado;
    private final String phoneId;
    private final String accessToken;
    private final String verifyToken;
    private final String appSecret;
    private final String base;
    private final RestClient http;
    private final ObjectMapper json;

    @org.springframework.beans.factory.annotation.Autowired
    public Graph(@Value("${app.whatsapp.mode}") String modo, @Value("${app.whatsapp.version}") String versao,
                 @Value("${app.whatsapp.phone-id}") String phoneId, @Value("${app.whatsapp.access-token}") String accessToken,
                 @Value("${app.whatsapp.verify-token}") String verifyToken, @Value("${app.whatsapp.app-secret}") String appSecret,
                 ObjectMapper json) {
        this(modo, versao, phoneId, accessToken, verifyToken, appSecret, json, cliente());
    }

    Graph(String modo, String versao, String phoneId, String accessToken, String verifyToken, String appSecret,
          ObjectMapper json, RestClient http) {
        if (!List.of("disabled", "real").contains(modo)) throw new IllegalStateException("WHATSAPP_MODE inválido.");
        this.habilitado = modo.equals("real");
        if (habilitado && (!versao.matches("v[0-9]+\\.[0-9]+") || !phoneId.matches("[0-9]{1,32}")
                || accessToken.isBlank() || verifyToken.isBlank() || appSecret.isBlank()))
            throw new IllegalStateException("Configuração do WhatsApp incompleta.");
        this.phoneId = phoneId;
        this.accessToken = accessToken;
        this.verifyToken = verifyToken;
        this.appSecret = appSecret;
        this.base = "https://graph.facebook.com/" + versao + "/";
        this.http = http;
        this.json = json;
    }

    private static RestClient cliente() {
        var fabrica = new SimpleClientHttpRequestFactory() {
            @Override protected void prepareConnection(HttpURLConnection c, String metodo) throws IOException {
                super.prepareConnection(c, metodo);
                c.setInstanceFollowRedirects(false);
            }
        };
        fabrica.setConnectTimeout(4000);
        fabrica.setReadTimeout(8000);
        return RestClient.builder().requestFactory(fabrica).build();
    }

    public boolean habilitado() { return habilitado; }
    public boolean mesmoNumero(String id) { return habilitado && phoneId.equals(id); }
    public void exigirAtivo() { if (!habilitado) throw Problema.ausente(); }

    public String desafio(String modo, String token, String valor) {
        exigirAtivo();
        if (!"subscribe".equals(modo) || token == null || !igual(verifyToken, token) || valor == null || !valor.matches("[0-9]{1,32}"))
            throw Problema.proibido();
        return valor;
    }

    public void verificar(byte[] corpo, String assinatura) {
        exigirAtivo();
        if (assinatura == null || !assinatura.matches("sha256=[0-9a-fA-F]{64}")) throw Problema.proibido();
        try {
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            if (!MessageDigest.isEqual(hmac.doFinal(corpo), HexFormat.of().parseHex(assinatura.substring(7))))
                throw Problema.proibido();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public Resultado enviar(String numero, String texto, String callback, Resource arquivo, String nome, String mime) {
        exigirAtivo();
        Map<String, Object> corpo = new HashMap<>(Map.of("messaging_product", "whatsapp", "to", numero,
                "biz_opaque_callback_data", "central:" + callback));
        if (arquivo == null) {
            corpo.put("type", "text");
            corpo.put("text", Map.of("body", texto));
        } else {
            String idMidia;
            try { idMidia = carregar(arquivo, nome, mime); }
            catch (RestClientException | IllegalArgumentException | tools.jackson.core.JacksonException e) {
                return new Resultado(null, new Falha(false, "A Meta não aceitou o arquivo para envio."));
            }
            String tipo = mime.startsWith("image/") ? "image" : "document";
            Map<String, String> midia = new HashMap<>(Map.of("id", idMidia));
            if (!texto.isBlank()) midia.put("caption", texto);
            if (tipo.equals("document")) midia.put("filename", nome);
            corpo.put("type", tipo);
            corpo.put(tipo, midia);
        }
        try {
            return http.post().uri(base + phoneId + "/messages").headers(this::autorizar)
                    .contentType(MediaType.APPLICATION_JSON).body(corpo).exchange((req, res) -> {
                        int codigo = res.getStatusCode().value();
                        if (codigo >= 200 && codigo < 300) {
                            String id = lerJson(res.getBody()).path("messages").path(0).path("id").asString("");
                            if (idValido(id)) return new Resultado(id, null);
                        }
                        if (codigo == 429) return new Resultado(null, new Falha(false, "A Meta limitou a frequência de envio."));
                        if (codigo >= 400 && codigo < 500 && codigo != 408)
                            return new Resultado(null, new Falha(false, "A Meta rejeitou a mensagem (HTTP " + codigo + ")."));
                        return incerto();
                    });
        } catch (RestClientException | tools.jackson.core.JacksonException e) {
            return incerto();
        }
    }

    public byte[] baixar(String id) {
        exigirAtivo();
        if (!id.matches("[0-9]{1,100}")) throw Problema.invalido("Identificador de mídia inválido.");
        String url = http.get().uri(base + id + "?phone_number_id=" + phoneId).headers(this::autorizar)
                .exchange((req, res) -> {
                    if (!res.getStatusCode().is2xxSuccessful()) throw new RestClientException("Metadados de mídia indisponíveis.");
                    return lerJson(res.getBody()).path("url").asString("");
                });
        URI destino = destinoMidia(url);
        return http.get().uri(destino).headers(this::autorizar).exchange((req, res) -> {
            if (!res.getStatusCode().is2xxSuccessful()) throw new RestClientException("Download de mídia indisponível.");
            return res.getBody().readNBytes(Anexos.LIMITE + 1);
        });
    }

    static URI destinoMidia(String url) {
        URI destino = URI.create(url);
        String host = destino.getHost();
        if (!"https".equals(destino.getScheme()) || host == null
                || !(host.equals("lookaside.fbsbx.com") || host.equals("lookaside.facebook.com"))
                || destino.getUserInfo() != null || destino.getPort() != -1 && destino.getPort() != 443)
            throw new IllegalArgumentException("Destino de mídia inválido.");
        return destino;
    }

    private String carregar(Resource arquivo, String nome, String mime) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(mime));
        headers.setContentDisposition(ContentDisposition.formData().name("file").filename(nome, StandardCharsets.UTF_8).build());
        var partes = new LinkedMultiValueMap<String, Object>();
        partes.add("messaging_product", "whatsapp");
        partes.add("type", mime);
        partes.add("file", new HttpEntity<>(arquivo, headers));
        return http.post().uri(base + phoneId + "/media").headers(this::autorizar)
                .contentType(MediaType.MULTIPART_FORM_DATA).body(partes).exchange((req, res) -> {
                    if (!res.getStatusCode().is2xxSuccessful()) throw new RestClientException("Upload recusado pela Meta.");
                    String id = lerJson(res.getBody()).path("id").asString("");
                    if (!id.matches("[0-9]{1,100}")) throw new RestClientException("Identificador de mídia indisponível.");
                    return id;
                });
    }

    private JsonNode lerJson(java.io.InputStream in) throws IOException {
        return json.readTree(in.readNBytes(128 * 1024));
    }

    private void autorizar(HttpHeaders headers) { headers.setBearerAuth(accessToken); }
    public static boolean idValido(String id) { return id.matches("[A-Za-z0-9+/=_.:-]{1,255}"); }
    private static boolean igual(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
    private Resultado incerto() {
        return new Resultado(null, new Falha(true, "Resultado incerto na Meta. Verifique antes de reenviar."));
    }
}
