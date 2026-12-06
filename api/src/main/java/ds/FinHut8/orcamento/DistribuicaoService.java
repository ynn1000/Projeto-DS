package ds.FinHut8.orcamento;

import ds.FinHut8.caixa.Caixa;
import ds.FinHut8.caixa.CaixaRepository;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DistribuicaoService {
    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999.99");

    private final DistribuicaoRepository repository;
    private final CaixaRepository caixas;

    public DistribuicaoService(DistribuicaoRepository repository, CaixaRepository caixas) {
        this.repository = repository;
        this.caixas = caixas;
    }

    public record Painel(DistribuicaoRepository.Periodo periodo, List<DistribuicaoRepository.Categoria> categorias) {}
    public record NovoPeriodo(String nome, LocalDate dataInicio, LocalDate dataFim, BigDecimal valorTotal) {}
    public record NovaCategoria(String nome, String descricao) {}
    public record Limite(Integer categoriaId, BigDecimal percentual) {}

    public Painel painel() {
        return painel(empresa());
    }

    @Transactional
    public Painel criarPeriodo(NovoPeriodo dados) {
        String nome = nome(dados.nome(), 25);
        if (dados.dataInicio() == null || dados.dataFim() == null || dados.dataFim().isBefore(dados.dataInicio())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um intervalo de datas válido.");
        }
        validarValorBase(dados.valorTotal());
        int empresa = repository.bloquearEmpresa(caixaId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empresa não encontrada."));
        if (repository.periodo(empresa).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um período aberto para distribuição.");
        }
        repository.criarPeriodo(empresa, nome, dados.dataInicio(), dados.dataFim(), dados.valorTotal());
        return painel(empresa);
    }

    public DistribuicaoRepository.Categoria criarCategoria(NovaCategoria dados) {
        String descricao = dados.descricao() == null ? "" : dados.descricao().strip();
        return repository.criarCategoria(empresa(), nome(dados.nome(), 15), descricao)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma categoria com esse nome."));
    }

    @Transactional
    public void arquivarCategoria(int categoria) {
        int empresa = empresa();
        repository.bloquearCategorias(empresa);
        if (repository.categorias(empresa, null).stream().noneMatch(item -> item.id() == categoria)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoria ativa não encontrada.");
        }
        if (!repository.arquivarCategoria(empresa, categoria)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Zere o limite desta categoria e redistribua o percentual antes de excluí-la.");
        }
    }

    @Transactional
    public Painel alterarValorBase(int periodo, String nome, BigDecimal valor) {
        validarValorBase(valor);
        String novoNome = nome == null ? null : nome(nome, 25);
        int empresa = empresa();
        bloquearPeriodo(empresa, periodo);
        try {
            repository.alterarValorBase(periodo, novoNome, valor);
        } catch (DataAccessException erro) {
            if (erro.getMostSpecificCause() instanceof SQLException sql && "P5001".equals(sql.getSQLState())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "O novo orçamento base não cobre as subverbas já reservadas.", erro);
            }
            throw erro;
        }
        return painel(empresa);
    }

    @Transactional
    public Painel salvar(int periodo, List<Limite> limites) {
        int empresa = empresa();
        bloquearPeriodo(empresa, periodo);
        repository.bloquearCategorias(empresa);

        Map<Integer, BigDecimal> percentuais = new HashMap<>();
        for (Limite limite : limites) {
            if (limite == null || limite.categoriaId() == null || limite.percentual() == null
                    || limite.percentual().signum() < 0 || limite.percentual().compareTo(CEM) > 0
                    || limite.percentual().stripTrailingZeros().scale() > 2
                    || percentuais.putIfAbsent(limite.categoriaId(), limite.percentual()) != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um percentual válido para cada categoria.");
            }
        }
        BigDecimal total = percentuais.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(CEM) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A soma dos limites deve ser exatamente 100%.");
        }

        var categorias = repository.categorias(empresa, periodo);
        if (!categorias.stream().map(DistribuicaoRepository.Categoria::id).toList().containsAll(percentuais.keySet())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A distribuição contém uma categoria inválida.");
        }
        if (categorias.stream().anyMatch(categoria -> categoria.percentual().signum() > 0
                && !percentuais.containsKey(categoria.id()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A distribuição mudou. Recarregue a página e tente novamente.");
        }

        try {
            for (var categoria : categorias) {
                BigDecimal percentual = percentuais.getOrDefault(categoria.id(), BigDecimal.ZERO);
                if (percentual.signum() > 0) {
                    repository.salvarLimite(periodo, categoria.id(), percentual);
                } else if (categoria.percentual().signum() > 0) {
                    repository.removerLimite(periodo, categoria.id());
                }
            }
        } catch (DataAccessException erro) {
            if (erro.getMostSpecificCause() instanceof SQLException sql
                    && ("P5001".equals(sql.getSQLState()) || "23503".equals(sql.getSQLState()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Os limites precisam cobrir as subverbas já reservadas.", erro);
            }
            throw erro;
        }

        repository.ativarPeriodo(periodo);
        return painel(empresa);
    }

    private Painel painel(int empresa) {
        var periodo = repository.periodo(empresa).orElse(null);
        return new Painel(periodo, repository.categorias(empresa, periodo == null ? null : periodo.id()));
    }

    private int empresa() {
        return repository.empresaDoCaixa(caixaId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empresa não encontrada."));
    }

    private int caixaId() {
        return caixas.find().map(Caixa::id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Caixa não encontrado."));
    }

    private void bloquearPeriodo(int empresa, int periodo) {
        if (!repository.bloquearPeriodo(empresa, periodo)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Período aberto não encontrado.");
        }
    }

    private void validarValorBase(BigDecimal valor) {
        if (valor == null || valor.signum() <= 0 || valor.compareTo(VALOR_MAXIMO) > 0
                || valor.stripTrailingZeros().scale() > 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um orçamento entre R$ 0,01 e R$ 9.999.999,99.");
        }
    }

    private String nome(String valor, int maximo) {
        String resultado = valor == null ? "" : valor.strip();
        if (resultado.isEmpty() || resultado.codePointCount(0, resultado.length()) > maximo) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um nome de até " + maximo + " caracteres.");
        }
        return resultado;
    }
}
