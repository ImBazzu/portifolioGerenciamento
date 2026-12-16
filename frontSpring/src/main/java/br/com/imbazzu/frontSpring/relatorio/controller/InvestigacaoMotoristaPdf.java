package br.com.imbazzu.frontSpring.relatorio.controller;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import br.com.imbazzu.frontSpring.agendamento.adpter.out.pdf.AgendamentoPdfService;
import br.com.imbazzu.frontSpring.relatorio.controller.InvestigacaoApi.Cidade;
import br.com.imbazzu.frontSpring.relatorio.controller.InvestigacaoApi.Filtros;
import br.com.imbazzu.frontSpring.relatorio.controller.InvestigacaoApi.Passageiro;
import br.com.imbazzu.frontSpring.relatorio.controller.InvestigacaoApi.Veiculo;

final class InvestigacaoMotoristaPdf {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final Color VERDE = new Color(0, 92, 63);
    private static final Color BORDA = new Color(218, 226, 232);
    private static final Color TEXTO = new Color(38, 48, 56);
    private static final Font SECAO = new Font(Font.HELVETICA, 10.5f, Font.BOLD, VERDE);
    private static final Font NORMAL = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, TEXTO);
    private static final Font CABECALHO = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);

    private InvestigacaoMotoristaPdf() {}

    static byte[] gerar(String motorista, String nome, String categoria, Filtros filtros,
            List<Veiculo> veiculos, List<Cidade> rotas) {
        var buffer = new ByteArrayOutputStream();
        var documento = new Document(PageSize.A4.rotate(), 28, 28, 28, 38);
        try {
            var writer = PdfWriter.getInstance(documento, buffer);
            AgendamentoPdfService.adicionarRodapeCompartilhado(writer, "Histórico de motorista");
            documento.open();
            AgendamentoPdfService.adicionarCabecalhoCompartilhado(documento, "Histórico de motorista",
                    "SECRETARIA MUNICIPAL  |  TRANSPORTE DE PASSAGEIROS");

            var identificacao = new Paragraph("MOTORISTA: " + texto(motorista), SECAO);
            identificacao.setSpacingBefore(7);
            identificacao.setSpacingAfter(5);
            documento.add(identificacao);
            if (rotas != null) {
                adicionarSecao(documento, "ROTAS POR VEÍCULO");
                if (rotas.isEmpty()) {
                    documento.add(new Paragraph("Nenhuma rota encontrada para os filtros selecionados.", NORMAL));
                } else {
                    adicionarRotas(documento, rotas);
                }
            }

            documento.add(new Paragraph("Nome: " + texto(nome) + "    Categoria: " + texto(categoria), NORMAL));
            documento.add(new Paragraph("Período: " + data(filtros.inicio()) + " a " + data(filtros.fim())
                    + "    Cidade: " + texto(filtros.cidade()) + "    Destino: " + texto(filtros.destino()), NORMAL));
            var aviso = new Paragraph("O relatório apresenta atribuições registradas na agenda; elas não confirmam que as viagens foram realizadas.",
                    NORMAL);
            aviso.setSpacingBefore(5);
            aviso.setSpacingAfter(8);
            documento.add(aviso);

            adicionarSecao(documento, "VEÍCULOS E PASSAGEIROS");
            if (veiculos.isEmpty()) {
                documento.add(new Paragraph("Nenhum veículo encontrado para os filtros selecionados.", NORMAL));
            } else {
                for (var veiculo : veiculos) adicionarVeiculo(documento, veiculo);
            }

            documento.close();
            return buffer.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("Não foi possível gerar o PDF do histórico do motorista.", e);
        } finally {
            if (documento.isOpen()) documento.close();
        }
    }

    private static void adicionarVeiculo(Document documento, Veiculo veiculo) throws DocumentException {
        var titulo = new Paragraph(data(veiculo.data()) + " — " + texto(veiculo.tipo())
                + " — " + texto(veiculo.identificacao()), SECAO);
        titulo.setSpacingBefore(5);
        titulo.setSpacingAfter(3);
        documento.add(titulo);
        documento.add(new Paragraph("Motorista: " + texto(veiculo.motorista())
                + "    Categoria: " + texto(veiculo.categoria())
                + "    Saída prevista: " + hora(veiculo.saida())
                + (veiculo.saidaCalculada() ? " (calculada)" : ""), NORMAL));

        var passageiros = veiculo.passageiros() == null ? List.<Passageiro>of() : veiculo.passageiros();
        if (passageiros.isEmpty()) {
            var semPassageiros = new Paragraph("Nenhum passageiro atribuído a este veículo.", NORMAL);
            semPassageiros.setSpacingAfter(8);
            documento.add(semPassageiros);
            return;
        }

        int indice = 0;
        PdfPTable tabela = null;
        for (var passageiro : passageiros) {
            var fundo = indice++ % 2 == 0 ? Color.WHITE : new Color(247, 250, 248);
            if (tabela == null) tabela = tabelaPassageiros();
            var nome = texto(passageiro.nome());
            if (passageiro.especificacao() != null && !passageiro.especificacao().isBlank()) {
                nome += " • " + passageiro.especificacao();
            }
            tabela.addCell(celula(nome, NORMAL, fundo));
            tabela.addCell(celula(texto(passageiro.cidade()), NORMAL, fundo));
            tabela.addCell(celula(texto(passageiro.destino()), NORMAL, fundo));
            tabela.addCell(celula(hora(passageiro.chegada()), NORMAL, fundo));
            tabela.addCell(celula(Integer.toString(passageiro.acompanhantes()), NORMAL, fundo));
            if (temTexto(passageiro.observacaoPessoa()) || temTexto(passageiro.observacaoAgendamento())) {
                documento.add(tabela);
                tabela = null;
                adicionarObservacao(documento, "Observação da pessoa", passageiro.observacaoPessoa());
                adicionarObservacao(documento, "Observação do agendamento", passageiro.observacaoAgendamento());
            }
        }
        if (tabela != null) documento.add(tabela);
    }

    private static PdfPTable tabelaPassageiros() {
        var tabela = new PdfPTable(new float[] {1.5f, 1.2f, 1.5f, 0.9f, 1f});
        tabela.setWidthPercentage(100);
        tabela.setHeaderRows(1);
        tabela.setSplitLate(false);
        tabela.setSpacingBefore(4);
        tabela.setSpacingAfter(4);
        for (String titulo : List.of("Passageiro", "Cidade", "Destino", "Chegada", "Acompanhantes")) {
            var cabecalho = celula(titulo, CABECALHO, VERDE);
            cabecalho.setBorderColor(VERDE);
            tabela.addCell(cabecalho);
        }
        return tabela;
    }

    private static void adicionarObservacao(Document documento, String titulo, String observacao) throws DocumentException {
        if (!temTexto(observacao)) return;
        var paragrafo = new Paragraph(titulo + ": " + observacao, NORMAL);
        paragrafo.setIndentationLeft(7);
        paragrafo.setSpacingAfter(4);
        documento.add(paragrafo);
    }

    private static boolean temTexto(String valor) {
        return valor != null && !valor.isBlank();
    }

    private static void adicionarRotas(Document documento, List<Cidade> rotas) throws DocumentException {
        var tabela = new PdfPTable(new float[] {1.2f, 3f, 1f});
        tabela.setWidthPercentage(100);
        tabela.setHeaderRows(1);
        tabela.setSplitLate(false);
        for (String titulo : List.of("Veículo", "Cidades", "Veículos")) {
            var celula = celula(titulo, CABECALHO, VERDE);
            celula.setBorderColor(VERDE);
            tabela.addCell(celula);
        }
        int indice = 0;
        for (var rota : rotas) {
            var fundo = indice++ % 2 == 0 ? Color.WHITE : new Color(247, 250, 248);
            tabela.addCell(celula(texto(rota.tipo()), NORMAL, fundo));
            tabela.addCell(celula(texto(rota.cidades()), NORMAL, fundo));
            tabela.addCell(celula(Long.toString(rota.veiculos()), NORMAL, fundo));
        }
        documento.add(tabela);
    }

    private static void adicionarSecao(Document documento, String titulo) throws DocumentException {
        var paragrafo = new Paragraph(titulo, SECAO);
        paragrafo.setSpacingBefore(12);
        paragrafo.setSpacingAfter(6);
        documento.add(paragrafo);
    }

    private static PdfPCell celula(String texto, Font fonte, Color fundo) {
        var celula = new PdfPCell(new Phrase(texto, fonte));
        celula.setBackgroundColor(fundo);
        celula.setBorderColor(BORDA);
        celula.setPadding(7);
        celula.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return celula;
    }

    private static String data(LocalDate data) {
        return data == null ? "Todas" : DATA.format(data);
    }

    private static String hora(LocalTime hora) {
        return hora == null ? "Não informada" : HORA.format(hora);
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? "Não informado" : valor;
    }
}
