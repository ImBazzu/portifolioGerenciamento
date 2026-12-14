package br.com.imbazzu.secretariaTransporte.frota;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.compartilhados.adapter.outbound.persistence.mapper.PageMapper;
import br.com.imbazzu.secretariaTransporte.compartilhados.domain.pagination.ResultadoPaginado;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeDuplicadaException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.EntidadeNaoEncontradoException;
import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;
import br.com.imbazzu.secretariaTransporte.agendamento.core.porta.out.AgendamentoQueryPorta;
import br.com.imbazzu.secretariaTransporte.agendamento.core.service.CompatibilidadeVeiculoAgendamento;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaJpa;
import br.com.imbazzu.secretariaTransporte.motorista.MotoristaRepository;
import br.com.imbazzu.secretariaTransporte.localidades.adapters.out.entiadeJpa.CidadeJpa;
import br.com.imbazzu.secretariaTransporte.localidades.adapters.out.repositorio.CidadeRepository;
import br.com.imbazzu.secretariaTransporte.tipoVeiculo.adpter.out.entidadeJpa.TipoVeiculoJpa;
import br.com.imbazzu.secretariaTransporte.tipoVeiculo.adpter.out.repositorio.TipoVeiculoQueryRepository;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.entidadeJpa.VeiculoAgendaJpa;
import br.com.imbazzu.secretariaTransporte.veiculo.adpter.out.repositorio.VeiculoAgendaRepository;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class FrotaService {
    public record Veiculo(UUID id, String placa, String renavam, String identificacao, boolean daFrota,
            UUID tipoVeiculoId, String tipoVeiculoNome, LocalDateTime dataArquivado,
            List<Vinculo> motoristas) {}
    public record Observacao(UUID id, LocalDate data, String observacao) {}
    public record Vinculo(UUID motoristaId, String motoristaNome, UUID veiculoId, String placa,
            LocalDate inicioVigencia, LocalDate fimVigencia) {}
    public record MotoristaSugestao(UUID id, String nome) {}
    public record Multa(UUID id, UUID veiculoId, UUID motoristaId, String motoristaNome,
            String placa, String renavam, LocalDate data, LocalTime hora, String municipio,
            String tipo, BigDecimal valor, UUID cidadeId, StatusMulta status,
            LocalDateTime dataArquivado, String numeroAuto, String codigoInfracao,
            Integer pontos, String codigoBoleto) {}
    public record TipoVeiculo(UUID id, String nome, int capacidade) {}
    public record Cidade(UUID id, String nome, String estado) {}
    public record ViagemRelatorio(LocalDate data, String motoristaNome, String tipoVeiculo, String identificacao,
            LocalTime horarioSaida, LocalTime horarioChegada, LocalTime horarioSaidaReal) {}
    public record RelatorioMulta(Multa multa, List<MotoristaSugestao> sugestoes,
            List<ViagemRelatorio> viagens) {}

    private final VeiculoFrotaRepository veiculos;
    private final MotoristaVeiculoRepository vinculos;
    private final MultaRepository multas;
    private final MotoristaRepository motoristas;
    private final CidadeRepository cidades;
    private final TipoVeiculoQueryRepository tiposVeiculo;
    private final VeiculoAgendaRepository viagens;
    private final TipificacaoRepository tipificacoes;
    private final AgendamentoQueryPorta agenda;
    private final ObservacaoVeiculoRepository observacoes;

    @Autowired
    public FrotaService(VeiculoFrotaRepository veiculos, MotoristaVeiculoRepository vinculos,
            MultaRepository multas, MotoristaRepository motoristas, CidadeRepository cidades,
            TipoVeiculoQueryRepository tiposVeiculo, VeiculoAgendaRepository viagens,
            TipificacaoRepository tipificacoes, AgendamentoQueryPorta agenda,
            ObservacaoVeiculoRepository observacoes) {
        this.veiculos = veiculos;
        this.vinculos = vinculos;
        this.multas = multas;
        this.motoristas = motoristas;
        this.cidades = cidades;
        this.tiposVeiculo = tiposVeiculo;
        this.viagens = viagens;
        this.tipificacoes = tipificacoes;
        this.agenda = agenda;
        this.observacoes = observacoes;
    }

    public FrotaService(VeiculoFrotaRepository veiculos, MotoristaVeiculoRepository vinculos,
            MultaRepository multas, MotoristaRepository motoristas, CidadeRepository cidades,
            TipoVeiculoQueryRepository tiposVeiculo, VeiculoAgendaRepository viagens,
            TipificacaoRepository tipificacoes, AgendamentoQueryPorta agenda) {
        this(veiculos, vinculos, multas, motoristas, cidades, tiposVeiculo, viagens,
                tipificacoes, agenda, null);
    }

    public FrotaService(VeiculoFrotaRepository veiculos, MotoristaVeiculoRepository vinculos,
            MultaRepository multas, MotoristaRepository motoristas) {
        this(veiculos, vinculos, multas, motoristas, null, null, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<Veiculo> listarVeiculos() {
        return listarVeiculos(false);
    }

    @Transactional(readOnly = true)
    public List<Veiculo> listarVeiculos(boolean arquivados) {
        var registros = arquivados ? veiculos.findAllByDataArquivadoIsNotNullOrderByPlacaAsc()
                : veiculos.findAllByDataArquivadoIsNullOrderByPlacaAsc();
        var tipos = tiposVeiculo == null ? Map.<UUID, String>of()
                : tiposVeiculo.findAllById(registros.stream().map(VeiculoFrotaJpa::getTipoVeiculoId)
                        .filter(id -> id != null).distinct().toList()).stream()
                        .collect(Collectors.toMap(TipoVeiculoJpa::getId, TipoVeiculoJpa::getNome));
        return registros.stream().map(v -> respostaVeiculo(v, tipos.get(v.getTipoVeiculoId()))).toList();
    }

    @Transactional(readOnly = true)
    public ResultadoPaginado<Observacao> listarObservacoes(UUID veiculoId, int pagina, int tamanho,
            String busca, LocalDate inicio, LocalDate fim) {
        if (pagina < 0 || tamanho < 1 || tamanho > 100) {
            throw new RegraDeNegocioException("Página ou tamanho de página inválido.");
        }
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new RegraDeNegocioException("A data inicial não pode ser posterior à data final.");
        }
        if (!veiculos.existsById(veiculoId)) {
            throw new EntidadeNaoEncontradoException("Veículo não encontrado.");
        }
        return PageMapper.toDomain(observacoes.buscar(veiculoId, busca == null ? "" : busca.trim(),
                inicio, fim, PageRequest.of(pagina, tamanho)).map(FrotaService::respostaObservacao));
    }

    @Transactional(readOnly = true)
    public List<MotoristaSugestao> listarMotoristasAtivos() {
        return motoristas.findAllByDataArquivadoIsNullOrderByNomeAsc().stream()
                .map(motorista -> new MotoristaSugestao(motorista.getId(), motorista.getNome()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TipoVeiculo> listarTiposVeiculo() {
        return tiposVeiculo.findAllByDataArquivadoIsNullOrderByNomeAsc().stream()
                .map(tipo -> new TipoVeiculo(tipo.getId(), tipo.getNome(), tipo.getCapacidade()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Cidade> listarCidadesAtivas() {
        return cidades.findAllByDataArquivadoIsNullOrderByNomeAsc().stream()
                .map(cidade -> new Cidade(cidade.getId(), cidade.getNome(), cidade.getEstado().name()))
                .toList();
    }

    @Transactional
    public Veiculo salvarVeiculo(UUID id, String placa, String renavam, String identificacao, boolean daFrota) {
        return salvarVeiculo(id, placa, renavam, identificacao, daFrota, null);
    }

    @Transactional
    public Veiculo salvarVeiculo(UUID id, String placa, String renavam, String identificacao,
            boolean daFrota, UUID tipoVeiculoId) {
        String placaNormalizada = normalizarPlaca(placa);
        String renavamNormalizado = normalizarRenavam(renavam);
        validarTexto(identificacao, 100, "A identificação deve ter até 100 caracteres.", true);
        UUID atual = id == null ? UUID.randomUUID() : id;
        if (veiculos.existsByPlacaAndIdNot(placaNormalizada, atual)) {
            throw new EntidadeDuplicadaException("Já existe um veículo cadastrado com esta placa.");
        }
        if (veiculos.existsByRenavamAndIdNot(renavamNormalizado, atual)) {
            throw new EntidadeDuplicadaException("Já existe um veículo cadastrado com este Renavam.");
        }
        var veiculo = id == null ? new VeiculoFrotaJpa()
                : veiculos.findById(id).orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
        if (veiculo.getDataArquivado() != null) {
            throw new RegraDeNegocioException("Reative o veículo antes de alterá-lo.");
        }
        if (tipoVeiculoId != null) {
            var tipoVeiculo = tiposVeiculo.findById(tipoVeiculoId)
                    .orElseThrow(() -> new EntidadeNaoEncontradoException("Tipo de veículo não encontrado."));
            if (tipoVeiculo.getDataArquivado() != null) {
                throw new RegraDeNegocioException("O tipo de veículo está arquivado.");
            }
        }
        veiculo.setId(atual);
        veiculo.setPlaca(placaNormalizada);
        veiculo.setRenavam(renavamNormalizado);
        veiculo.setIdentificacao(identificacao == null || identificacao.isBlank() ? null : identificacao.trim());
        veiculo.setDaFrota(daFrota);
        veiculo.setTipoVeiculoId(tipoVeiculoId);
        try {
            veiculos.saveAndFlush(veiculo);
        } catch (DataIntegrityViolationException e) {
            if (causadaPor(e, "uk_veiculo_frota_placa")) {
                throw new EntidadeDuplicadaException("Já existe um veículo cadastrado com esta placa.");
            }
            if (causadaPor(e, "uk_veiculo_frota_renavam")) {
                throw new EntidadeDuplicadaException("Já existe um veículo cadastrado com este Renavam.");
            }
            throw e;
        }
        String nomeTipo = tipoVeiculoId == null || tiposVeiculo == null ? null
                : tiposVeiculo.findById(tipoVeiculoId).map(TipoVeiculoJpa::getNome).orElse(null);
        return respostaVeiculo(veiculo, nomeTipo);
    }

    @Transactional
    public Observacao adicionarObservacao(UUID veiculoId, LocalDate data, String observacao) {
        var veiculo = veiculos.findById(veiculoId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
        if (veiculo.getDataArquivado() != null) {
            throw new RegraDeNegocioException("Reative o veículo antes de registrar observações.");
        }
        if (data == null) {
            throw new RegraDeNegocioException("Informe a data da observação.");
        }
        validarTexto(observacao, 1000, "A observação deve ter até 1000 caracteres.", false);
        var registro = new ObservacaoVeiculoJpa();
        registro.setId(UUID.randomUUID());
        registro.setVeiculoId(veiculoId);
        registro.setData(data);
        registro.setObservacao(observacao.trim());
        return respostaObservacao(observacoes.save(registro));
    }

    @Transactional
    public void excluirObservacao(UUID veiculoId, UUID observacaoId) {
        var veiculo = veiculos.findById(veiculoId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
        if (veiculo.getDataArquivado() != null) {
            throw new RegraDeNegocioException("Reative o veículo antes de excluir observações.");
        }
        var registro = observacoes.findByIdAndVeiculoId(observacaoId, veiculoId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Observação não encontrada."));
        observacoes.delete(registro);
    }

    @Transactional
    public void arquivarVeiculo(UUID id, boolean arquivar) {
        var veiculo = veiculos.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
        veiculo.setDataArquivado(arquivar ? LocalDateTime.now() : null);
    }

    @Transactional
    public void excluirVeiculo(UUID id) {
        var veiculo = veiculos.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
        if (vinculos.existsByVeiculo_Id(id) || multas.existsByVeiculoId(id)
                || (observacoes != null && observacoes.existsByVeiculoId(id))
                || (viagens != null && viagens.existsByIdVeiculoFrota(id))) {
            throw new RegraDeNegocioException(
                    "Veículo com histórico de motoristas, observações ou multas não pode ser excluído; arquive-o.");
        }
        try {
            veiculos.delete(veiculo);
            veiculos.flush();
        } catch (DataIntegrityViolationException e) {
            throw new RegraDeNegocioException(
                    "Veículo possui registros vinculados e não pode ser excluído; arquive-o.");
        }
    }

    @Transactional
    public Vinculo vincularMotorista(UUID veiculoId, UUID motoristaId, LocalDate inicioVigencia) {
        if (veiculoId == null || motoristaId == null) {
            throw new RegraDeNegocioException("Selecione o veículo e o motorista.");
        }
        if (inicioVigencia == null) throw new RegraDeNegocioException("Informe a data de início do vínculo.");
        var veiculo = veiculos.findById(veiculoId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
        if (veiculo.getDataArquivado() != null) {
            throw new RegraDeNegocioException("Reative o veículo antes de vincular motoristas.");
        }
        var motorista = motoristas.bloquear(motoristaId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
        if (motorista.getDataArquivado() != null) {
            throw new RegraDeNegocioException("Não é possível vincular um motorista arquivado.");
        }

        var historico = vinculos.buscarHistoricoMotorista(motoristaId);
        var existente = historico.stream()
                .filter(item -> item.getInicioVigencia().equals(inicioVigencia))
                .findFirst().orElse(null);
        if (existente != null) {
            throw new RegraDeNegocioException("Já existe um vínculo iniciado nesta data; o histórico não pode ser substituído.");
        }
        if (historico.stream().anyMatch(item -> item.getVeiculo().getId().equals(veiculoId)
                && !item.getInicioVigencia().isAfter(inicioVigencia)
                && (item.getFimVigencia() == null || !item.getFimVigencia().isBefore(inicioVigencia)))) {
            throw new RegraDeNegocioException("Este motorista já está vinculado ao veículo nesta data.");
        }
        if (historico.stream().anyMatch(item -> item.getFimVigencia() != null
                && item.getFimVigencia().equals(inicioVigencia))) {
            throw new RegraDeNegocioException("Já existe um vínculo encerrado nesta data. Inicie o novo vínculo no dia seguinte.");
        }
        var novo = new MotoristaVeiculoJpa();
        novo.setId(UUID.randomUUID());
        novo.setMotorista(motorista);
        novo.setVeiculo(veiculo);
        novo.setInicioVigencia(inicioVigencia);
        historico.add(novo);
        historico.sort(Comparator.comparing(MotoristaVeiculoJpa::getInicioVigencia));
        for (int i = 0; i + 1 < historico.size(); i++) {
            LocalDate limite = historico.get(i + 1).getInicioVigencia().minusDays(1);
            var atualVinculo = historico.get(i);
            if (atualVinculo.getFimVigencia() == null || atualVinculo.getFimVigencia().isAfter(limite)) {
                atualVinculo.setFimVigencia(limite);
            }
        }
        vinculos.saveAllAndFlush(historico);
        return respostaVinculo(novo);
    }

    @Transactional
    public void encerrarVinculo(UUID veiculoId, UUID motoristaId, LocalDate inicio, LocalDate fim) {
        if (veiculoId == null || motoristaId == null || inicio == null || fim == null) {
            throw new RegraDeNegocioException("Informe o vínculo e o último dia da vigência.");
        }
        motoristas.bloquear(motoristaId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
        var vinculo = vinculos.buscarHistoricoMotorista(motoristaId).stream()
                .filter(v -> v.getVeiculo().getId().equals(veiculoId) && v.getInicioVigencia().equals(inicio))
                .findFirst().orElseThrow(() -> new EntidadeNaoEncontradoException("Vínculo não encontrado."));
        if (fim.isBefore(inicio) || (vinculo.getFimVigencia() != null && fim.isAfter(vinculo.getFimVigencia()))) {
            throw new RegraDeNegocioException("O último dia deve estar dentro da vigência do vínculo.");
        }
        vinculo.setFimVigencia(fim);
    }

    @Transactional
    public void excluirVinculo(UUID veiculoId, UUID motoristaId, LocalDate inicio) {
        if (veiculoId == null || motoristaId == null || inicio == null) {
            throw new RegraDeNegocioException("Informe o vínculo a excluir.");
        }
        motoristas.bloquear(motoristaId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
        var vinculo = vinculos.buscarHistoricoMotorista(motoristaId).stream()
                .filter(v -> v.getVeiculo().getId().equals(veiculoId) && v.getInicioVigencia().equals(inicio))
                .findFirst().orElseThrow(() -> new EntidadeNaoEncontradoException("Vínculo não encontrado."));
        if (viagens.existeViagemNoVinculo(motoristaId, veiculoId, inicio, vinculo.getFimVigencia())) {
            throw new RegraDeNegocioException("Este vínculo possui viagens e não pode ser excluído.");
        }
        vinculos.delete(vinculo);
    }

    @Transactional(readOnly = true)
    public List<MotoristaSugestao> sugerirMotoristas(UUID veiculoId, LocalDate data) {
        if (data == null) throw new RegraDeNegocioException("Informe a data da infração.");
        var veiculo = veiculos.findById(veiculoId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
        return vinculos.buscarMotoristasQueViajaram(veiculoId, data).stream()
                .map(item -> new MotoristaSugestao((UUID) item[0], (String) item[1]))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Multa> listarMultas() {
        return listarMultas(false);
    }

    @Transactional(readOnly = true)
    public List<Multa> listarMultas(boolean arquivadas) {
        var registros = arquivadas
                ? multas.findAllByDataArquivadoIsNotNullOrderByDataInfracaoDescHoraInfracaoDescIdDesc()
                : multas.findAllByDataArquivadoIsNullOrderByDataInfracaoDescHoraInfracaoDescIdDesc();
        var ids = registros.stream().map(MultaJpa::getMotoristaId).filter(id -> id != null).distinct().toList();
        Map<UUID, String> nomes = motoristas.findAllById(ids).stream()
                .collect(Collectors.toMap(MotoristaJpa::getId, MotoristaJpa::getNome));
        var cidadeIds = registros.stream().map(MultaJpa::getCidadeId).filter(id -> id != null).distinct().toList();
        Map<UUID, String> municipios = cidades == null ? Map.of() : cidades.findAllById(cidadeIds).stream()
                .collect(Collectors.toMap(CidadeJpa::getId, cidade -> cidade.getNome() + " - " + cidade.getEstado().name()));
        return registros.stream().map(multa -> respostaMulta(multa,
                nomes.get(multa.getMotoristaId()), municipios.get(multa.getCidadeId()))).toList();
    }

    @Transactional
    public Multa cadastrarMulta(UUID veiculoId, UUID motoristaId, String placa, String renavam,
            LocalDate data, LocalTime hora, String municipio, String tipo, BigDecimal valor) {
        return cadastrarMulta(null, veiculoId, motoristaId, null, placa, renavam, data, hora, municipio, tipo, valor,
                null, null, null, null);
    }

    @Transactional
    public Multa cadastrarMulta(UUID veiculoId, UUID motoristaId, UUID cidadeId, String placa, String renavam,
            LocalDate data, LocalTime hora, String tipo, BigDecimal valor) {
        return cadastrarMulta(null, veiculoId, motoristaId, cidadeId, placa, renavam,
                data, hora, municipioAtivo(cidadeId), tipo, valor, null, null, null, null);
    }

    @Transactional
    public Multa cadastrarMulta(UUID veiculoId, UUID motoristaId, UUID cidadeId, String placa, String renavam,
            LocalDate data, LocalTime hora, String codigoInfracao, BigDecimal valor,
            String numeroAuto, Integer pontos, String codigoBoleto) {
        return salvarMulta(null, veiculoId, motoristaId, cidadeId, placa, renavam, data, hora,
                codigoInfracao, valor, numeroAuto, pontos, codigoBoleto);
    }

    @Transactional
    public Multa editarMulta(UUID id, UUID veiculoId, UUID motoristaId, UUID cidadeId, String placa, String renavam,
            LocalDate data, LocalTime hora, String codigoInfracao, BigDecimal valor,
            String numeroAuto, Integer pontos, String codigoBoleto) {
        var multa = multas.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Multa não encontrada."));
        if (multa.getDataArquivado() != null) {
            throw new RegraDeNegocioException("Reative a multa antes de editá-la.");
        }
        return salvarMulta(multa, veiculoId, motoristaId, cidadeId, placa, renavam, data, hora,
                codigoInfracao, valor, numeroAuto, pontos, codigoBoleto);
    }

    private Multa salvarMulta(MultaJpa existente, UUID veiculoId, UUID motoristaId, UUID cidadeId,
            String placa, String renavam, LocalDate data, LocalTime hora, String codigoInfracao,
            BigDecimal valor, String numeroAuto, Integer pontos, String codigoBoleto) {
        validarTexto(numeroAuto, 50, "Informe o número do auto com até 50 caracteres.", false);
        if (pontos == null || pontos < 0 || pontos > 99) {
            throw new RegraDeNegocioException("Informe a quantidade de pontos entre 0 e 99.");
        }
        if (codigoInfracao == null || codigoInfracao.isBlank()) {
            throw new RegraDeNegocioException("Selecione uma tipificação cadastrada.");
        }
        var tipificacao = tipificacoes.findById(codigoInfracao.trim())
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Código de infração não cadastrado."));
        String boleto = CodigoBoleto.normalizar(codigoBoleto);
        String municipio = existente != null && cidadeId != null && cidadeId.equals(existente.getCidadeId())
                ? existente.getMunicipio() : municipioAtivo(cidadeId);
        String descricao = existente != null && tipificacao.getCodigo().equals(existente.getCodigoInfracao())
                ? existente.getTipo() : tipificacao.getDescricao();
        return cadastrarMulta(existente, veiculoId, motoristaId, cidadeId, placa, renavam,
                data, hora, municipio, descricao, valor,
                numeroAuto.trim(), tipificacao.getCodigo(), pontos, boleto);
    }

    private String municipioAtivo(UUID cidadeId) {
        if (cidadeId == null || cidades == null) throw new RegraDeNegocioException("Selecione a cidade da infração.");
        var cidade = cidades.findById(cidadeId)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Cidade não encontrada."));
        if (cidade.getDataArquivado() != null) throw new RegraDeNegocioException("A cidade está arquivada.");
        return cidade.getNome() + " - " + cidade.getEstado().name();
    }

    private Multa cadastrarMulta(MultaJpa existente, UUID veiculoId, UUID motoristaId, UUID cidadeId,
            String placa, String renavam, LocalDate data, LocalTime hora, String municipio,
            String tipo, BigDecimal valor, String numeroAuto, String codigoInfracao,
            Integer pontos, String codigoBoleto) {
        if (data == null || hora == null) throw new RegraDeNegocioException("Data e horário da infração são obrigatórios.");
        validarTexto(municipio, 120, "Informe um município com até 120 caracteres.", false);
        validarTexto(tipo, 200, "Informe um tipo de multa com até 200 caracteres.", false);
        if (valor == null || valor.signum() <= 0 || valor.scale() > 2) {
            throw new RegraDeNegocioException("O valor da multa deve ser maior que zero e ter até duas casas decimais.");
        }

        VeiculoFrotaJpa veiculo = null;
        if (veiculoId != null) {
            veiculo = veiculos.findById(veiculoId)
                    .orElseThrow(() -> new EntidadeNaoEncontradoException("Veículo não encontrado."));
            boolean mesmoVeiculo = existente != null && veiculoId.equals(existente.getVeiculoId());
            if (veiculo.getDataArquivado() != null && !mesmoVeiculo) {
                throw new RegraDeNegocioException("Reative o veículo antes de registrar uma multa.");
            }
            placa = mesmoVeiculo ? existente.getPlaca() : veiculo.getPlaca();
            renavam = mesmoVeiculo ? existente.getRenavam() : veiculo.getRenavam();
        } else {
            placa = normalizarPlaca(placa);
            renavam = normalizarRenavam(renavam);
        }

        MotoristaJpa motorista = null;
        if (motoristaId != null) {
            motorista = motoristas.findById(motoristaId)
                    .orElseThrow(() -> new EntidadeNaoEncontradoException("Motorista não encontrado."));
        }
        var multa = existente == null ? new MultaJpa() : existente;
        if (existente == null) {
            multa.setId(UUID.randomUUID());
            multa.setStatus(StatusMulta.PENDENTE);
        }
        multa.setVeiculoId(veiculo == null ? null : veiculo.getId());
        multa.setMotoristaId(motorista == null ? null : motorista.getId());
        multa.setCidadeId(cidadeId);
        multa.setPlaca(placa);
        multa.setRenavam(renavam);
        multa.setDataInfracao(data);
        multa.setHoraInfracao(hora);
        multa.setMunicipio(municipio.trim());
        multa.setTipo(tipo.trim());
        multa.setValor(valor.setScale(2));
        multa.setNumeroAuto(numeroAuto);
        multa.setCodigoInfracao(codigoInfracao);
        multa.setPontos(pontos);
        multa.setCodigoBoleto(codigoBoleto);
        return respostaMulta(multas.save(multa), motorista == null ? null : motorista.getNome(), municipio);
    }

    @Transactional
    public void atualizarStatusMulta(UUID id, StatusMulta status) {
        if (status == null) throw new RegraDeNegocioException("Informe o status da multa.");
        var multa = multas.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Multa não encontrada."));
        multa.setStatus(status);
    }

    @Transactional
    public void arquivarMulta(UUID id, boolean arquivar) {
        var multa = multas.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Multa não encontrada."));
        multa.setDataArquivado(arquivar ? LocalDateTime.now() : null);
    }

    @Transactional
    public void excluirMulta(UUID id) {
        var multa = multas.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Multa não encontrada."));
        multas.delete(multa);
    }

    @Transactional(readOnly = true)
    public RelatorioMulta relatorioMulta(UUID id) {
        var multa = multas.findById(id)
                .orElseThrow(() -> new EntidadeNaoEncontradoException("Multa não encontrada."));
        var motoristaNome = multa.getMotoristaId() == null ? null
                : motoristas.findById(multa.getMotoristaId()).map(MotoristaJpa::getNome).orElse(null);
        String municipio = multa.getMunicipio();
        if (multa.getCidadeId() != null && cidades != null) {
            municipio = cidades.findById(multa.getCidadeId())
                    .map(cidade -> cidade.getNome() + " - " + cidade.getEstado().name()).orElse(municipio);
        }
        var resposta = respostaMulta(multa, motoristaNome, municipio);
        List<MotoristaSugestao> sugestoes = multa.getVeiculoId() == null ? List.of()
                : sugerirMotoristas(multa.getVeiculoId(), multa.getDataInfracao());
        var motoristaIds = multa.getMotoristaId() == null
                ? sugestoes.stream().map(MotoristaSugestao::id).toList()
                : List.of(multa.getMotoristaId());
        var nomes = motoristas.findAllById(motoristaIds).stream()
                .collect(Collectors.toMap(MotoristaJpa::getId, MotoristaJpa::getNome));
        var registrosViagem = viagens == null ? List.<VeiculoAgendaJpa>of()
                : viagens.findByDataOrderById(multa.getDataInfracao()).stream()
                        .filter(v -> motoristaIds.contains(v.getIdMotorista()))
                        .sorted(Comparator.comparing(VeiculoAgendaJpa::getHorarioSaida,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                                .thenComparing(VeiculoAgendaJpa::getId))
                        .toList();
        var passageiros = registrosViagem.isEmpty() ? List.<br.com.imbazzu.secretariaTransporte.agendamento.core.domain.Agendamento>of()
                : agenda.listarAgendamentos(multa.getDataInfracao());
        var veiculosAgenda = registrosViagem.isEmpty()
                ? Map.<UUID, br.com.imbazzu.secretariaTransporte.veiculo.core.domain.VeiculoAberto>of()
                : agenda.listarVeiculos(multa.getDataInfracao()).stream()
                        .collect(Collectors.toMap(v -> v.id(), v -> v));
        var listaViagens = registrosViagem.stream().map(v -> {
            var viagem = java.util.Objects.requireNonNull(veiculosAgenda.get(v.getId()), "Viagem não encontrada na agenda");
            return new ViagemRelatorio(v.getData(), nomes.get(v.getIdMotorista()),
                    v.getNomeTipoVeiculo(), v.getIdentificacao(),
                    CompatibilidadeVeiculoAgendamento.horarioSaidaDoVeiculo(viagem, passageiros),
                    v.getHorarioChegada(), v.getSaidaConfirmadaEm() == null ? null : v.getSaidaConfirmadaEm().toLocalTime());
        }).toList();
        var idsComViagens = registrosViagem.stream().map(VeiculoAgendaJpa::getIdMotorista).distinct().toList();
        var motoristasRelatorio = sugestoes.stream()
                .filter(s -> idsComViagens.contains(s.id()) || multa.getMotoristaId() != null)
                .map(s -> new MotoristaSugestao(s.id(), nomes.getOrDefault(s.id(), s.nome()))).toList();
        return new RelatorioMulta(resposta, motoristasRelatorio, listaViagens);
    }

    private Veiculo respostaVeiculo(VeiculoFrotaJpa veiculo, String tipoVeiculoNome) {
        var motoristasVinculados = vinculos.buscarHistoricoVeiculo(veiculo.getId()).stream()
                .map(FrotaService::respostaVinculo).toList();
        return new Veiculo(veiculo.getId(), veiculo.getPlaca(), veiculo.getRenavam(),
                veiculo.getIdentificacao(), veiculo.isDaFrota(), veiculo.getTipoVeiculoId(),
                tipoVeiculoNome, veiculo.getDataArquivado(), motoristasVinculados);
    }

    private static Observacao respostaObservacao(ObservacaoVeiculoJpa observacao) {
        return new Observacao(observacao.getId(), observacao.getData(), observacao.getObservacao());
    }

    private static Vinculo respostaVinculo(MotoristaVeiculoJpa vinculo) {
        return new Vinculo(vinculo.getMotorista().getId(), vinculo.getMotorista().getNome(),
                vinculo.getVeiculo().getId(), vinculo.getVeiculo().getPlaca(),
                vinculo.getInicioVigencia(), vinculo.getFimVigencia());
    }

    private static Multa respostaMulta(MultaJpa multa, String nomeMotorista, String municipio) {
        return new Multa(multa.getId(), multa.getVeiculoId(), multa.getMotoristaId(), nomeMotorista,
                multa.getPlaca(), multa.getRenavam(), multa.getDataInfracao(), multa.getHoraInfracao(),
                municipio == null ? multa.getMunicipio() : municipio, multa.getTipo(), multa.getValor(),
                multa.getCidadeId(), multa.getStatus(), multa.getDataArquivado(), multa.getNumeroAuto(),
                multa.getCodigoInfracao(), multa.getPontos(), multa.getCodigoBoleto());
    }

    private static String normalizarPlaca(String placa) {
        String valor = placa == null ? "" : placa.replace("-", "").replace(" ", "").toUpperCase();
        if (!valor.matches("[A-Z]{3}[0-9][A-Z0-9][0-9]{2}")) {
            throw new RegraDeNegocioException("Informe uma placa válida (ex.: ABC1234 ou ABC1D23).");
        }
        return valor;
    }

    private static String normalizarRenavam(String renavam) {
        String valor = renavam == null ? "" : renavam.trim();
        if (!valor.matches("[0-9]{11}")) {
            throw new RegraDeNegocioException("O Renavam deve conter 11 números.");
        }
        return valor;
    }

    private static void validarTexto(String valor, int maximo, String mensagem, boolean opcional) {
        if ((!opcional && (valor == null || valor.isBlank()))
                || (valor != null && valor.trim().length() > maximo)) {
            throw new RegraDeNegocioException(mensagem);
        }
    }

    private static boolean causadaPor(Throwable e, String constraint) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa.getMessage() != null && causa.getMessage().contains(constraint)) return true;
        }
        return false;
    }
}
