package br.com.imbazzu.frontSpring.pessoa.core.dto;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;

class PessoaRequestDtoTest {

    private final jakarta.validation.Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void aceitaEnderecoEmBranco() {
        var pessoa = new PessoaRequestDto(
                "Ana Souza", "", UUID.randomUUID(), "", "52998224725", "11987654321", false);
        assertTrue(validator.validate(pessoa).isEmpty());
    }

    @Test
    void validaCamposOpcionaisEFormatos() {
        var pessoa = new PessoaRequestDto("Ana Souza", " abc ", UUID.randomUUID(), " 123456789 ",
                "529.982.247-24", "(11) 9876-5432", false);
        Set<String> campos = validator.validate(pessoa).stream()
                .map(erro -> erro.getPropertyPath().toString()).collect(Collectors.toSet());
        assertEquals(Set.of("observacao", "endereco", "cpf", "telefone"), campos);
    }

    @Test
    void aceitaValoresFormatadosELimitesAposRemoverEspacos() {
        var pessoa = new PessoaRequestDto("Ana Souza", " 12345 ", UUID.randomUUID(), " 1234567890 ",
                "529.982.247-25", "(11) 9 8765-4321", false);
        assertTrue(validator.validate(pessoa).isEmpty());
        assertTrue(validator.validate(new PessoaRequestDto("Ana Souza", "   ", UUID.randomUUID(), " ",
                "52998224725", "11987654321", false)).isEmpty());
        assertTrue(validator.validate(new PessoaRequestDto("Ana Souza", "", UUID.randomUUID(), "",
                "111.111.111-11", "11987654321", false)).stream()
                .anyMatch(erro -> erro.getPropertyPath().toString().equals("cpf")));
    }
}
