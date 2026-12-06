package ds.FinHut8.meta;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/metas")
public class MetaFinanceiraController {
    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999.99");
    private final MetaFinanceiraRepository repository;

    public MetaFinanceiraController(MetaFinanceiraRepository repository) {
        this.repository = repository;
    }

    public record NovaMeta(String nome, LocalDate dataInicio, LocalDate dataFim, BigDecimal valorMeta) {}

    public record Painel(List<MetaFinanceiraRepository.Meta> metas, boolean podeCriar) {}

    @GetMapping
    public Painel listar(Authentication usuario) {
        boolean podeCriar = usuario.getAuthorities().stream()
                .anyMatch(permissao -> permissao.getAuthority().equals("ROLE_ADMIN"));
        return new Painel(repository.listar(), podeCriar);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public void criar(@RequestBody NovaMeta meta) {
        NovaMeta validada = validar(meta);
        repository.criar(validada.nome(), validada.dataInicio(), validada.dataFim(), validada.valorMeta())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "Não foi possível identificar a empresa pelo caixa."));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void atualizar(@PathVariable int id, @RequestBody NovaMeta meta) {
        NovaMeta validada = validar(meta);
        if (!repository.atualizar(id, validada.nome(), validada.dataInicio(), validada.dataFim(), validada.valorMeta())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Meta não encontrada.");
        }
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> responderErro(ResponseStatusException erro) {
        return ResponseEntity.status(erro.getStatusCode()).body(erro.getBody());
    }

    private NovaMeta validar(NovaMeta meta) {
        String nome = meta.nome() == null ? "" : meta.nome().strip();
        if (nome.isBlank() || nome.codePointCount(0, nome.length()) > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um nome de até 120 caracteres.");
        }

        if (meta.dataInicio() == null || meta.dataFim() == null || meta.dataFim().isBefore(meta.dataInicio())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um período válido.");
        }

        BigDecimal valor = meta.valorMeta();
        if (valor == null || valor.signum() <= 0 || valor.compareTo(VALOR_MAXIMO) > 0
                || valor.stripTrailingZeros().scale() > 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um valor positivo de até R$ 9.999.999,99.");
        }

        return new NovaMeta(nome, meta.dataInicio(), meta.dataFim(), valor);
    }
}
