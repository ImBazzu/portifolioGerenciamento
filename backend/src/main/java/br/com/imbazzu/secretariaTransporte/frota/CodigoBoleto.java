package br.com.imbazzu.secretariaTransporte.frota;

import br.com.imbazzu.secretariaTransporte.compartilhados.excecoes.gerais.RegraDeNegocioException;

final class CodigoBoleto {
    private CodigoBoleto() {}

    static String normalizar(String entrada) {
        if (entrada == null || entrada.isBlank()) return null;
        if (!entrada.matches("[0-9.\\s-]+")) throw invalido();
        String digitos = entrada.replaceAll("[.\\s-]", "");
        String codigo;
        if (digitos.length() == 47 && digitos.charAt(0) != '8') {
            validarBloco(digitos.substring(0, 9), digitos.charAt(9), false);
            validarBloco(digitos.substring(10, 20), digitos.charAt(20), false);
            validarBloco(digitos.substring(21, 31), digitos.charAt(31), false);
            codigo = digitos.substring(0, 4) + digitos.charAt(32) + digitos.substring(33)
                    + digitos.substring(4, 9) + digitos.substring(10, 20) + digitos.substring(21, 31);
        } else if (digitos.length() == 48 && digitos.charAt(0) == '8') {
            boolean modulo11 = modulo11Arrecadacao(digitos);
            var builder = new StringBuilder();
            for (int i = 0; i < 48; i += 12) {
                String bloco = digitos.substring(i, i + 11);
                validarBloco(bloco, digitos.charAt(i + 11), modulo11);
                builder.append(bloco);
            }
            codigo = builder.toString();
        } else if (digitos.length() == 44) {
            codigo = digitos;
        } else {
            throw invalido();
        }
        if (codigo.charAt(0) == '8') {
            boolean modulo11 = modulo11Arrecadacao(codigo);
            validarBloco(codigo.substring(0, 3) + codigo.substring(4), codigo.charAt(3), modulo11);
        } else {
            String semDigito = codigo.substring(0, 4) + codigo.substring(5);
            int resto = somaModulo11(semDigito) % 11;
            int dv = 11 - resto;
            if (dv == 0 || dv == 10 || dv == 11) dv = 1;
            if (codigo.charAt(4) - '0' != dv) throw invalido();
        }
        return codigo;
    }

    private static boolean modulo11Arrecadacao(String codigo) {
        return switch (codigo.charAt(2)) {
            case '6', '7' -> false;
            case '8', '9' -> true;
            default -> throw invalido();
        };
    }

    private static void validarBloco(String dados, char digito, boolean modulo11) {
        int esperado;
        if (modulo11) {
            int resto = somaModulo11(dados) % 11;
            esperado = resto == 0 || resto == 1 ? 0 : resto == 10 ? 1 : 11 - resto;
        } else {
            int soma = 0;
            int peso = 2;
            for (int i = dados.length() - 1; i >= 0; i--) {
                int produto = (dados.charAt(i) - '0') * peso;
                soma += produto / 10 + produto % 10;
                peso = peso == 2 ? 1 : 2;
            }
            esperado = (10 - soma % 10) % 10;
        }
        if (digito - '0' != esperado) throw invalido();
    }

    private static int somaModulo11(String dados) {
        int soma = 0;
        int peso = 2;
        for (int i = dados.length() - 1; i >= 0; i--) {
            soma += (dados.charAt(i) - '0') * peso;
            peso = peso == 9 ? 2 : peso + 1;
        }
        return soma;
    }

    private static RegraDeNegocioException invalido() {
        return new RegraDeNegocioException("Código de boleto inválido. Informe o código de barras ou a linha digitável com dígitos verificadores válidos.");
    }
}
