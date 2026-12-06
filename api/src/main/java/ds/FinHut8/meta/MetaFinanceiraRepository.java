package ds.FinHut8.meta;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class MetaFinanceiraRepository {
    private final JdbcClient jdbc;

    public MetaFinanceiraRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record Meta(int id, String nome, LocalDate dataInicio, LocalDate dataFim,
                       BigDecimal valorMeta, BigDecimal valorRealizado) {}

    public List<Meta> listar() {
        return jdbc.sql("""
                SELECT m.id, m.nome, m.data_inicio, m.data_fim, m.valor_meta,
                       COALESCE((
                           SELECT SUM(t.valor)
                           FROM public.transacao t
                           JOIN public.caixa c ON c.id = t.caixa_id
                           WHERE c.empresa_junior_id = m.empresa_junior_id
                             AND t.tipo = 'RECEITA'
                             AND t.data_movimento BETWEEN m.data_inicio AND LEAST(m.data_fim, CURRENT_DATE)
                       ), 0) AS valor_realizado
                FROM public.meta_financeira m
                WHERE EXISTS (
                    SELECT 1 FROM public.caixa c WHERE c.empresa_junior_id = m.empresa_junior_id
                )
                ORDER BY m.data_fim, m.id
                """)
                .query(Meta.class)
                .list();
    }

    public Optional<Integer> criar(String nome, LocalDate inicio, LocalDate fim, BigDecimal valor) {
        return jdbc.sql("""
                INSERT INTO public.meta_financeira (empresa_junior_id, nome, data_inicio, data_fim, valor_meta)
                SELECT MIN(empresa_junior_id), :nome, :inicio, :fim, :valor
                FROM public.caixa
                HAVING COUNT(DISTINCT empresa_junior_id) = 1
                RETURNING id
                """)
                .param("nome", nome)
                .param("inicio", inicio)
                .param("fim", fim)
                .param("valor", valor)
                .query(Integer.class)
                .optional();
    }

    public boolean atualizar(int id, String nome, LocalDate inicio, LocalDate fim, BigDecimal valor) {
        return jdbc.sql("""
                UPDATE public.meta_financeira m
                SET nome = :nome, data_inicio = :inicio, data_fim = :fim, valor_meta = :valor
                WHERE m.id = :id AND EXISTS (
                    SELECT 1 FROM public.caixa c WHERE c.empresa_junior_id = m.empresa_junior_id
                )
                """)
                .param("id", id)
                .param("nome", nome)
                .param("inicio", inicio)
                .param("fim", fim)
                .param("valor", valor)
                .update() == 1;
    }
}
