package ds.FinHut8.orcamento;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class DistribuicaoRepository {
    private final JdbcClient jdbc;

    public DistribuicaoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Periodo(int id, String nome, LocalDate dataInicio, LocalDate dataFim,
                          BigDecimal valorTotal, BigDecimal utilizado) {}

    public record Categoria(int id, String nome, String descricao, BigDecimal percentual,
                             BigDecimal utilizado) {}

    public Optional<Periodo> periodo(int empresa) {
        return jdbc.sql("""
                SELECT o.id, o.nome, o.data_inicio, o.data_fim, o.valor_total,
                       COALESCE((SELECT sum(t.valor) FROM public.transacao t
                           JOIN public.caixa c ON c.id = t.caixa_id
                           WHERE c.empresa_junior_id = o.empresa_junior_id
                             AND t.tipo = 'DESPESA'
                             AND t.data_movimento BETWEEN o.data_inicio AND o.data_fim
                             AND (t.subverba_id IS NULL OR EXISTS (
                                 SELECT 1 FROM public.subverba s WHERE s.id = t.subverba_id
                                   AND s.orcamento_periodo_id = o.id
                             ))), 0) AS utilizado
                FROM public.orcamento_periodo o
                WHERE o.empresa_junior_id = :empresa AND o.status IN ('ATIVO', 'RASCUNHO')
                ORDER BY CASE WHEN o.status = 'ATIVO' THEN 0 ELSE 1 END,
                         CASE WHEN CURRENT_DATE BETWEEN o.data_inicio AND o.data_fim THEN 0 ELSE 1 END,
                         o.data_inicio DESC, o.id DESC
                LIMIT 1
                """).param("empresa", empresa).query(Periodo.class).optional();
    }

    public List<Categoria> categorias(int empresa, Integer periodo) {
        return jdbc.sql("""
                SELECT cat.id, cat.nome, cat.descricao, COALESCE(d.percentual, 0) AS percentual,
                       COALESCE(gastos.total, 0) AS utilizado
                FROM public.categoria_orcamentaria cat
                LEFT JOIN public.orcamento_periodo o ON o.id = :periodo AND o.empresa_junior_id = cat.empresa_junior_id
                LEFT JOIN public.distribuicao_orcamento d ON d.orcamento_periodo_id = o.id AND d.categoria_id = cat.id
                LEFT JOIN LATERAL (
                    SELECT sum(t.valor) AS total
                    FROM public.transacao t JOIN public.caixa c ON c.id = t.caixa_id
                    WHERE t.categoria_id = cat.id AND t.tipo = 'DESPESA'
                      AND c.empresa_junior_id = cat.empresa_junior_id
                      AND t.data_movimento BETWEEN o.data_inicio AND o.data_fim
                      AND (t.subverba_id IS NULL OR EXISTS (
                          SELECT 1 FROM public.subverba s WHERE s.id = t.subverba_id
                            AND s.orcamento_periodo_id = o.id
                      ))
                ) gastos ON TRUE
                WHERE cat.empresa_junior_id = :empresa AND (cat.ativa OR d.categoria_id IS NOT NULL)
                ORDER BY cat.nome, cat.id
                """).param("empresa", empresa).param("periodo", periodo, java.sql.Types.INTEGER)
                .query(Categoria.class).list();
    }

    public Optional<Integer> bloquearEmpresa(int caixa) {
        return jdbc.sql("""
                SELECT e.id FROM public.empresa_junior e
                JOIN public.caixa c ON c.empresa_junior_id = e.id
                WHERE c.id = :caixa FOR UPDATE OF e
                """).param("caixa", caixa).query(Integer.class).optional();
    }

    public Optional<Integer> empresaDoCaixa(int caixa) {
        return jdbc.sql("SELECT empresa_junior_id FROM public.caixa WHERE id = :caixa")
                .param("caixa", caixa).query(Integer.class).optional();
    }

    public int criarPeriodo(int empresa, String nome, LocalDate inicio, LocalDate fim, BigDecimal valor) {
        return jdbc.sql("""
                INSERT INTO public.orcamento_periodo (empresa_junior_id, nome, data_inicio, data_fim, valor_total)
                VALUES (:empresa, :nome, :inicio, :fim, :valor)
                RETURNING id
                """).param("empresa", empresa).param("nome", nome).param("inicio", inicio)
                .param("fim", fim).param("valor", valor).query(Integer.class).single();
    }

    public Optional<Categoria> criarCategoria(int empresa, String nome, String descricao) {
        return jdbc.sql("""
                INSERT INTO public.categoria_orcamentaria (empresa_junior_id, nome, descricao)
                VALUES (:empresa, :nome, :descricao)
                ON CONFLICT (empresa_junior_id, nome) DO NOTHING
                RETURNING id, nome, descricao, 0 AS percentual, 0 AS utilizado
                """).param("empresa", empresa).param("nome", nome).param("descricao", descricao)
                .query(Categoria.class).optional();
    }

    public boolean bloquearPeriodo(int empresa, int periodo) {
        return jdbc.sql("""
                SELECT id FROM public.orcamento_periodo
                WHERE id = :periodo AND empresa_junior_id = :empresa AND status IN ('ATIVO', 'RASCUNHO')
                FOR UPDATE
                """).param("empresa", empresa).param("periodo", periodo).query(Integer.class).optional().isPresent();
    }

    public void bloquearCategorias(int empresa) {
        jdbc.sql("""
                SELECT id FROM public.categoria_orcamentaria
                WHERE empresa_junior_id = :empresa
                ORDER BY id FOR UPDATE
                """).param("empresa", empresa).query(Integer.class).list();
    }

    public boolean arquivarCategoria(int empresa, int categoria) {
        return jdbc.sql("""
                UPDATE public.categoria_orcamentaria cat SET ativa = FALSE
                WHERE cat.id = :categoria AND cat.empresa_junior_id = :empresa AND cat.ativa
                  AND NOT EXISTS (
                    SELECT 1 FROM public.distribuicao_orcamento d
                    JOIN public.orcamento_periodo o ON o.id = d.orcamento_periodo_id
                    WHERE d.categoria_id = cat.id AND o.status <> 'ENCERRADO'
                  )
                """).param("empresa", empresa).param("categoria", categoria).update() == 1;
    }

    public void removerLimite(int periodo, int categoria) {
        jdbc.sql("""
                DELETE FROM public.distribuicao_orcamento
                WHERE orcamento_periodo_id = :periodo AND categoria_id = :categoria
                """).param("periodo", periodo).param("categoria", categoria).update();
    }

    public void salvarLimite(int periodo, int categoria, BigDecimal percentual) {
        jdbc.sql("""
                INSERT INTO public.distribuicao_orcamento (orcamento_periodo_id, categoria_id, percentual)
                VALUES (:periodo, :categoria, :percentual)
                ON CONFLICT (orcamento_periodo_id, categoria_id) DO UPDATE SET percentual = EXCLUDED.percentual
                """).param("periodo", periodo).param("categoria", categoria).param("percentual", percentual).update();
    }

    public void ativarPeriodo(int periodo) {
        jdbc.sql("UPDATE public.orcamento_periodo SET status = 'ATIVO' WHERE id = :periodo AND status = 'RASCUNHO'")
                .param("periodo", periodo).update();
    }

    public void alterarValorBase(int periodo, String nome, BigDecimal valor) {
        jdbc.sql("""
                UPDATE public.orcamento_periodo
                SET nome = COALESCE(:nome, nome), valor_total = :valor
                WHERE id = :periodo
                """).param("periodo", periodo).param("nome", nome, java.sql.Types.VARCHAR).param("valor", valor).update();
    }
}
