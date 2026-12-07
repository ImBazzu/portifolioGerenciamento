package br.com.imbazzu.frontSpring.motorista;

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
public class MotoristaApi {
    public record Categoria(UUID id, String nome) {}
    public record Motorista(UUID id, String nome, String telefone, UUID categoriaId, String categoriaNome) {}
    public record Pagina(List<Motorista> content, int totalPages, int number) {}
    public record Atribuicao(UUID veiculoId, UUID motoristaId, String nome, LocalTime horarioChegada) {
        public Atribuicao(UUID veiculoId, UUID motoristaId, String nome) {
            this(veiculoId, motoristaId, nome, null);
        }
    }
    public record CategoriaRequest(String nome) {}
    public record MotoristaRequest(String nome, String telefone, UUID categoriaId) {}
    public record AtribuicaoRequest(UUID motoristaId, LocalTime horarioChegada) {}
    public record VeiculoFrota(UUID id, String placa, String identificacao) {}
    public record OpcoesFrota(UUID atual, UUID tipoVeiculoId, List<VeiculoFrota> veiculos, java.util.Map<UUID, UUID> sugestoes) {}
    public record ViagemRequest(UUID motoristaId, UUID veiculoFrotaId, LocalTime horarioChegada) {}
    public record ChegadaRequest(LocalDate data, LocalTime horarioChegada) {}
    public record MotoristaVeiculoRequest(UUID motoristaId, UUID veiculoFrotaId) {}
    private final RestClient api;
    private final RetryComRefreshPorta retry;

    public MotoristaApi(RestClientProtegido api, RetryComRefreshPorta retry) {
        this.api = api.get();
        this.retry = retry;
    }

    public List<Categoria> categorias() {
        return executar(() -> api.get().uri("/motoristas/categorias").retrieve()
                .body(new ParameterizedTypeReference<List<Categoria>>() {}));
    }

    public List<Categoria> categoriasArquivadas() {
        return executar(() -> api.get().uri("/motoristas/categorias?arquivadas=true").retrieve()
                .body(new ParameterizedTypeReference<List<Categoria>>() {}));
    }

    public Pagina buscar(String nome, UUID categoria, int pagina) {
        return buscar(nome, categoria, false, pagina);
    }

    public Pagina buscar(String nome, UUID categoria, boolean arquivados, int pagina) {
        return executar(() -> api.get().uri(uri -> {
            var builder = uri.path("/motoristas").queryParam("nome", nome).queryParam("pagina", pagina)
                    .queryParam("arquivados", arquivados);
            if (categoria != null) builder.queryParam("categoria", categoria);
            return builder.build();
        }).retrieve().body(Pagina.class));
    }

    public void alterarSituacao(UUID id, boolean categoria, String acao) {
        String path = categoria ? "/motoristas/categorias/{id}" : "/motoristas/{id}";
        if ("excluir".equals(acao)) {
            executar(() -> api.delete().uri(path, id).retrieve().toBodilessEntity());
        } else if ("arquivar".equals(acao) || "reativar".equals(acao)) {
            executar(() -> api.patch().uri(path + "/" + acao, id).retrieve().toBodilessEntity());
        } else {
            throw new IllegalArgumentException("Ação inválida.");
        }
    }

    public List<Atribuicao> atribuicoes(LocalDate data) {
        return executar(() -> api.get().uri(uri -> uri.path("/motoristas/atribuicoes")
                .queryParam("data", data).build()).retrieve()
                .body(new ParameterizedTypeReference<List<Atribuicao>>() {}));
    }

    public Atribuicao atribuicao(UUID veiculoId, LocalDate data) {
        return executar(() -> api.get().uri(uri -> uri.path("/motoristas/veiculos/{id}/atribuicao")
                .queryParam("data", data).build(veiculoId)).retrieve().body(Atribuicao.class));
    }

    public OpcoesFrota opcoesFrota(UUID viagemId, LocalDate data, List<UUID> motoristas) {
        return executar(() -> api.get().uri(uri -> {
            var builder = uri.path("/motoristas/veiculos/{id}/opcoes-frota").queryParam("data", data);
            if (!motoristas.isEmpty()) builder.queryParam("motoristas", motoristas);
            return builder.build(viagemId);
        }).retrieve().body(OpcoesFrota.class));
    }

    public void atribuirViagem(UUID viagemId, UUID motoristaId, UUID veiculoFrotaId, LocalTime chegada) {
        executar(() -> api.put().uri("/motoristas/veiculos/{id}/viagem", viagemId)
                .body(new ViagemRequest(motoristaId, veiculoFrotaId, chegada)).retrieve().toBodilessEntity());
    }

    public void atualizarChegada(UUID viagemId, LocalDate data, LocalTime chegada) {
        executar(() -> api.patch().uri("/motoristas/veiculos/{id}/chegada", viagemId)
                .body(new ChegadaRequest(data, chegada)).retrieve().toBodilessEntity());
    }

    public void atualizarMotoristaVeiculo(UUID viagemId, UUID motoristaId, UUID veiculoFrotaId) {
        executar(() -> api.patch().uri("/motoristas/veiculos/{id}/viagem", viagemId)
                .body(new MotoristaVeiculoRequest(motoristaId, veiculoFrotaId)).retrieve().toBodilessEntity());
    }

    public void salvarCategoria(UUID id, String nome) {
        executar(() -> id == null
                ? api.post().uri("/motoristas/categorias").body(new CategoriaRequest(nome)).retrieve().toBodilessEntity()
                : api.put().uri("/motoristas/categorias/{id}", id).body(new CategoriaRequest(nome)).retrieve().toBodilessEntity());
    }

    public void salvar(UUID id, String nome, String telefone, UUID categoriaId) {
        var request = new MotoristaRequest(nome, telefone, categoriaId);
        executar(() -> id == null
                ? api.post().uri("/motoristas").body(request).retrieve().toBodilessEntity()
                : api.put().uri("/motoristas/{id}", id).body(request).retrieve().toBodilessEntity());
    }

    public void atribuir(UUID veiculoId, UUID motoristaId) {
        atribuir(veiculoId, motoristaId, null);
    }

    public void atribuir(UUID veiculoId, UUID motoristaId, LocalTime horarioChegada) {
        executar(() -> api.put().uri("/motoristas/veiculos/{id}", veiculoId)
                .body(new AtribuicaoRequest(motoristaId, horarioChegada)).retrieve().toBodilessEntity());
    }

    private <T> T executar(Supplier<T> chamada) {
        return retry.executar(chamada);
    }
}
