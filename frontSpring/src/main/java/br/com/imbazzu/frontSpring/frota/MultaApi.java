package br.com.imbazzu.frontSpring.frota;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import br.com.imbazzu.frontSpring.autenticacao.core.porta.out.RetryComRefreshPorta;
import br.com.imbazzu.frontSpring.autenticacao.infraestrutura.httpConfig.RestClientProtegido;

@Service
public class MultaApi {
    public record Multa(UUID id, UUID veiculoId, UUID motoristaId, String motoristaNome,
            String placa, String renavam, LocalDate data, LocalTime hora, String municipio,
            String tipo, BigDecimal valor, UUID cidadeId, String status,
            java.time.LocalDateTime dataArquivado, String numeroAuto, String codigoInfracao,
            Integer pontos, String codigoBoleto) {}
    public record Tipificacao(String codigo, String descricao) {}
    public record MotoristaSugestao(UUID id, String nome) {}
    public record Viagem(LocalDate data, String motoristaNome, String tipoVeiculo, String identificacao,
            LocalTime horarioSaida, LocalTime horarioChegada, LocalTime horarioSaidaReal) {
        public Viagem(LocalDate data, String motoristaNome, String tipoVeiculo, String identificacao,
                LocalTime horarioSaida, LocalTime horarioChegada) {
            this(data, motoristaNome, tipoVeiculo, identificacao, horarioSaida, horarioChegada, null);
        }
    }
    public record Relatorio(Multa multa, List<MotoristaSugestao> sugestoes, List<Viagem> viagens) {}
    public record MultaRequest(UUID veiculoId, UUID motoristaId, UUID cidadeId,
            String placa, String renavam, LocalDate data, LocalTime hora, String codigoInfracao,
            BigDecimal valor, String numeroAuto, Integer pontos, String codigoBoleto) {}

    private final RestClient api;
    private final RetryComRefreshPorta retry;

    public MultaApi(RestClientProtegido api, RetryComRefreshPorta retry) {
        this.api = api.get();
        this.retry = retry;
    }

    public List<Multa> listar() {
        return listar(false);
    }

    public List<Multa> listar(boolean arquivadas) {
        return executar(() -> api.get().uri(uri -> uri.path("/multas")
                .queryParam("arquivadas", arquivadas).build()).retrieve()
                .body(new ParameterizedTypeReference<List<Multa>>() {}));
    }

    public List<MotoristaSugestao> sugestoes(UUID veiculoId, LocalDate data) {
        return executar(() -> api.get().uri(uri -> uri.path("/multas/sugestoes")
                .queryParam("veiculoId", veiculoId).queryParam("data", data).build())
                .retrieve().body(new ParameterizedTypeReference<List<MotoristaSugestao>>() {}));
    }

    public void cadastrar(MultaRequest request) {
        executar(() -> api.post().uri("/multas").body(request).retrieve().toBodilessEntity());
    }

    public void editar(UUID id, MultaRequest request) {
        executar(() -> api.put().uri("/multas/{id}", id).body(request).retrieve().toBodilessEntity());
    }

    public List<Tipificacao> tipificacoes() {
        return executar(() -> api.get().uri("/multas/tipificacoes").retrieve()
                .body(new ParameterizedTypeReference<List<Tipificacao>>() {}));
    }

    public void salvarTipificacao(String codigo, String descricao) {
        executar(() -> api.post().uri("/multas/tipificacoes").body(new Tipificacao(codigo, descricao))
                .retrieve().toBodilessEntity());
    }

    public void atualizarStatus(UUID id, String status) {
        executar(() -> api.patch().uri("/multas/{id}/status", id)
                .body(java.util.Map.of("status", status)).retrieve().toBodilessEntity());
    }

    public void alterarSituacao(UUID id, String acao) {
        if ("excluir".equals(acao)) {
            executar(() -> api.delete().uri("/multas/{id}", id).retrieve().toBodilessEntity());
        } else if ("arquivar".equals(acao) || "reativar".equals(acao)) {
            executar(() -> api.patch().uri("/multas/{id}/{acao}", id, acao)
                    .retrieve().toBodilessEntity());
        } else {
            throw new IllegalArgumentException("Ação inválida.");
        }
    }

    public Relatorio relatorio(UUID id) {
        return executar(() -> api.get().uri("/multas/{id}/relatorio", id)
                .retrieve().body(Relatorio.class));
    }

    private <T> T executar(Supplier<T> chamada) {
        return retry.executar(chamada);
    }
}
