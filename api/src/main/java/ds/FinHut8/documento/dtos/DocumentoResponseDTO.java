package ds.FinHut8.documento.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DocumentoResponseDTO(
    String tipo, Integer origemId, String arquivoRef,
    Integer contratoId, String projetoNome, String clienteNome,
    Integer transacaoId, String transacaoDescricao,
    Integer prestacaoId, Integer numeroPrestacao, String numeroNotaFiscal,
    LocalDate data, BigDecimal valor, boolean valorDaParcela
) {}
