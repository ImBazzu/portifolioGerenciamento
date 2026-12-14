package br.com.imbazzu.secretariaTransporte.veiculo.application.command.atribuirVeiculo;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoCommandPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoQueryPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento;
import br.com.imbazzu.secretariaTransporte.agendamento.core.service.AgendamentoValidacao;
import br.com.imbazzu.secretariaTransporte.agendamento.core.service.CompatibilidadeVeiculoAgendamento;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.DadosInvalidosException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.OperacaoNaoPermitidaException;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AgendamentoCommandAtribuirVeiculoHandler {

    private final AgendamentoCommandPorta comandos;
    private final AgendamentoQueryPorta consultas;

    @Transactional
    public void handler(AgendamentoCommandAtribuirVeiculo command) {
        var agendamento = AgendamentoValidacao.buscarAgendamento(consultas, command.idAgendamento());
        var veiculo = obterVeiculo(command.idVeiculo());
        var ocupantes = consultas.listarAgendamentos(agendamento.getData()).stream()
                .filter(item -> command.idVeiculo().equals(item.getIdVeiculoAberto()))
                .toList();
        atribuir(agendamento, veiculo, ocupantes);
    }

    @Transactional
    public void handler(AgendamentoCommandAtribuirVeiculos command) {
        if (command.idsAgendamentos() == null || command.idsAgendamentos().isEmpty()) {
            throw new DadosInvalidosException("Selecione ao menos um passageiro para inserir no veículo");
        }
        if (command.idsAgendamentos().size() > 100) {
            throw new DadosInvalidosException("Não é possível inserir mais de 100 passageiros de uma vez");
        }
        if (new HashSet<>(command.idsAgendamentos()).size() != command.idsAgendamentos().size()) {
            throw new DadosInvalidosException("A seleção contém passageiros duplicados");
        }

        var veiculo = obterVeiculo(command.idVeiculo());
        var ocupantes = new ArrayList<>(consultas.listarAgendamentos(veiculo.data()).stream()
                .filter(item -> command.idVeiculo().equals(item.getIdVeiculoAberto()))
                .toList());
        var selecionados = new ArrayList<Agendamento>();
        for (UUID idAgendamento : command.idsAgendamentos()) {
            var agendamento = AgendamentoValidacao.buscarAgendamento(consultas, idAgendamento);
            validarAtribuicao(agendamento, veiculo, ocupantes);
            selecionados.add(agendamento);
            ocupantes.add(agendamento);
        }
        selecionados.forEach(agendamento -> salvarAtribuicao(agendamento, veiculo));
    }

    private VeiculoAberto obterVeiculo(UUID idVeiculo) {
        return consultas.buscarVeiculo(idVeiculo)
                .orElseThrow(() -> new EntidadeNaoEncontradoException(
                        "Veículo aberto não encontrado: " + idVeiculo));
    }

    private void atribuir(Agendamento agendamento, VeiculoAberto veiculo, List<Agendamento> ocupantes) {
        validarAtribuicao(agendamento, veiculo, ocupantes);
        salvarAtribuicao(agendamento, veiculo);
    }

    private void validarAtribuicao(Agendamento agendamento, VeiculoAberto veiculo, List<Agendamento> ocupantes) {
        if (!agendamento.getData().equals(veiculo.data())) {
            throw new DadosInvalidosException("O agendamento e o veículo devem pertencer ao mesmo dia");
        }
        if (agendamento.getIdVeiculoAberto() != null) {
            throw new OperacaoNaoPermitidaException(
                    "O agendamento já está atribuído a um veículo físico");
        }
        if (!CompatibilidadeVeiculoAgendamento.capacidadeDisponivel(veiculo, ocupantes, agendamento)) {
            throw new OperacaoNaoPermitidaException(
                    "O veículo não possui assentos suficientes para este passageiro e seus acompanhantes");
        }
    }

    private void salvarAtribuicao(Agendamento agendamento, VeiculoAberto veiculo) {
        var tolerancia = veiculo.calculaHorarioSaida()
                ? consultas.buscarToleranciaSeparacao(agendamento.getIdLista(), veiculo.idTipoVeiculo())
                        .orElse(Duration.ZERO)
                : Duration.ZERO;
        agendamento.atribuirVeiculo(veiculo.id(), veiculo.idTipoVeiculo(), tolerancia);
        comandos.salvar(agendamento);
    }
}
