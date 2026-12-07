package br.com.imbazzu.frontSpring.frota;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;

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
import com.lowagie.text.pdf.BarcodeInter25;

import br.com.imbazzu.frontSpring.agendamento.adpter.out.pdf.AgendamentoPdfService;
import br.com.imbazzu.frontSpring.frota.MultaApi.Multa;
import br.com.imbazzu.frontSpring.frota.MultaApi.Relatorio;

@Service
public class MultaPdfService {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final Color VERDE = new Color(0, 92, 63);
    private static final Color VERDE_CLARO = new Color(234, 245, 238);
    private static final Color BORDA = new Color(218, 226, 232);
    private static final Color TEXTO = new Color(38, 48, 56);
    private static final Font SECAO = new Font(Font.HELVETICA, 10.5f, Font.BOLD, VERDE);
    private static final Font ROTULO = new Font(Font.HELVETICA, 8, Font.BOLD, new Color(55, 70, 78));
    private static final Font NORMAL = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, TEXTO);
    private static final Font CABECALHO = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);

    public byte[] gerar(Relatorio relatorio) {
        var buffer = new ByteArrayOutputStream();
        var documento = new Document(PageSize.A4, 32, 32, 30, 38);
        try {
            var writer = PdfWriter.getInstance(documento, buffer);
            AgendamentoPdfService.adicionarRodapeCompartilhado(writer, "Relatório de multa");
            documento.open();
            AgendamentoPdfService.adicionarCabecalhoCompartilhado(documento, "Relatório de multa",
                    "SECRETARIA MUNICIPAL  |  TRANSPORTE DE PASSAGEIROS");

            var multa = relatorio.multa();
            adicionarDadosMulta(documento, multa);

            adicionarSecao(documento, "CONDUTOR");
            String selecionado = multa.motoristaNome() == null ? "Não identificado" : multa.motoristaNome();
            var dadosCondutor = new PdfPTable(1);
            dadosCondutor.setWidthPercentage(100);
            adicionarCampo(dadosCondutor, "Infrator registrado", selecionado);
            documento.add(dadosCondutor);
            if (!relatorio.sugestoes().isEmpty()) {
                var sugestao = new Paragraph("Condutores sugeridos para o veículo nesta data:", ROTULO);
                sugestao.setSpacingBefore(6);
                documento.add(sugestao);
                documento.add(new Paragraph(String.join(", ",
                        relatorio.sugestoes().stream().map(MultaApi.MotoristaSugestao::nome).toList()), NORMAL));
            }

            adicionarSecao(documento, "VIAGENS DO CONDUTOR NO DIA");
            var observacao = new Paragraph("As atribuições da agenda não comprovam a realização da viagem.", NORMAL);
            observacao.setSpacingAfter(6);
            documento.add(observacao);
            if (relatorio.viagens().isEmpty()) {
                documento.add(new Paragraph("Nenhuma viagem encontrada para o condutor associado nesta data.", NORMAL));
            } else {
                adicionarViagens(documento, relatorio.viagens());
            }
            if (multa.codigoBoleto() != null) {
                adicionarSecao(documento, "CÓDIGO DE PAGAMENTO");
                var numero = new Paragraph(multa.codigoBoleto(), NORMAL);
                numero.setSpacingAfter(8);
                documento.add(numero);
                var barras = new BarcodeInter25();
                barras.setCode(multa.codigoBoleto());
                barras.setFont(null);
                barras.setBarHeight(42);
                barras.setX(1f);
                var imagem = barras.createImageWithBarcode(writer.getDirectContent(), Color.BLACK, null);
                imagem.scaleToFit(490, 55);
                documento.add(imagem);
                var aviso = new Paragraph("Confira os dados do boleto original antes de efetuar o pagamento.", NORMAL);
                aviso.setSpacingBefore(6);
                documento.add(aviso);
            }
            documento.close();
            return buffer.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new IllegalStateException("Não foi possível gerar o PDF da multa.", e);
        } finally {
            if (documento.isOpen()) documento.close();
        }
    }

    private static void adicionarDadosMulta(Document documento, Multa multa) throws DocumentException {
        adicionarSecao(documento, "INFRAÇÃO");
        var tabela = new PdfPTable(new float[] {1, 1});
        tabela.setWidthPercentage(100);
        tabela.setSpacingAfter(6);
        adicionarCampo(tabela, "Número do auto", multa.numeroAuto());
        adicionarCampo(tabela, "Situação", "PAGA".equals(multa.status()) ? "Paga" : "Pendente");
        adicionarCampo(tabela, "Código da infração", multa.codigoInfracao());
        adicionarCampo(tabela, "Pontos", multa.pontos() == null ? null : multa.pontos().toString());
        adicionarCampo(tabela, "Tipificação", multa.tipo());
        adicionarCampo(tabela, "Valor", String.format(java.util.Locale.forLanguageTag("pt-BR"), "R$ %,.2f", multa.valor()));
        documento.add(tabela);

        adicionarSecao(documento, "VEÍCULO E LOCAL");
        tabela = new PdfPTable(new float[] {1, 1});
        tabela.setWidthPercentage(100);
        tabela.setSpacingAfter(6);
        adicionarCampo(tabela, "Placa", multa.placa());
        adicionarCampo(tabela, "Renavam", multa.renavam());
        adicionarCampo(tabela, "Data", DATA.format(multa.data()));
        adicionarCampo(tabela, "Horário", HORA.format(multa.hora()));
        adicionarCampo(tabela, "Cidade", multa.municipio());
        tabela.completeRow();
        documento.add(tabela);
    }

    private static void adicionarSecao(Document documento, String titulo) throws DocumentException {
        var paragrafo = new Paragraph(titulo, SECAO);
        paragrafo.setSpacingBefore(12);
        paragrafo.setSpacingAfter(6);
        documento.add(paragrafo);
    }

    private static void adicionarViagens(Document documento, List<MultaApi.Viagem> viagens)
            throws DocumentException {
        var tabela = new PdfPTable(new float[] {1, 1.5f, 1.4f, 1.3f, 1, 1, 1});
        tabela.setWidthPercentage(100);
        tabela.setHeaderRows(1);
        tabela.setSplitLate(false);
        for (String titulo : List.of("Data", "Motorista", "Tipo de veículo",
                "Identificação", "Saída prevista", "Saída real", "Chegada")) {
            var celula = celula(titulo, CABECALHO, VERDE);
            celula.setBorderColor(VERDE);
            tabela.addCell(celula);
        }
        int indice = 0;
        for (var viagem : viagens) {
            var fundo = indice++ % 2 == 0 ? Color.WHITE : new Color(247, 250, 248);
            tabela.addCell(celula(DATA.format(viagem.data()), NORMAL, fundo));
            tabela.addCell(celula(texto(viagem.motoristaNome()), NORMAL, fundo));
            tabela.addCell(celula(texto(viagem.tipoVeiculo()), NORMAL, fundo));
            tabela.addCell(celula(texto(viagem.identificacao()), NORMAL, fundo));
            tabela.addCell(celula(hora(viagem.horarioSaida()), NORMAL, fundo));
            tabela.addCell(celula(hora(viagem.horarioSaidaReal()), NORMAL, fundo));
            tabela.addCell(celula(hora(viagem.horarioChegada()), NORMAL, fundo));
        }
        documento.add(tabela);
    }

    private static void adicionarCampo(PdfPTable tabela, String rotulo, String valor) {
        var conteudo = new Paragraph();
        conteudo.add(new Phrase(rotulo + ": ", ROTULO));
        conteudo.add(new Phrase(texto(valor), NORMAL));
        var celula = new PdfPCell(conteudo);
        celula.setBorderColor(BORDA);
        celula.setBackgroundColor(VERDE_CLARO);
        celula.setPadding(8);
        celula.setVerticalAlignment(Element.ALIGN_MIDDLE);
        tabela.addCell(celula);
    }

    private static PdfPCell celula(String texto, Font fonte, Color fundo) {
        var celula = new PdfPCell(new Phrase(texto, fonte));
        celula.setBackgroundColor(fundo);
        celula.setBorderColor(BORDA);
        celula.setPadding(7);
        celula.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return celula;
    }

    private static String hora(java.time.LocalTime hora) {
        return hora == null ? "Não informado" : HORA.format(hora);
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? "Não informado" : valor;
    }
}
