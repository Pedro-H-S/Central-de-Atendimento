package com.centralatendimento.service;

import com.centralatendimento.exception.Problema;
import com.centralatendimento.model.*;
import com.centralatendimento.repository.Registros;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;

@Service
public class Anexos {
    public static final int LIMITE = 5 * 1024 * 1024;
    private final Path raiz;
    private final Registros dados;

    public record Conteudo(byte[] bytes, String nome, String mime) {}

    public Anexos(@Value("${app.upload-dir}") String diretorio, Registros dados) {
        this.raiz = Path.of(diretorio).toAbsolutePath().normalize();
        this.dados = dados;
    }

    public Conteudo ler(MultipartFile arquivo) {
        if (arquivo == null) return null;
        if (arquivo.getSize() > LIMITE) throw new Problema(HttpStatus.CONTENT_TOO_LARGE, "Arquivo acima de 5 MB.");
        try (var input = arquivo.getInputStream()) {
            return validar(input.readNBytes(LIMITE + 1), arquivo.getOriginalFilename());
        } catch (IOException e) {
            throw Problema.invalido("Falha na leitura do arquivo.");
        }
    }

    public Conteudo validar(byte[] bytes, String nome) {
        if (bytes.length > LIMITE) throw new Problema(HttpStatus.CONTENT_TOO_LARGE, "Arquivo acima de 5 MB.");
        if (prefixo(bytes, "%PDF-".getBytes(StandardCharsets.US_ASCII))) {
            int inicio = Math.max(0, bytes.length - 1024);
            String finalPdf = new String(bytes, inicio, bytes.length - inicio, StandardCharsets.US_ASCII).stripTrailing();
            if (finalPdf.endsWith("%%EOF")) return new Conteudo(bytes, nomeSeguro(nome, "pdf"), "application/pdf");
        }
        byte[] png = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};
        byte[] jpeg = {(byte) 255, (byte) 216, (byte) 255};
        if (prefixo(bytes, png)) return imagem(bytes, nome, "png");
        if (prefixo(bytes, jpeg)) return imagem(bytes, nome, "jpeg");
        throw Problema.invalido("Envie um PDF, PNG ou JPEG válido.");
    }

    private Conteudo imagem(byte[] bytes, String nome, String tipo) {
        try (var entrada = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var leitores = ImageIO.getImageReadersByFormatName(tipo);
            if (!leitores.hasNext()) throw new IOException();
            var leitor = leitores.next();
            try {
                leitor.setInput(entrada, true, true);
                if ((long) leitor.getWidth(0) * leitor.getHeight(0) > 12_000_000) {
                    throw Problema.invalido("A imagem deve ter até 12 megapixels.");
                }
                var imagem = leitor.read(0);
                var saida = new ByteArrayOutputStream();
                if (!ImageIO.write(imagem, tipo, saida)) throw new IOException();
                if (saida.size() > LIMITE) throw new Problema(HttpStatus.CONTENT_TOO_LARGE, "Imagem acima de 5 MB após validação.");
                return new Conteudo(saida.toByteArray(), nomeSeguro(nome, tipo), "image/" + tipo);
            } finally {
                leitor.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw Problema.invalido("Imagem inválida ou incompleta.");
        }
    }

    public void salvar(Mensagem mensagem, Conteudo conteudo) {
        if (conteudo == null) return;
        Anexo anexo = new Anexo();
        anexo.mensagem = mensagem;
        anexo.chave = UUID.randomUUID().toString();
        anexo.nome = conteudo.nome();
        anexo.mime = conteudo.mime();
        anexo.tamanho = conteudo.bytes().length;
        Path caminho = raiz.resolve(anexo.chave);
        try {
            Files.createDirectories(raiz);
            Files.write(caminho, conteudo.bytes(), StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            apagar(caminho);
            throw new Problema(HttpStatus.SERVICE_UNAVAILABLE, "Armazenamento de anexos indisponível.");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) apagar(caminho);
            }
        });
        dados.inserir(anexo);
        mensagem.anexo = anexo;
    }

    public Resource recurso(Anexo anexo) {
        if (!anexo.chave.matches("[a-f0-9-]{36}")) throw Problema.ausente();
        Path caminho = raiz.resolve(anexo.chave);
        if (!Files.isRegularFile(caminho, LinkOption.NOFOLLOW_LINKS)) throw Problema.ausente();
        return new FileSystemResource(caminho);
    }

    public ResponseEntity<Resource> baixar(Anexo anexo) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(anexo.mime)).contentLength(anexo.tamanho)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(anexo.nome, StandardCharsets.UTF_8).build().toString())
                .header("Content-Security-Policy", "sandbox").cacheControl(CacheControl.noStore()).body(recurso(anexo));
    }

    private boolean prefixo(byte[] bytes, byte[] prefixo) {
        return bytes.length >= prefixo.length && Arrays.equals(bytes, 0, prefixo.length, prefixo, 0, prefixo.length);
    }

    private String nomeSeguro(String nome, String extensao) {
        String base = Objects.requireNonNullElse(nome, "arquivo").replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1).replaceAll("[^\\p{L}\\p{N}._ -]", "_").strip();
        int ponto = base.lastIndexOf('.');
        if (ponto >= 0) base = base.substring(0, ponto);
        if (base.isBlank()) base = "arquivo";
        return base.codePoints().limit(100).collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                + "." + extensao;
    }

    private void apagar(Path caminho) {
        try { Files.deleteIfExists(caminho); }
        catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger(Anexos.class).warn("Falha na limpeza de arquivo após rollback.");
        }
    }
}
