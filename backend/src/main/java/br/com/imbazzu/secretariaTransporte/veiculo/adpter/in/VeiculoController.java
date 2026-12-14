package br.com.imbazzu.secretariaTransporte.veiculo.adpter.in;

import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto.AbrirVeiculoRequestDto;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto.AgendamentoAtualizarRequestDto;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto.AgendamentoResponseDto;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto.VeiculoAbertoAtualizarRequestDto;
import br.com.imbazzu.secretariaTransporte.agendamento.adpter.in.controller.dto.VeiculoAbertoResponseDto;
import br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoQueryPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.service.CompatibilidadeVeiculoAgendamento;
import br.com.imbazzu.secretariaTransporte.auditoria.application.AuditoriaService;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.abrirVeiculo.AgendamentoCommandAbrirVeiculo;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.abrirVeiculo.AgendamentoCommandAbrirVeiculoHandler;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.confirmarSaida.AgendamentoCommandConfirmarSaida;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.confirmarSaida.AgendamentoCommandConfirmarSaidaHandler;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.atribuirVeiculo.AgendamentoCommandAtribuirVeiculo;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.atribuirVeiculo.AgendamentoCommandAtribuirVeiculos;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.atribuirVeiculo.AgendamentoCommandAtribuirVeiculoHandler;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.atualizar.AgendamentoCommandAtualizar;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.atualizar.AgendamentoCommandAtualizarHandler;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.atualizarVeiculo.AgendamentoCommandAtualizarVeiculo;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.atualizarVeiculo.AgendamentoCommandAtualizarVeiculoHandler;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.removerVeiculo.AgendamentoCommandRemoverVeiculo;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.removerVeiculo.AgendamentoCommandRemoverVeiculoHandler;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.removerVeiculoAberto.AgendamentoCommandRemoverVeiculoAberto;
import br.com.imbazzu.secretariaTransporte.veiculo.application.command.removerVeiculoAberto.AgendamentoCommandRemoverVeiculoAbertoHandler;
import br.com.imbazzu.secretariaTransporte.veiculo.application.query.listarVeiculos.AgendamentoQueryListarVeiculos;
import br.com.imbazzu.secretariaTransporte.veiculo.application.query.listarVeiculos.AgendamentoQueryListarVeiculosHandler;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/agendamentos")
@RequiredArgsConstructor
public class VeiculoController {
    public record AtribuirPassageirosRequest(@NotEmpty @Size(max = 100) List<@NotNull UUID> idsAgendamentos) {}

    private final AgendamentoCommandAbrirVeiculoHandler abrirVeiculoHandler;
    private final AgendamentoCommandConfirmarSaidaHandler confirmarSaidaHandler;
    private final AgendamentoCommandAtualizarVeiculoHandler atualizarVeiculoHandler;
    private final AgendamentoCommandRemoverVeiculoAbertoHandler removerVeiculoAbertoHandler;
    private final AgendamentoCommandAtualizarHandler atualizarHandler;
    private final AgendamentoCommandAtribuirVeiculoHandler atribuirVeiculoHandler;
    private final AgendamentoCommandRemoverVeiculoHandler removerVeiculoHandler;
    private final AgendamentoQueryListarVeiculosHandler listarVeiculosHandler;
    private final AgendamentoQueryPorta consultas;
    private final AuditoriaService auditoria;

