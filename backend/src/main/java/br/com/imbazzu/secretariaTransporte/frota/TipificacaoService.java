package br.com.imbazzu.secretariaTransporte.frota;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TipificacaoService {
    private final TipificacaoRepository repository;

    public record Tipificacao(String codigo, String descricao) {}

    @Transactional(readOnly = true)
    public List<Tipificacao> listar() {
        return repository.findAllByOrderByCodigoAsc().stream()
                .map(item -> new Tipificacao(item.getCodigo(), item.getDescricao())).toList();
    }

    @Transactional
    public void salvar(String codigo, String descricao) {
        if (codigo == null || !codigo.trim().matches("[0-9]{3}-[0-9]/[0-9]")) {
            throw new RegraDeNegocioException("Informe o código no formato 745-5/0.");
        }
        if (descricao == null || descricao.isBlank() || descricao.trim().length() > 200) {
            throw new RegraDeNegocioException("Informe uma descrição com até 200 caracteres.");
        }
        var item = repository.findById(codigo.trim()).orElseGet(TipificacaoJpa::new);
        item.setCodigo(codigo.trim());
        item.setDescricao(descricao.trim());
        repository.save(item);
    }
}
