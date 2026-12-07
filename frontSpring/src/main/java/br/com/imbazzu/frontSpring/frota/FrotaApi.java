package br.com.imbazzu.frontSpring.frota;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import br.com.imbazzu.frontSpring.autenticacao.core.porta.out.RetryComRefreshPorta;
import br.com.imbazzu.frontSpring.autenticacao.infraestrutura.httpConfig.RestClientProtegido;

@Service
public class FrotaApi {
    public record Vinculo(UUID motoristaId, String motoristaNome, UUID veiculoId, String placa,
            LocalDate inicioVigencia, LocalDate fimVigencia) {}
    public record Veiculo(UUID id, String placa, String renavam, String identificacao, boolean daFrota,
            UUID tipoVeiculoId, String tipoVeiculoNome, java.time.LocalDateTime dataArquivado,
            List<Vinculo> motoristas) {}
    public record TipoVeiculo(UUID id, String nome, int capacidade) {}
    public record Cidade(UUID id, String nome, String estado) {}
    public record VeiculoRequest(String placa, String renavam, String identificacao,
            boolean daFrota, UUID tipoVeiculoId) {}
    public record VinculoRequest(UUID veiculoId, UUID motoristaId, LocalDate inicioVigencia) {}
    public record EncerrarVinculoRequest(UUID veiculoId, UUID motoristaId, LocalDate inicioVigencia, LocalDate fimVigencia) {}

    private final RestClient api;
    private final RetryComRefreshPorta retry;

    public FrotaApi(RestClientProtegido api, RetryComRefreshPorta retry) {
        this.api = api.get();
        this.retry = retry;
    }

    public List<Veiculo> veiculos() {
        return veiculos(false);
    }

    public List<Veiculo> veiculos(boolean arquivados) {
        return executar(() -> api.get().uri(uri -> uri.path("/frota/veiculos")
                .queryParam("arquivados", arquivados).build()).retrieve()
                .body(new ParameterizedTypeReference<List<Veiculo>>() {}));
    }

    public List<TipoVeiculo> tipos() {
        return executar(() -> api.get().uri("/frota/tipos").retrieve()
                .body(new ParameterizedTypeReference<List<TipoVeiculo>>() {}));
    }

    public List<Cidade> cidades() {
        return executar(() -> api.get().uri("/frota/cidades").retrieve()
                .body(new ParameterizedTypeReference<List<Cidade>>() {}));
    }

    public List<MultaApi.MotoristaSugestao> motoristas() {
        return executar(() -> api.get().uri("/frota/motoristas").retrieve()
                .body(new ParameterizedTypeReference<List<MultaApi.MotoristaSugestao>>() {}));
    }

    public void salvarVeiculo(UUID id, String placa, String renavam, String identificacao, boolean daFrota) {
        salvarVeiculo(id, placa, renavam, identificacao, daFrota, null);
    }

    public Veiculo criarVeiculo(String placa, String renavam, String identificacao,
            boolean daFrota, UUID tipoVeiculoId) {
        return executar(() -> api.post().uri("/frota/veiculos")
                .body(new VeiculoRequest(placa, renavam, identificacao, daFrota, tipoVeiculoId))
                .retrieve().body(Veiculo.class));
    }

    public void salvarVeiculo(UUID id, String placa, String renavam, String identificacao,
            boolean daFrota, UUID tipoVeiculoId) {
        var request = new VeiculoRequest(placa, renavam, identificacao, daFrota, tipoVeiculoId);
        executar(() -> id == null
                ? api.post().uri("/frota/veiculos").body(request).retrieve().toBodilessEntity()
                : api.put().uri("/frota/veiculos/{id}", id).body(request).retrieve().toBodilessEntity());
    }

    public void alterarSituacao(UUID id, String acao) {
        if ("excluir".equals(acao)) {
            executar(() -> api.delete().uri("/frota/veiculos/{id}", id).retrieve().toBodilessEntity());
        } else if ("arquivar".equals(acao) || "reativar".equals(acao)) {
            executar(() -> api.patch().uri("/frota/veiculos/{id}/{acao}", id, acao)
                    .retrieve().toBodilessEntity());
        } else {
            throw new IllegalArgumentException("Ação inválida.");
        }
    }

    public void vincular(UUID veiculoId, UUID motoristaId, LocalDate inicioVigencia) {
        executar(() -> api.post().uri("/frota/vinculos")
                .body(new VinculoRequest(veiculoId, motoristaId, inicioVigencia))
                .retrieve().toBodilessEntity());
    }

    public void encerrar(UUID veiculoId, UUID motoristaId, LocalDate inicio, LocalDate fim) {
        executar(() -> api.post().uri("/frota/vinculos/encerrar")
                .body(new EncerrarVinculoRequest(veiculoId, motoristaId, inicio, fim))
                .retrieve().toBodilessEntity());
    }

    public void excluirVinculo(UUID veiculoId, UUID motoristaId, LocalDate inicio) {
        executar(() -> api.delete().uri(uri -> uri.path("/frota/vinculos")
                .queryParam("veiculoId", veiculoId).queryParam("motoristaId", motoristaId)
                .queryParam("inicioVigencia", inicio).build()).retrieve().toBodilessEntity());
    }

    private <T> T executar(Supplier<T> chamada) {
        return retry.executar(chamada);
    }
}
