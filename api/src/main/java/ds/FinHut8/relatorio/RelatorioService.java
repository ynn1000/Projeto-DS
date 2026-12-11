package ds.FinHut8.relatorio;

import ds.FinHut8.caixa.Caixa;
import ds.FinHut8.caixa.CaixaRepository;
import ds.FinHut8.dashboard.DashboardRepository;
import ds.FinHut8.transacao.CategoriaTransacao;
import ds.FinHut8.transacao.TipoTransacao;
import ds.FinHut8.transacao.Transacao;
import ds.FinHut8.transacao.TransacaoRepository;
import org.apache.batik.transcoder.TranscoderException;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.SVGAbstractTranscoder;
import org.apache.batik.transcoder.image.PNGTranscoder;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class RelatorioService {
    private static final Locale LOCALE = Locale.forLanguageTag("pt-BR");
    private static final Color PRETO = new Color(12, 12, 13);
    private static final Color CINZA = new Color(94, 94, 101);
    private static final Color LINHA = new Color(226, 226, 226);
    private static final Color VERDE = new Color(181, 236, 0);
    private static final Color VERMELHO = new Color(169, 31, 31);
    private static final DateTimeFormatter FORMATO_MES = DateTimeFormatter.ofPattern("MMM/yyyy", LOCALE);
    private final CaixaRepository caixaRepository;
    private final TransacaoRepository transacaoRepository;
    private final DashboardRepository dashboardRepository;

    public RelatorioService(CaixaRepository caixaRepository, TransacaoRepository transacaoRepository,
                            DashboardRepository dashboardRepository) {
        this.caixaRepository = caixaRepository;
        this.transacaoRepository = transacaoRepository;
        this.dashboardRepository = dashboardRepository;
    }

    @Transactional(readOnly = true)
    public byte[] gerarRelatorioSemestral(String nomeEmitente) throws IOException {
        if (nomeEmitente == null || nomeEmitente.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O nome do diretor financeiro não está disponível.");
        }
        Caixa caixa = caixaRepository.find()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Caixa não encontrado."));
        LocalDate dataFim = LocalDate.now();
        YearMonth mesAtual = YearMonth.from(dataFim);
        YearMonth primeiroMes = mesAtual.minusMonths(5);
        LocalDate dataInicio = primeiroMes.atDay(1);

        List<Transacao> transacoes = transacaoRepository.listar(
                caixa.id(), null, null, null, null, dataInicio, dataFim);
        DashboardRepository.Recebimentos recebimentos = dashboardRepository.recebimentos(caixa.id());
        Relatorio dados = resumir(caixa, transacoes, recebimentos, primeiroMes, dataFim, nomeEmitente.strip());
        return gerarPdf(dados);
    }

    private Relatorio resumir(Caixa caixa, List<Transacao> transacoes,
                              DashboardRepository.Recebimentos recebimentos,
                              YearMonth primeiroMes, LocalDate dataFim, String nomeEmitente) {
        Map<YearMonth, TotaisMutaveis> totaisPorMes = new java.util.LinkedHashMap<>();
        for (int indice = 0; indice < 6; indice++) {
            totaisPorMes.put(primeiroMes.plusMonths(indice), new TotaisMutaveis());
        }
        Map<CategoriaTransacao, BigDecimal> despesasPorCategoria = new EnumMap<>(CategoriaTransacao.class);
        for (CategoriaTransacao categoria : CategoriaTransacao.values()) {
            despesasPorCategoria.put(categoria, BigDecimal.ZERO);
        }

        for (Transacao transacao : transacoes) {
            TotaisMutaveis totais = totaisPorMes.get(YearMonth.from(transacao.dataMovimento()));
            if (totais == null) continue;

            if (transacao.tipo() == TipoTransacao.RECEITA) {
                totais.receitas = totais.receitas.add(transacao.valor());
            } else {
                totais.despesas = totais.despesas.add(transacao.valor());
                despesasPorCategoria.merge(transacao.categoriaTransacao(), transacao.valor(), BigDecimal::add);
            }
        }

        List<MesResumo> meses = totaisPorMes.entrySet().stream()
                .map(item -> new MesResumo(item.getKey(), item.getValue().receitas, item.getValue().despesas))
                .toList();
        BigDecimal receitas = meses.stream().map(MesResumo::receitas).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal despesas = meses.stream().map(MesResumo::despesas).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<CategoriaResumo> categorias = despesasPorCategoria.entrySet().stream()
                .filter(item -> item.getValue().signum() > 0)
                .map(item -> new CategoriaResumo(item.getKey(), item.getValue()))
                .sorted(Comparator.comparing(CategoriaResumo::valor).reversed())
                .toList();

        return new Relatorio(dataFim, nomeEmitente, caixa.saldoAtual(), recebimentos.receitaPrevista(),
                receitas, despesas, transacoes.size(), meses, categorias);
    }

    private byte[] gerarPdf(Relatorio relatorio) throws IOException {
        try (PDDocument documento = new PDDocument(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            PDPage pagina = new PDPage(PDRectangle.LETTER);
            documento.addPage(pagina);
            try (PDPageContentStream conteudo = new PDPageContentStream(documento, pagina)) {
                desenharCabecalho(documento, conteudo, relatorio);
                desenharIndicadores(conteudo, relatorio);
                desenharGraficoMensal(conteudo, relatorio.meses());
                desenharGraficoCategorias(conteudo, relatorio.categorias());
                desenharTabelaMensal(conteudo, relatorio.meses(), relatorio.quantidadeTransacoes());
                desenharRodape(conteudo, relatorio);
            }
            documento.save(saida);
            return saida.toByteArray();
        }
    }

    private void desenharCabecalho(PDDocument documento, PDPageContentStream conteudo, Relatorio relatorio)
            throws IOException {
        PDImageXObject logo = carregarLogo(documento);
        conteudo.drawImage(logo, 40, 740, 30, 39);
        texto(conteudo, "Hut8", 82, 753, negrito(), 24, PRETO);
        texto(conteudo, "Relatório financeiro", 40, 699, negrito(), 21, PRETO);
        texto(conteudo, "Resumo dos últimos seis meses · atualizado em " + relatorio.dataFim().format(
                DateTimeFormatter.ofPattern("dd/MM/yyyy")), 40, 681, normal(), 9, CINZA);
        linha(conteudo, 40, 667, 572, 667, LINHA, 1);
    }

    private PDImageXObject carregarLogo(PDDocument documento) throws IOException {
        try (InputStream svg = RelatorioService.class.getResourceAsStream("/hut8-logo.svg");
             ByteArrayOutputStream png = new ByteArrayOutputStream()) {
            if (svg == null) throw new IOException("O logo da Hut8 não foi encontrado nos recursos da aplicação.");

            PNGTranscoder transcoder = new PNGTranscoder();
            transcoder.addTranscodingHint(SVGAbstractTranscoder.KEY_WIDTH, 120f);
            transcoder.addTranscodingHint(SVGAbstractTranscoder.KEY_HEIGHT, 157f);
            try {
                transcoder.transcode(new TranscoderInput(svg), new TranscoderOutput(png));
            } catch (TranscoderException erro) {
                throw new IOException("Não foi possível converter o logo da Hut8 para o PDF.", erro);
            }
            return PDImageXObject.createFromByteArray(documento, png.toByteArray(), "hut8-logo");
        }
    }

    private void desenharIndicadores(PDPageContentStream conteudo, Relatorio relatorio) throws IOException {
        float y = 588;
        float altura = 65;
        float espacamento = 8;
        float largura = (532 - 4 * espacamento) / 5;
        List<Indicador> indicadores = List.of(
                new Indicador("Saldo atual", relatorio.saldoAtual()),
                new Indicador("Receitas · 6 meses", relatorio.receitas()),
                new Indicador("Despesas · 6 meses", relatorio.despesas()),
                new Indicador("Resultado · 6 meses", relatorio.receitas().subtract(relatorio.despesas())),
                new Indicador("Receita prevista", relatorio.receitaPrevista())
        );
        for (int indice = 0; indice < indicadores.size(); indice++) {
            float x = 40 + indice * (largura + espacamento);
            Indicador indicador = indicadores.get(indice);
            retangulo(conteudo, x, y, largura, altura, new Color(248, 248, 246), LINHA);
            texto(conteudo, indicador.titulo(), x + 8, y + 45, normal(), 7.3f, CINZA);
            texto(conteudo, moeda(indicador.valor()), x + 8, y + 22, negrito(), 9.4f, PRETO);
        }
    }

    private void desenharGraficoMensal(PDPageContentStream conteudo, List<MesResumo> meses) throws IOException {
        texto(conteudo, "Receitas e despesas por mês", 40, 568, negrito(), 11, PRETO);
        legenda(conteudo, 428, 568, VERDE, "Receitas");
        legenda(conteudo, 500, 568, VERMELHO, "Despesas");

        float base = 463;
        float alturaMaxima = 78;
        BigDecimal maiorValor = meses.stream()
                .map(mes -> mes.receitas().max(mes.despesas()))
                .max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        double escala = maiorValor.signum() == 0 ? 1 : maiorValor.doubleValue();

        for (int linha = 1; linha <= 3; linha++) {
            float y = base + linha * (alturaMaxima / 3);
            linha(conteudo, 58, y, 570, y, LINHA, 0.6f);
        }
        linha(conteudo, 58, base, 570, base, CINZA, 0.8f);

        for (int indice = 0; indice < meses.size(); indice++) {
            MesResumo mes = meses.get(indice);
            float centro = 100 + indice * 88;
            float alturaReceita = (float) (mes.receitas().doubleValue() / escala * alturaMaxima);
            float alturaDespesa = (float) (mes.despesas().doubleValue() / escala * alturaMaxima);
            barra(conteudo, centro - 13, base, 18, alturaReceita, VERDE);
            barra(conteudo, centro + 7, base, 18, alturaDespesa, VERMELHO);
            String rotulo = mes.mes().format(FORMATO_MES);
            textoCentralizado(conteudo, rotulo, centro, 447, normal(), 7.5f, CINZA);
        }
    }

    private void desenharGraficoCategorias(PDPageContentStream conteudo,
                                           List<CategoriaResumo> categorias) throws IOException {
        texto(conteudo, "Despesas por natureza", 40, 423, negrito(), 11, PRETO);
        if (categorias.isEmpty()) {
            texto(conteudo, "Nenhuma despesa registrada no período.", 40, 398, normal(), 9, CINZA);
            return;
        }

        BigDecimal maiorValor = categorias.getFirst().valor();
        float larguraMaxima = 280;
        for (int indice = 0; indice < categorias.size(); indice++) {
            CategoriaResumo categoria = categorias.get(indice);
            float y = 395 - indice * 17;
            String nome = nomeCategoria(categoria.categoria());
            texto(conteudo, nome, 40, y + 3, normal(), 8, PRETO);
            float largura = (float) (categoria.valor().doubleValue() / maiorValor.doubleValue() * larguraMaxima);
            retanguloPreenchido(conteudo, 150, y, largura, 9, VERDE);
            texto(conteudo, moeda(categoria.valor()), 445, y + 2, normal(), 7.5f, CINZA);
        }
    }

    private void desenharTabelaMensal(PDPageContentStream conteudo, List<MesResumo> meses,
                                      int quantidadeTransacoes) throws IOException {
        texto(conteudo, "Detalhamento mensal", 40, 261, negrito(), 11, PRETO);
        texto(conteudo, quantidadeTransacoes + " lançamentos no período", 390, 261, normal(), 8, CINZA);
        texto(conteudo, "MÊS", 40, 238, negrito(), 7.5f, CINZA);
        texto(conteudo, "RECEITAS", 245, 238, negrito(), 7.5f, CINZA);
        texto(conteudo, "DESPESAS", 365, 238, negrito(), 7.5f, CINZA);
        texto(conteudo, "RESULTADO", 485, 238, negrito(), 7.5f, CINZA);
        linha(conteudo, 40, 230, 572, 230, LINHA, 0.8f);

        for (int indice = 0; indice < meses.size(); indice++) {
            MesResumo mes = meses.get(indice);
            float y = 212 - indice * 19;
            texto(conteudo, mes.mes().format(FORMATO_MES), 40, y, normal(), 8, PRETO);
            textoAlinhadoDireita(conteudo, moeda(mes.receitas()), 340, y, normal(), 8, PRETO);
            textoAlinhadoDireita(conteudo, moeda(mes.despesas()), 460, y, normal(), 8, PRETO);
            textoAlinhadoDireita(conteudo, moeda(mes.resultado()), 572, y, negrito(), 8, PRETO);
            if (indice < meses.size() - 1) linha(conteudo, 40, y - 6, 572, y - 6, LINHA, 0.45f);
        }
    }

    private void desenharRodape(PDPageContentStream conteudo, Relatorio relatorio) throws IOException {
        linha(conteudo, 40, 75, 572, 75, LINHA, 0.8f);
        texto(conteudo, "Valores baseados nos lançamentos financeiros registrados no sistema.", 40, 60,
                normal(), 7.5f, CINZA);
        texto(conteudo, "Relatório emitido por " + relatorio.nomeEmitente() +
                ", diretor financeiro da Hut8.", 40, 42, normal(), 8, PRETO);
    }

    private void legenda(PDPageContentStream conteudo, float x, float y, Color cor, String rotulo)
            throws IOException {
        retanguloPreenchido(conteudo, x, y - 1, 7, 7, cor);
        texto(conteudo, rotulo, x + 11, y, normal(), 7.5f, CINZA);
    }

    private void barra(PDPageContentStream conteudo, float x, float base, float largura, float altura, Color cor)
            throws IOException {
        if (altura > 0) retanguloPreenchido(conteudo, x, base, largura, altura, cor);
    }

    private void retangulo(PDPageContentStream conteudo, float x, float y, float largura, float altura,
                          Color preenchimento, Color contorno) throws IOException {
        conteudo.setNonStrokingColor(preenchimento);
        conteudo.setStrokingColor(contorno);
        conteudo.addRect(x, y, largura, altura);
        conteudo.fillAndStroke();
    }

    private void retanguloPreenchido(PDPageContentStream conteudo, float x, float y, float largura, float altura,
                                     Color cor) throws IOException {
        conteudo.setNonStrokingColor(cor);
        conteudo.addRect(x, y, largura, altura);
        conteudo.fill();
    }

    private void linha(PDPageContentStream conteudo, float x1, float y1, float x2, float y2,
                       Color cor, float espessura) throws IOException {
        conteudo.setStrokingColor(cor);
        conteudo.setLineWidth(espessura);
        conteudo.moveTo(x1, y1);
        conteudo.lineTo(x2, y2);
        conteudo.stroke();
    }

    private void texto(PDPageContentStream conteudo, String valor, float x, float y,
                       PDType1Font fonte, float tamanho, Color cor) throws IOException {
        conteudo.beginText();
        conteudo.setNonStrokingColor(cor);
        conteudo.setFont(fonte, tamanho);
        conteudo.newLineAtOffset(x, y);
        conteudo.showText(valor);
        conteudo.endText();
    }

    private void textoCentralizado(PDPageContentStream conteudo, String valor, float centro, float y,
                                   PDType1Font fonte, float tamanho, Color cor) throws IOException {
        float largura = fonte.getStringWidth(valor) / 1000 * tamanho;
        texto(conteudo, valor, centro - largura / 2, y, fonte, tamanho, cor);
    }

    private void textoAlinhadoDireita(PDPageContentStream conteudo, String valor, float direita, float y,
                                      PDType1Font fonte, float tamanho, Color cor) throws IOException {
        float largura = fonte.getStringWidth(valor) / 1000 * tamanho;
        texto(conteudo, valor, direita - largura, y, fonte, tamanho, cor);
    }

    private String moeda(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(LOCALE);
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(2);
        return "R$ " + formato.format(valor);
    }

    private String nomeCategoria(CategoriaTransacao categoria) {
        return switch (categoria) {
            case VENDA -> "Venda";
            case EMPRESTIMO -> "Empréstimos";
            case ALIMENTOS -> "Alimentos";
            case EQUIPAMENTO -> "Equipamentos";
            case EVENTOS -> "Eventos";
            case OUTROS -> "Outros";
        };
    }

    private PDType1Font normal() {
        return new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    }

    private PDType1Font negrito() {
        return new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    }

    private record Relatorio(LocalDate dataFim, String nomeEmitente, BigDecimal saldoAtual, BigDecimal receitaPrevista,
                             BigDecimal receitas, BigDecimal despesas, int quantidadeTransacoes,
                             List<MesResumo> meses, List<CategoriaResumo> categorias) {}
    private record MesResumo(YearMonth mes, BigDecimal receitas, BigDecimal despesas) {
        BigDecimal resultado() { return receitas.subtract(despesas); }
    }
    private record CategoriaResumo(CategoriaTransacao categoria, BigDecimal valor) {}
    private record Indicador(String titulo, BigDecimal valor) {}
    private static final class TotaisMutaveis {
        private BigDecimal receitas = BigDecimal.ZERO;
        private BigDecimal despesas = BigDecimal.ZERO;
    }
}
