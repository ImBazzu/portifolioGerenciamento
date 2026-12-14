package br.com.imbazzu.secretariaTransporte.frota;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import br.com.imbazzu.secretariaTransporte.compartilhados.domain.pagination.ResultadoPaginado;

@RestController
@RequestMapping("/frota")
@RequiredArgsConstructor
public class FrotaController {
    public record VeiculoRequest(String placa, String renavam, String identificacao,
            boolean daFrota, UUID tipoVeiculoId) {}
    public record ObservacaoRequest(LocalDate data, String observacao) {}
    public record VinculoRequest(UUID veiculoId, UUID motoristaId, LocalDate inicioVigencia) {}
    public record EncerrarVinculoRequest(UUID veiculoId, UUID motoristaId, LocalDate inicioVigencia, LocalDate fimVigencia) {}

    private final FrotaService service;

    @GetMapping("/veiculos")
    public List<FrotaService.Veiculo> listarVeiculos(
            @RequestParam(defaultValue = "false") boolean arquivados) {
        return service.listarVeiculos(arquivados);
    }

    @GetMapping("/veiculos/{id}/observacoes")
    public ResultadoPaginado<FrotaService.Observacao> listarObservacoes(@PathVariable UUID id,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "5") int tamanho,
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(required = false) LocalDate inicio, @RequestParam(required = false) LocalDate fim) {
        return service.listarObservacoes(id, pagina, tamanho, busca, inicio, fim);
    }

    @PostMapping("/veiculos/{id}/observacoes")
    public FrotaService.Observacao adicionarObservacao(
            @PathVariable UUID id, @RequestBody ObservacaoRequest request) {
        return service.adicionarObservacao(id, request.data(), request.observacao());
    }

    @DeleteMapping("/veiculos/{id}/observacoes/{observacaoId}")
    public void excluirObservacao(@PathVariable UUID id, @PathVariable UUID observacaoId) {
        service.excluirObservacao(id, observacaoId);
    }

    @GetMapping("/tipos")
    public List<FrotaService.TipoVeiculo> listarTipos() {
        return service.listarTiposVeiculo();
    }

    @GetMapping("/cidades")
    public List<FrotaService.Cidade> listarCidades() {
        return service.listarCidadesAtivas();
    }

    @GetMapping("/motoristas")
    public List<FrotaService.MotoristaSugestao> listarMotoristas() {
        return service.listarMotoristasAtivos();
    }

    @PostMapping("/veiculos")
    public FrotaService.Veiculo cadastrarVeiculo(@RequestBody VeiculoRequest request) {
        return service.salvarVeiculo(null, request.placa(), request.renavam(),
                request.identificacao(), request.daFrota(), request.tipoVeiculoId());
    }

    @PutMapping("/veiculos/{id}")
    public FrotaService.Veiculo editarVeiculo(@PathVariable UUID id, @RequestBody VeiculoRequest request) {
        return service.salvarVeiculo(id, request.placa(), request.renavam(),
                request.identificacao(), request.daFrota(), request.tipoVeiculoId());
    }

    @PatchMapping("/veiculos/{id}/arquivar")
    public void arquivarVeiculo(@PathVariable UUID id) {
        service.arquivarVeiculo(id, true);
    }

    @PatchMapping("/veiculos/{id}/reativar")
    public void reativarVeiculo(@PathVariable UUID id) {
        service.arquivarVeiculo(id, false);
    }

    @DeleteMapping("/veiculos/{id}")
    public void excluirVeiculo(@PathVariable UUID id) {
        service.excluirVeiculo(id);
    }

    @PostMapping("/vinculos")
    public FrotaService.Vinculo vincularMotorista(@RequestBody VinculoRequest request) {
        return service.vincularMotorista(request.veiculoId(), request.motoristaId(), request.inicioVigencia());
    }

    @PostMapping("/vinculos/encerrar")
    public void encerrarVinculo(@RequestBody EncerrarVinculoRequest request) {
        service.encerrarVinculo(request.veiculoId(), request.motoristaId(), request.inicioVigencia(), request.fimVigencia());
    }

    @DeleteMapping("/vinculos")
    public void excluirVinculo(@RequestParam UUID veiculoId, @RequestParam UUID motoristaId,
            @RequestParam LocalDate inicioVigencia) {
        service.excluirVinculo(veiculoId, motoristaId, inicioVigencia);
    }
}
