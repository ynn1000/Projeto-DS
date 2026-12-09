package ds.FinHut8.documento;

import ds.FinHut8.documento.dtos.DocumentoResponseDTO;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

@Repository
public class DocumentoRepository {

    // Mesmo conjunto de espaços do trim() do frontend. O btrim padrão só remove espaços simples.
    private static final String ESPACOS = " \t\n\r\f\u000B\u00A0\u1680\u2000\u2001\u2002\u2003\u2004\u2005"
            + "\u2006\u2007\u2008\u2009\u200A\u2028\u2029\u202F\u205F\u3000\uFEFF";

    private final JdbcClient jdbc;

    public DocumentoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<DocumentoResponseDTO> listar(Integer caixaId) {
        return jdbc.sql("""
                WITH contratos_do_caixa AS (
                    SELECT ct.id, ct.cliente_nome, btrim(ct.arquivo_ref, :espacos) AS arquivo_ref,
                           ct.data_inicio, ct.valor_total, pr.nome AS projeto_nome
                    FROM public.contrato ct
                    JOIN public.projeto pr ON pr.id = ct.projeto_id
                    JOIN public.caixa cx ON cx.empresa_junior_id = pr.empresa_junior_id
                    WHERE cx.id = :caixaId
                )
                SELECT CAST(cp.tipo AS text) AS tipo, cp.id AS origem_id,
                       btrim(cp.arquivo_ref, :espacos) AS arquivo_ref, ct.id AS contrato_id,
                       ct.projeto_nome, ct.cliente_nome, t.id AS transacao_id, t.descricao AS transacao_descricao,
                       CASE WHEN ct.id IS NOT NULL THEN p.id END AS prestacao_id,
                       CASE WHEN ct.id IS NOT NULL THEN p.numero END AS numero_prestacao, cp.numero_nota_fiscal,
                       cp.data_documento AS data, COALESCE(cp.valor, t.valor, p.valor) AS valor,
                       (cp.valor IS NULL AND t.id IS NULL) AS valor_da_parcela
                FROM public.comprovante cp
                LEFT JOIN public.transacao t ON t.id = cp.transacao_id
                    AND t.caixa_id = :caixaId
                LEFT JOIN public.prestacao p ON p.id = COALESCE(cp.prestacao_id, t.prestacao_id)
                LEFT JOIN contratos_do_caixa ct ON ct.id = p.contrato_id
                WHERE (t.id IS NOT NULL
                      OR (cp.transacao_id IS NULL AND ct.id IS NOT NULL))
                  AND NULLIF(btrim(cp.arquivo_ref, :espacos), '') IS NOT NULL
                UNION ALL
                SELECT 'CONTRATO', ct.id, ct.arquivo_ref, ct.id,
                       ct.projeto_nome, ct.cliente_nome, NULL, NULL, NULL, NULL, NULL,
                       ct.data_inicio, ct.valor_total, FALSE
                FROM contratos_do_caixa ct
                WHERE lower(split_part(split_part(ct.arquivo_ref, '?', 1), '#', 1))
                      ~ '[.](pdf|jpe?g|png|webp)$'
                ORDER BY data DESC NULLS LAST, tipo, origem_id DESC
                """)
                .param("caixaId", caixaId)
                .param("espacos", ESPACOS)
                .query(this::mapDocumento)
                .list();
    }

    private DocumentoResponseDTO mapDocumento(ResultSet rs, int rowNum) throws SQLException {
        return new DocumentoResponseDTO(
                rs.getString("tipo"),
                rs.getObject("origem_id", Integer.class),
                rs.getString("arquivo_ref"),
                rs.getObject("contrato_id", Integer.class),
                rs.getString("projeto_nome"),
                rs.getString("cliente_nome"),
                rs.getObject("transacao_id", Integer.class),
                rs.getString("transacao_descricao"),
                rs.getObject("prestacao_id", Integer.class),
                rs.getObject("numero_prestacao", Integer.class),
                rs.getString("numero_nota_fiscal"),
                rs.getObject("data", LocalDate.class),
                rs.getBigDecimal("valor"),
                rs.getBoolean("valor_da_parcela")
        );
    }
}
