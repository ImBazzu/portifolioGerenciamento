package br.com.imbazzu.secretariaTransporte.agendamento.application.command.criar;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoCommandPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoQueryPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.service.AgendamentoValidacao;
import br.com.imbazzu.secretariaTransporte.agendamento.core.service.CompatibilidadeVeiculoAgendamento;
import br.com.imbazzu.secretariaTransporte.agendamento.core.service.RegraCadastroAgendamento;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.DadosInvalidosException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeDuplicadaException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.OperacaoNaoPermitidaException;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto;
import br.com.imbazzu.secretariaTransporte.veiculo.core.domain.FinalidadeAberturaVeiculo;
import lombok.RequiredArgsConstructor;

import java.util.HashMap;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AgendamentoCommandCriarHandler {

    private final AgendamentoCommandPorta comandos;
    private final AgendamentoQueryPorta consultas;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UUID handler(AgendamentoCommandCriar command) {
        var veiculosAbertos = consultas.listarVeiculos(command.data());
        consultas.bloquearPessoa(command.idPessoa());
        if (!command.confirmarMesmoDia() && consultas.existeAgendamento(command.data(), command.idPessoa())) {
            throw new EntidadeDuplicadaException(
                    "A pessoa já possui agendamento nesta data. Confirme para agendar novamente.");
        }

        var pessoa = AgendamentoValidacao.validarPessoa(consultas, command.idPessoa());
        AgendamentoValidacao.exigirPrioridadeAtiva(pessoa);
        if (command.acompanhantes() > pessoa.acompanhantes()
                || command.buscarNaResidencia() != pessoa.buscarNaResidencia()) {
            throw new DadosInvalidosException(
                    "A quantidade de acompanhantes excede o máximo da prioridade ou a busca na residência não corresponde aos dados da pessoa.");
        }
        long lugaresNecessarios = (long) command.acompanhantes() + 1;
        var destino = AgendamentoValidacao.validarDestino(consultas, command.idDestino());
        var horarioChegada = command.informarHorarioSaida()
                ? command.horarioChegada().plus(destino.tempoViagem())
                : command.horarioChegada();
        AgendamentoValidacao.validarLista(consultas, command.idLista());
        var tipo = consultas.buscarTipoVeiculo(command.idTipoVeiculo());
        if (!tipo.ativo()) {
            throw new OperacaoNaoPermitidaException("Não é possível agendar para um tipo de veículo arquivado");
        }
        boolean tipoCarro = VeiculoAberto.tipoCalculaHorarioSaida(tipo.nome());
        if (!tipoCarro && veiculosAbertos.stream()
                .noneMatch(veiculo -> veiculo.idTipoVeiculo().equals(command.idTipoVeiculo()))) {
            throw new OperacaoNaoPermitidaException(
                    "Abra pelo menos um veículo físico do tipo selecionado antes de agendar");
        }
        if (lugaresNecessarios > VeiculoAberto.capacidadeParaPassageiros(tipo.nome(), tipo.capacidade())) {
            throw new DadosInvalidosException("A quantidade de pessoas excede a capacidade do tipo de veículo");
        }

        var regrasCadastro = consultas.listarRegrasCadastro(command.idLista());
        var regra = command.idRegraCadastro() == null
                ? regrasCadastro.stream()
                        .filter(item -> !item.obrigacaoAnexo())
                        .filter(item -> item.idsVeiculos().contains(command.idTipoVeiculo()))
                        .filter(item -> RegraCadastroAgendamento.motivosNaoAplicacao(
                                item, pessoa, destino, command.data(), horarioChegada).isEmpty())
                        .filter(item -> !tipoCarro || consultas.buscarToleranciaSeparacao(
                                command.idLista(), command.idTipoVeiculo()).isPresent())
                        .findFirst()
                        .orElseThrow(() -> new OperacaoNaoPermitidaException(
                                "Nenhuma regra da lista aprova o tipo e os dados informados"))
                : regrasCadastro.stream()
                        .filter(item -> item.id().equals(command.idRegraCadastro()))
                        .findFirst()
                        .orElseThrow(() -> new EntidadeNaoEncontradoException(
                                "A regra de cadastro não pertence à lista informada"));
        RegraCadastroAgendamento.validar(
                regra, pessoa, destino, command.data(), horarioChegada, command.idTipoVeiculo());

        var tolerancia = tipoCarro
                ? consultas.buscarToleranciaSeparacao(command.idLista(), command.idTipoVeiculo())
                        .orElseThrow(() -> new OperacaoNaoPermitidaException(
                                "A lista não possui regra de tolerância para o tipo de veículo selecionado"))
                : java.time.Duration.ZERO;
        var agendamento = Agendamento.criar(
                command.data(),
                command.idPessoa(),
                command.idLista(),
                regra.id(),
                command.idTipoVeiculo(),
                command.idDestino(),
                destino.tempoViagem(),
                tolerancia,
                horarioChegada,
                pessoa.buscarNaResidencia(),
                command.acompanhantes(),
                java.util.Objects.requireNonNull(command.autorId(), "Autor é obrigatório"),
                command.observacao());
        if (command.abrirCarroEspecial()) {
            if (!tipoCarro || tipo.capacidade() != 4 || command.idVeiculo() != null || !command.informarHorarioSaida()) {
                throw new DadosInvalidosException("Informe carro, lista especial e horário de saída para este atendimento");
            }
            var finalidade = consultas.finalidadeEspecialLista(command.idLista())
                    .filter(valor -> valor.equals("EMERGENCIA") || valor.equals("ALTA"))
                    .map(FinalidadeAberturaVeiculo::valueOf)
                    .orElseThrow(() -> new DadosInvalidosException("Selecione uma lista de emergência ou alta ativa"));
            var veiculo = comandos.salvar(new VeiculoAberto(
                    UUID.randomUUID(), command.data(), tipo.id(), tipo.nome(), VeiculoAberto.CAPACIDADE_CARRO,
                    null, command.horarioChegada(), false, null, finalidade, command.idLista()));
            agendamento.atribuirVeiculo(veiculo.id(), veiculo.idTipoVeiculo(), tolerancia);
        }
        if (!tipoCarro || command.idVeiculo() != null) {
            if (command.idVeiculo() == null) {
                throw new OperacaoNaoPermitidaException(
                        "Selecione o veículo físico para ônibus, van ou outro tipo não carro");
            }
            var veiculo = veiculosAbertos.stream()
                    .filter(item -> item.id().equals(command.idVeiculo()))
                    .findFirst()
                    .orElseThrow(() -> new EntidadeNaoEncontradoException(
                            "Veículo físico não encontrado para esta data"));
            if (!veiculo.idTipoVeiculo().equals(command.idTipoVeiculo())) {
                throw new DadosInvalidosException(
                        "O veículo físico selecionado não corresponde ao tipo aprovado");
            }
            if (tipoCarro && veiculo.finalidadeAbertura() == FinalidadeAberturaVeiculo.AJUSTE) {
                throw new OperacaoNaoPermitidaException(
                        "Passageiros de carros de ajuste devem ser atribuídos pela página de carros");
            }
            if (tipoCarro && !command.idLista().equals(veiculo.idListaAbertura())) {
                throw new OperacaoNaoPermitidaException(
                        "O agendamento deve usar a lista vinculada à abertura do carro");
            }
            var agendamentosDoDia = consultas.listarAgendamentos(command.data());
            var ocupantes = agendamentosDoDia.stream()
                    .filter(item -> command.idVeiculo().equals(item.getIdVeiculoAberto()))
                    .toList();
            var slots = new HashMap<UUID, CompatibilidadeVeiculoAgendamento.Slot>();
            agendamentosDoDia.forEach(item -> slots.put(
                    item.getId(), CompatibilidadeVeiculoAgendamento.criarSlot(item)));
            slots.put(agendamento.getId(), CompatibilidadeVeiculoAgendamento.criarSlot(agendamento));
            if (!CompatibilidadeVeiculoAgendamento.compativel(
                    veiculo, ocupantes, CompatibilidadeVeiculoAgendamento.criarSlot(agendamento), slots)) {
                throw new OperacaoNaoPermitidaException(
                        "O veículo selecionado não atende à capacidade ou aos horários deste passageiro");
            }
            agendamento.atribuirVeiculo(veiculo.id(), veiculo.idTipoVeiculo(), tolerancia);
        }
        return comandos.salvar(agendamento);
    }
}
