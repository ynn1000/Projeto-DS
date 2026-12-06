package ds.FinHut8.orcamento;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/distribuicao")
@PreAuthorize("hasRole('ADMIN')")
public class DistribuicaoController {
    public record NovoValorBase(String nome, BigDecimal valorTotal) {}
    private final DistribuicaoService service;

    public DistribuicaoController(DistribuicaoService service) {
        this.service = service;
    }

    @GetMapping
    public DistribuicaoService.Painel painel() {
        return service.painel();
    }

    @PostMapping("/periodos")
    @ResponseStatus(HttpStatus.CREATED)
    public DistribuicaoService.Painel criarPeriodo(@RequestBody DistribuicaoService.NovoPeriodo dados) {
        return service.criarPeriodo(dados);
    }

    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    public DistribuicaoRepository.Categoria criarCategoria(@RequestBody DistribuicaoService.NovaCategoria dados) {
        return service.criarCategoria(dados);
    }

    @DeleteMapping("/categorias/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void arquivarCategoria(@PathVariable int id) {
        service.arquivarCategoria(id);
    }

    @PutMapping("/periodos/{id}")
    public DistribuicaoService.Painel salvar(@PathVariable int id,
                                            @RequestBody List<DistribuicaoService.Limite> limites) {
        return service.salvar(id, limites);
    }

    @PatchMapping("/periodos/{id}/valor-base")
    public DistribuicaoService.Painel alterarValorBase(@PathVariable int id, @RequestBody NovoValorBase dados) {
        return service.alterarValorBase(id, dados.nome(), dados.valorTotal());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> responderErro(ResponseStatusException erro) {
        return ResponseEntity.status(erro.getStatusCode()).body(erro.getBody());
    }
}
