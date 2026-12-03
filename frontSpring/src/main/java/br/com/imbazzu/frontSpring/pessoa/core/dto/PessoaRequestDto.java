package br.com.imbazzu.frontSpring.pessoa.core.dto;

import java.util.UUID;
import org.hibernate.validator.constraints.br.CPF;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PessoaRequestDto(
        @NotBlank @Size(min = 3, max = 59) String nome,
        @Size(max = 249)
        @Pattern(regexp = "(?s)\\s*(?:\\S.{3,}\\S)?\\s*", message = "Observação deve possuir pelo menos 5 caracteres")
        String observacao,
        @NotNull UUID especificacaoId,
        @Size(max = 249)
        @Pattern(regexp = "(?s)\\s*(?:\\S.{8,}\\S)?\\s*", message = "Endereço deve possuir pelo menos 10 caracteres")
        String endereco,
        @NotBlank(message = "Informe o CPF")
        @Pattern(regexp = "(?!([0-9])(?:\\1|[.\\-])*$)(?:\\d{11}|\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2})",
                message = "CPF inválido")
        @CPF(message = "CPF inválido")
        String cpf,
        @NotBlank(message = "Informe o telefone")
        @Pattern(regexp = "\\(?\\d{2}\\)?\\s?\\d\\s?\\d{4}-?\\d{4}",
                message = "Formato de telefone inválido. Use (DD) 9 XXXX-XXXX")
        String telefone,
        boolean buscarNaResidencia) {

    public PessoaRequestDto comDocumentosNormalizados() {
        return new PessoaRequestDto(nome, observacao, especificacaoId, endereco,
                cpf.replaceAll("\\D", ""), telefone.replaceAll("\\D", ""), buscarNaResidencia);
    }
}
