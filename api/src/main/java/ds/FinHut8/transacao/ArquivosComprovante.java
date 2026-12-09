package ds.FinHut8.transacao;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class ArquivosComprovante {
    private static final Logger LOG = LoggerFactory.getLogger(ArquivosComprovante.class);
    private static final Pattern REFERENCIA = Pattern.compile(
            "upload:([0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})/([^/\\\\\\p{Cntrl}]+)");
    private final Path pasta;

    private final Path pastaAntiga;

    public ArquivosComprovante(@Value("${hut8.comprovantes.pasta:}") String pasta) {
        this.pasta = pasta.isBlank() ? pastaPadrao() : Path.of(pasta).toAbsolutePath().normalize();
        this.pastaAntiga = pasta.isBlank() ? Path.of(System.getProperty("user.home"), ".hut8", "comprovantes") : null;
    }

    public ArquivosComprovante paraContratos() {
        return new ArquivosComprovante(pasta.resolve("contratos").toString());
    }

    private static Path pastaPadrao() {
        Path raiz = Path.of("").toAbsolutePath().normalize();
        Path api = Files.isDirectory(raiz.resolve("api/src/main/java")) ? raiz.resolve("api") : raiz;
        return api.resolve("src/main/java/ds/FinHut8/documento/.comprovantes");
    }

    public String salvar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escolha um arquivo não vazio.");
        }
        if (arquivo.getSize() > 10L * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.valueOf(413), "O arquivo deve ter no máximo 10 MB.");
        }
        String original = arquivo.getOriginalFilename();
        String nome = original == null ? "" : original.replace('\\', '/');
        nome = nome.substring(nome.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\\p{Cf}:*?\"<>|]", "_").strip();
        if (nome.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use um nome de arquivo com até 255 caracteres.");
        }
        String chave = UUID.randomUUID().toString();
        Path destino = pasta.resolve(chave);
        try (var fluxo = new java.io.BufferedInputStream(arquivo.getInputStream())) {
            fluxo.mark(16);
            if (!formatoValido(nome.toLowerCase(Locale.ROOT), fluxo.readNBytes(12))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escolha um PDF, JPG, PNG ou WebP válido.");
            }
            fluxo.reset();
            Files.createDirectories(pasta);
            Files.createFile(destino);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        try {
                            Files.deleteIfExists(destino);
                        } catch (IOException e) {
                            LOG.warn("Falha ao remover comprovante após rollback {}", chave, e);
                        }
                    }
                }
            });
            try (var saida = Files.newOutputStream(destino)) {
                fluxo.transferTo(saida);
            }
            return "upload:" + chave + "/" + nome;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível armazenar o arquivo.", e);
        }
    }

    private static boolean formatoValido(String nome, byte[] inicio) {
        String hex = java.util.HexFormat.of().formatHex(inicio);
        return (nome.endsWith(".pdf") && hex.startsWith("255044462d"))
                || ((nome.endsWith(".jpg") || nome.endsWith(".jpeg")) && hex.startsWith("ffd8ff"))
                || (nome.endsWith(".png") && hex.startsWith("89504e470d0a1a0a"))
                || (nome.endsWith(".webp") && hex.matches("52494646.{8}57454250"));
    }

    public void removerAposCommit(String referencia) {
        if (referencia == null) return;
        var partes = REFERENCIA.matcher(referencia);
        if (!partes.matches()) return;
        Path destino = pasta.resolve(partes.group(1));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Files.deleteIfExists(destino);
                } catch (IOException e) {
                    LOG.warn("Falha ao remover arquivo substituído ou excluído {}", destino, e);
                }
            }
        });
    }

    public record Download(String nome, FileSystemResource recurso) {}

    public Download abrir(String referencia) {
        var partes = REFERENCIA.matcher(referencia);
        if (partes.matches()) {
            // Somente a chave gerada pelo servidor participa do caminho no disco.
            Path caminho = pasta.resolve(partes.group(1));
            // Compatibilidade somente para leitura dos uploads anteriores.
            if (pastaAntiga != null && Files.notExists(caminho, LinkOption.NOFOLLOW_LINKS)) {
                caminho = pastaAntiga.resolve(partes.group(1));
            }
            if (Files.isRegularFile(caminho, LinkOption.NOFOLLOW_LINKS) && Files.isReadable(caminho)) {
                return new Download(partes.group(2), new FileSystemResource(caminho));
            }
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Arquivo não encontrado.");
    }
}
