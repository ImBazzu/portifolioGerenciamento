package br.com.imbazzu.secretariaTransporte.frota;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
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

@RestController
@RequestMapping("/multas")
@RequiredArgsConstructor
public class MultaController {
    public record MultaRequest(UUID veiculoId, UUID motoristaId, UUID cidadeId,
            String placa, String renavam, LocalDate data, LocalTime hora, String codigoInfracao,
            BigDecimal valor, String numeroAuto, Integer pontos, String codigoBoleto) {}
    public record StatusRequest(StatusMulta status) {}
    public record TipificacaoRequest(String codigo, String descricao) {}

    private final FrotaService service;
    private final TipificacaoService tipificacoes;

    @GetMapping("/tipificacoes")
    public List<TipificacaoService.Tipificacao> tipificacoes() {
        return tipificacoes.listar();
    }

    @PostMapping("/tipificacoes")
    public void salvarTipificacao(@RequestBody TipificacaoRequest request) {
        tipificacoes.salvar(request.codigo(), request.descricao());
    }

    @GetMapping
    public List<FrotaService.Multa> listar(@RequestParam(defaultValue = "false") boolean arquivadas) {
        return service.listarMultas(arquivadas);
    }

    @GetMapping("/sugestoes")
    public List<FrotaService.MotoristaSugestao> sugestoes(
            @RequestParam UUID veiculoId, @RequestParam LocalDate data) {
        return service.sugerirMotoristas(veiculoId, data);
    }

    @PostMapping
    public FrotaService.Multa cadastrar(@RequestBody MultaRequest request) {
        return service.cadastrarMulta(request.veiculoId(), request.motoristaId(),
                request.cidadeId(), request.placa(), request.renavam(),
                request.data(), request.hora(), request.codigoInfracao(), request.valor(),
                request.numeroAuto(), request.pontos(), request.codigoBoleto());
    }

    @PutMapping("/{id}")
    public FrotaService.Multa editar(@PathVariable UUID id, @RequestBody MultaRequest request) {
        return service.editarMulta(id, request.veiculoId(), request.motoristaId(), request.cidadeId(),
                request.placa(), request.renavam(), request.data(), request.hora(), request.codigoInfracao(),
                request.valor(), request.numeroAuto(), request.pontos(), request.codigoBoleto());
    }

    @GetMapping("/{id}/relatorio")
    public FrotaService.RelatorioMulta relatorio(@PathVariable UUID id) {
        return service.relatorioMulta(id);
    }

    @PatchMapping("/{id}/status")
    public void atualizarStatus(@PathVariable UUID id, @RequestBody StatusRequest request) {
        service.atualizarStatusMulta(id, request.status());
    }

    @PatchMapping("/{id}/arquivar")
    public void arquivar(@PathVariable UUID id) {
        service.arquivarMulta(id, true);
    }

    @PatchMapping("/{id}/reativar")
    public void reativar(@PathVariable UUID id) {
        service.arquivarMulta(id, false);
    }

    @DeleteMapping("/{id}")
    public void excluir(@PathVariable UUID id) {
        service.excluirMulta(id);
    }
}
