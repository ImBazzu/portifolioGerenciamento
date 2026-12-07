package br.com.imbazzu.frontSpring.frota;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.ArrayList;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class MultaPdfServiceTest {
    private final MultaPdfService service = new MultaPdfService();

    @Test
    void geraPdfComDadosDaMultaEViagensDoDia() throws Exception {
        var multa = new MultaApi.Multa(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "Ana Motorista", "ABC1D23", "12345678901",
                LocalDate.of(2035, 6, 10), LocalTime.of(14, 30), "São Paulo - SP",
                "Excesso de velocidade", new BigDecimal("125.50"), UUID.randomUUID(), "PENDENTE", null,
                "A123", "745-5/0", 4, "00193373700000001000500940144816060680935031");
        var relatorio = new MultaApi.Relatorio(multa,
                List.of(new MultaApi.MotoristaSugestao(multa.motoristaId(), "Ana Motorista")),
                List.of(new MultaApi.Viagem(multa.data(), "Ana Motorista", "Van", "Veículo 1",
                        LocalTime.of(5, 30), LocalTime.of(13, 30), LocalTime.of(5, 45))));

        byte[] pdf = service.gerar(relatorio);

        assertTrue(pdf.length > 100);
        assertTrue(new String(pdf, 0, 4, java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF"));
        var reader = new com.lowagie.text.pdf.PdfReader(pdf);
        var texto = new StringBuilder();
        var extrator = new com.lowagie.text.pdf.parser.PdfTextExtractor(reader);
        for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
            texto.append(extrator.getTextFromPage(pagina));
        }
        assertTrue(texto.toString().contains("A123"));
        assertTrue(texto.toString().contains("745-5/0"));
        assertTrue(texto.toString().contains("05:30"));
        assertTrue(texto.toString().contains("05:45"));
        assertTrue(texto.toString().contains("13:30"));
        assertTrue(texto.toString().contains(multa.codigoBoleto()));
        assertEquals(multa.codigoBoleto(), decodificarBarras(reader));
        reader.close();
    }

    private static String decodificarBarras(com.lowagie.text.pdf.PdfReader reader) throws Exception {
        var retangulo = Pattern.compile("([\\d.]+)\\s+([\\d.]+)\\s+([\\d.]+)\\s+42\\s+re");
        var barras = new ArrayList<double[]>();
        for (int i = 1; i < reader.getXrefSize(); i++) {
            var objeto = reader.getPdfObject(i);
            if (!(objeto instanceof com.lowagie.text.pdf.PRStream stream)) continue;
            var matcher = retangulo.matcher(new String(
                    com.lowagie.text.pdf.PdfReader.getStreamBytes(stream), java.nio.charset.StandardCharsets.ISO_8859_1));
            var candidatas = new ArrayList<double[]>();
            while (matcher.find()) candidatas.add(new double[] {
                    Double.parseDouble(matcher.group(1)), Double.parseDouble(matcher.group(3))});
            if (candidatas.size() == 114) {
                barras = candidatas;
                break;
            }
        }
        assertEquals(114, barras.size(), "Código Intercalado 2 de 5 não encontrado no PDF");
        String[] padroes = {"00110", "10001", "01001", "11000", "00101",
                "10100", "01100", "00011", "10010", "01010"};
        var resultado = new StringBuilder();
        for (int par = 0; par < 22; par++) {
            var impares = new StringBuilder();
            var pares = new StringBuilder();
            for (int j = 0; j < 5; j++) {
                int indice = 2 + par * 5 + j;
                double[] atual = barras.get(indice);
                double intervalo = barras.get(indice + 1)[0] - atual[0] - atual[1];
                impares.append(atual[1] > 1.5 ? '1' : '0');
                pares.append(intervalo > 1.5 ? '1' : '0');
            }
            int primeiro = java.util.Arrays.asList(padroes).indexOf(impares.toString());
            int segundo = java.util.Arrays.asList(padroes).indexOf(pares.toString());
            assertTrue(primeiro >= 0 && segundo >= 0, "Padrão de barras inválido");
            resultado.append(primeiro).append(segundo);
        }
        return resultado.toString();
    }

    @Test
    void geraPdfDeMultaAntigaSemBoleto() throws Exception {
        var multa = new MultaApi.Multa(UUID.randomUUID(), null, null, null, "ABC1D23",
                "12345678901", LocalDate.of(2035, 6, 10), LocalTime.of(10, 0), "São Paulo - SP",
                "Infração antiga", new BigDecimal("100.00"), null, "PENDENTE", null, null, null, null, null);
        byte[] pdf = new MultaPdfService().gerar(new MultaApi.Relatorio(multa, List.of(), List.of()));
        var reader = new com.lowagie.text.pdf.PdfReader(pdf);
        String texto = new com.lowagie.text.pdf.parser.PdfTextExtractor(reader).getTextFromPage(1);
        assertTrue(texto.contains("Infração antiga"));
        assertFalse(texto.contains("CÓDIGO DE PAGAMENTO"));
        reader.close();
    }
}
