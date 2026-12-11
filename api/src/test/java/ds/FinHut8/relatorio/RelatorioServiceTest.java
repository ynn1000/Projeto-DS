package ds.FinHut8.relatorio;

import ds.FinHut8.caixa.Caixa;
import ds.FinHut8.caixa.CaixaRepository;
import ds.FinHut8.dashboard.DashboardRepository;
import ds.FinHut8.transacao.CategoriaTransacao;
import ds.FinHut8.transacao.TipoTransacao;
import ds.FinHut8.transacao.Transacao;
import ds.FinHut8.transacao.TransacaoRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RelatorioServiceTest {

    @Test
    void geraPdfComResumoEValoresDoPeriodo() throws Exception {
        CaixaRepository caixaRepository = mock(CaixaRepository.class);
        TransacaoRepository transacaoRepository = mock(TransacaoRepository.class);
        DashboardRepository dashboardRepository = mock(DashboardRepository.class);
        when(caixaRepository.find()).thenReturn(Optional.of(new Caixa(
                1, new BigDecimal("1000.00"), new BigDecimal("500.00"), new BigDecimal("1700.00"))));
        when(transacaoRepository.listar(eq(1), isNull(), isNull(), isNull(), isNull(),
                any(), any())).thenReturn(List.of(
                transacao(1, TipoTransacao.RECEITA, CategoriaTransacao.VENDA, "500.00"),
                transacao(2, TipoTransacao.DESPESA, CategoriaTransacao.ALIMENTOS, "100.00")
        ));
        when(dashboardRepository.recebimentos(1)).thenReturn(
                new DashboardRepository.Recebimentos(new BigDecimal("250.00"), List.of()));

        byte[] pdf = new RelatorioService(caixaRepository, transacaoRepository, dashboardRepository)
                .gerarRelatorioSemestral("Maria Silva");

        String conteudo = new PDFTextStripper().getText(Loader.loadPDF(pdf));
        assertTrue(conteudo.contains("Relatório financeiro"));
        assertTrue(conteudo.contains("Relatório emitido por Maria Silva, diretor financeiro da Hut8."));
        assertTrue(conteudo.contains("Receitas"));
        assertTrue(conteudo.contains("Alimentos"));
        assertTrue(conteudo.contains("R$ 500,00"));
    }

    private Transacao transacao(int id, TipoTransacao tipo, CategoriaTransacao categoria, String valor) {
        return new Transacao(id, "Lançamento de teste", tipo, categoria, new BigDecimal(valor),
                java.time.LocalDate.now(), null, null, null, null, null, OffsetDateTime.now());
    }
}