    @DeleteMapping("/veiculos/{id}")
    @Transactional
    public ResponseEntity<Void> removerVeiculoAberto(
            @PathVariable UUID id,
            @AuthenticationPrincipal UUID usuarioId) {
        var veiculo = consultas.buscarVeiculo(id)
                    .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo aberto não encontrado: " + id));
        var agendamentosAtribuidos = consultas.listarAgendamentos(veiculo.data()).stream()
                .filter(agendamento -> id.equals(agendamento.getIdVeiculoAberto()))
                .toList();
        auditoria.registrar(usuarioId, "VIAGEM", id, "Viagem excluída", "registro");
        removerVeiculoAbertoHandler.handler(new AgendamentoCommandRemoverVeiculoAberto(id));
        agendamentosAtribuidos.forEach(agendamento -> auditoria.registrar(
                usuarioId, "AGENDAMENTO", agendamento.getId(), "Veículo removido do agendamento", "veículo"));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/dias/{data}/veiculos")
    @Transactional
    public ResponseEntity<VeiculoAbertoResponseDto> abrirVeiculo(
            @PathVariable LocalDate data,
            @RequestBody @Valid AbrirVeiculoRequestDto request,
            @AuthenticationPrincipal UUID usuarioId) {
        var veiculo = abrirVeiculoHandler.handler(new AgendamentoCommandAbrirVeiculo(
                data, request.idTipoVeiculo(), request.identificacao(), request.horarioSaida(),
                request.finalidadeAbertura(), request.idListaAbertura(), request.capacidadePassageiros()));
        auditoria.registrar(usuarioId, "VIAGEM", veiculo.id(), "Viagem criada",
                "data, tipo de veículo, identificação, capacidade, horário de saída");
        return ResponseEntity.created(URI.create("/api/agendamentos/dias/%s/veiculos/%s"
                .formatted(data, veiculo.id()))).body(toResponse(veiculo, List.of()));
    }

    @GetMapping("/dias/{data}/veiculos")
    public ResponseEntity<List<VeiculoAbertoResponseDto>> listarVeiculos(@PathVariable LocalDate data) {
        var veiculos = listarVeiculosHandler.handler(new AgendamentoQueryListarVeiculos(data));
        var agendamentos = consultas.listarAgendamentos(data);
        var response = veiculos.stream()
                .map(veiculo -> toResponse(veiculo, agendamentos))
                .toList();
        return ResponseEntity.ok(response);
    }

    @PutMapping("/veiculos/{id}")
    @Transactional
    public ResponseEntity<VeiculoAbertoResponseDto> atualizarVeiculo(
            @PathVariable UUID id,
            @RequestBody @Valid VeiculoAbertoAtualizarRequestDto request,
            @AuthenticationPrincipal UUID usuarioId) {
        var atual = consultas.buscarVeiculo(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo aberto não encontrado: " + id));
        var veiculo = atualizarVeiculoHandler.handler(new AgendamentoCommandAtualizarVeiculo(
                id, request.identificacao(), request.horarioSaida()));
        var camposAlterados = new ArrayList<String>();
        if (!Objects.equals(atual.identificacao(), veiculo.identificacao())) {
            camposAlterados.add("identificação");
        }
        if (!Objects.equals(atual.horarioSaida(), veiculo.horarioSaida())) {
            camposAlterados.add("horário de saída");
        }
        if (!camposAlterados.isEmpty()) {
            auditoria.registrar(usuarioId, "VIAGEM", id, "Viagem atualizada", String.join(", ", camposAlterados));
        }
        return ResponseEntity.ok(toResponse(veiculo, consultas.listarAgendamentos(veiculo.data())));
    }

    @PostMapping("/veiculos/{id}/confirmar-saida")
    @Transactional
    public ResponseEntity<Void> confirmarSaida(
            @PathVariable UUID id,
            @RequestBody(required = false) SaidaRequest request,
            @AuthenticationPrincipal UUID autorId) {
        confirmarSaidaHandler.handler(new AgendamentoCommandConfirmarSaida(id, autorId,
                request == null ? null : request.horario()));
        auditoria.registrar(autorId, "VIAGEM", id, "Saída da viagem confirmada", "confirmação de saída");
        return ResponseEntity.noContent().build();
    }

    public record SaidaRequest(java.time.LocalTime horario) {}

    @DeleteMapping("/veiculos/{id}/confirmar-saida")
    @Transactional
    public ResponseEntity<Void> desfazerConfirmacaoSaida(
            @PathVariable UUID id,
            @AuthenticationPrincipal UUID usuarioId) {
        confirmarSaidaHandler.desfazer(id);
        auditoria.registrar(usuarioId, "VIAGEM", id, "Confirmação de saída desfeita", "confirmação de saída");
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> atualizar(
            @PathVariable UUID id,
            @RequestBody @Valid AgendamentoAtualizarRequestDto request,
            @AuthenticationPrincipal UUID usuarioId) {
        var atual = consultas.buscarAgendamento(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Agendamento não encontrado: " + id));
        atualizarHandler.handler(new AgendamentoCommandAtualizar(
                id,
                request.idTipoVeiculo(),
                request.idDestino(),
                request.horarioChegada(),
                request.buscarNaResidencia(),
                request.acompanhantes(),
                request.idVeiculo(),
                request.observacao()));
        var camposAlterados = new ArrayList<String>();
        if (!atual.getIdTipoVeiculo().equals(request.idTipoVeiculo())) camposAlterados.add("tipo de veículo");
        if (!atual.getIdDestino().equals(request.idDestino())) camposAlterados.add("destino");
        if (!atual.getHorarioChegada().equals(request.horarioChegada())) camposAlterados.add("horário de chegada");
        if (atual.isBuscarNaResidencia() != request.buscarNaResidencia()) camposAlterados.add("busca na residência");
        if (atual.getAcompanhantes() != request.acompanhantes()) camposAlterados.add("acompanhantes");
        if (!Objects.equals(atual.getObservacao(), request.observacao())) camposAlterados.add("observação");
        if (!Objects.equals(atual.getIdVeiculoAberto(), request.idVeiculo())) camposAlterados.add("veículo");
        if (!camposAlterados.isEmpty()) {
            auditoria.registrar(usuarioId, "AGENDAMENTO", id, "Agendamento atualizado",
                    String.join(", ", camposAlterados));
        }
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/veiculo/{idVeiculo}")
    @Transactional
    public ResponseEntity<Void> atribuirManualmente(
            @PathVariable UUID id,
            @PathVariable UUID idVeiculo,
            @AuthenticationPrincipal UUID usuarioId) {
        var atual = consultas.buscarAgendamento(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Agendamento não encontrado: " + id));
        atribuirVeiculoHandler.handler(new AgendamentoCommandAtribuirVeiculo(id, idVeiculo));
        if (!Objects.equals(atual.getIdVeiculoAberto(), idVeiculo)) {
            auditoria.registrar(usuarioId, "AGENDAMENTO", id, "Veículo atribuído ao agendamento", "veículo");
        }
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/veiculos/{id}/passageiros")
    @Transactional
    public ResponseEntity<Void> atribuirVariosManualmente(
            @PathVariable UUID id,
            @RequestBody @Valid AtribuirPassageirosRequest request,
            @AuthenticationPrincipal UUID usuarioId) {
        atribuirVeiculoHandler.handler(new AgendamentoCommandAtribuirVeiculos(request.idsAgendamentos(), id));
        request.idsAgendamentos().forEach(idAgendamento -> auditoria.registrar(
                usuarioId, "AGENDAMENTO", idAgendamento, "Veículo atribuído ao agendamento", "veículo"));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/veiculo")
    @Transactional
    public ResponseEntity<Void> removerDoVeiculo(
            @PathVariable UUID id,
            @AuthenticationPrincipal UUID usuarioId) {
        var atual = consultas.buscarAgendamento(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Agendamento não encontrado: " + id));
        removerVeiculoHandler.handler(new AgendamentoCommandRemoverVeiculo(id));
        if (atual.getIdVeiculoAberto() != null) {
            auditoria.registrar(usuarioId, "AGENDAMENTO", id, "Veículo removido do agendamento", "veículo");
        }
        return ResponseEntity.noContent().build();
    }

    private VeiculoAbertoResponseDto toResponse(VeiculoAberto veiculo, List<Agendamento> agendamentos) {
        var passageiros = agendamentos.stream()
                .filter(agendamento -> veiculo.id().equals(agendamento.getIdVeiculoAberto()))
                .toList();
        return new VeiculoAbertoResponseDto(
                veiculo.id(),
                veiculo.data(),
                veiculo.idTipoVeiculo(),
                veiculo.nomeTipoVeiculo(),
                veiculo.capacidade(),
                veiculo.identificacao(),
                CompatibilidadeVeiculoAgendamento.horarioSaidaDoVeiculo(veiculo, passageiros),
                veiculo.saidaConfirmadaEm(),
                veiculo.finalidadeAbertura(),
                veiculo.idListaAbertura(),
                passageiros.stream().mapToInt(Agendamento::quantidadePessoas).sum(),
                passageiros.stream().map(this::toResponse).toList(),
                veiculo.horarioSaida(),
                CompatibilidadeVeiculoAgendamento.horarioSaidaSugerido(veiculo, passageiros),
                veiculo.horarioChegada());
    }

    private AgendamentoResponseDto toResponse(Agendamento agendamento) {
        return new AgendamentoResponseDto(
                agendamento.getId(),
                agendamento.getData(),
                agendamento.getIdPessoa(),
                agendamento.getIdLista(),
                agendamento.getIdRegraCadastro(),
                agendamento.getIdTipoVeiculo(),
                agendamento.getIdDestino(),
                agendamento.getHorarioChegada(),
                CompatibilidadeVeiculoAgendamento.horarioSaidaNecessario(agendamento),
                agendamento.isBuscarNaResidencia(),
                agendamento.getAcompanhantes(),
                agendamento.getIdVeiculoAberto(),
                List.of(),
                agendamento.getAutorNome(),
                agendamento.getObservacao());
    }
}
