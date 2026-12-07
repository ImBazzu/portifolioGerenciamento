package br.com.imbazzu.frontSpring.relatorio.controller;

import java.text.Collator;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class AnalisePeriodo {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MM/uuuu");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private AnalisePeriodo() {}

    public record Contagem(String nome, long ativos, long cancelados) {
        public long total() { return ativos + cancelados; }
    }

    public record Destino(String cidade, String destino, long ativos, long cancelados) {}
    public record Ponto(String nome, long quantidade) {}
    public record Dia(LocalDate data, long quantidade) {}
    public record Saida(String horario, String cidade, long quantidade) {}
    public record Resultado(int total, List<Contagem> listas, List<Contagem> cidades,
            List<Destino> destinos, List<Dia> dias, List<Ponto> meses, List<Saida> saidas) {}

    private record ChaveDestino(Object cidade, Object destino) {}
    private record ChaveSaida(String horario, Object cidade) {}

    private static final class Acumulador {
        final String nome;
        final String detalhe;
        long ativos;
        long cancelados;

        Acumulador(String nome, String detalhe) {
            this.nome = nome;
            this.detalhe = detalhe;
        }

        void adicionar(boolean cancelado) {
            if (cancelado) cancelados++;
            else ativos++;
        }

        Contagem contagem() { return new Contagem(nome, ativos, cancelados); }
    }

    public static Resultado montar(String secao, LocalDate inicio, LocalDate fim, List<PassageiroPeriodo> registros) {
        if (inicio.isAfter(fim)) throw new IllegalArgumentException("Data inicial posterior à data final");
        var collator = Collator.getInstance(PT_BR);
        Comparator<String> ordem = collator::compare;
        Map<Object, Acumulador> listas = new LinkedHashMap<>();
        Map<Object, Acumulador> cidades = new LinkedHashMap<>();
        Map<ChaveDestino, Acumulador> destinos = new LinkedHashMap<>();
        Map<LocalDate, Long> dias = new TreeMap<>();
        Map<YearMonth, Long> meses = new TreeMap<>();
        Map<ChaveSaida, Acumulador> saidas = new LinkedHashMap<>();

        for (var registro : registros) {
            boolean cancelado = Boolean.TRUE.equals(registro.cancelado());
            if ("listas".equals(secao)) {
                listas.computeIfAbsent(chave(registro.idLista(), registro.lista()),
                        ignored -> new Acumulador(nome(registro.lista(), "Lista não informada"), null))
                        .adicionar(cancelado);
            } else if ("cidades-destinos".equals(secao)) {
                var cidade = chave(registro.idCidade(), registro.cidade());
                var destino = chave(registro.idDestino(), registro.destino());
                cidades.computeIfAbsent(cidade,
                        ignored -> new Acumulador(nome(registro.cidade(), "Cidade não informada"), null))
                        .adicionar(cancelado);
                destinos.computeIfAbsent(new ChaveDestino(cidade, destino),
                        ignored -> new Acumulador(nome(registro.cidade(), "Cidade não informada"),
                                nome(registro.destino(), "Destino não informado")))
                        .adicionar(cancelado);
            } else if ("agendamentos".equals(secao) && !cancelado) {
                dias.merge(registro.data(), 1L, Long::sum);
                meses.merge(YearMonth.from(registro.data()), 1L, Long::sum);
                var horario = registro.horarioSaida() == null ? "Não informado" : HORA.format(registro.horarioSaida());
                var chave = new ChaveSaida(horario, chave(registro.idCidade(), registro.cidade()));
                saidas.computeIfAbsent(chave,
                        ignored -> new Acumulador(horario, nome(registro.cidade(), "Cidade não informada")))
                        .adicionar(false);
            }
        }

        var linhasListas = listas.values().stream().map(Acumulador::contagem)
                .sorted(Comparator.comparing(Contagem::nome, ordem)).toList();
        var linhasCidades = cidades.values().stream().map(Acumulador::contagem)
                .sorted(Comparator.comparingLong(Contagem::total).reversed().thenComparing(Contagem::nome, ordem)).toList();
        var linhasDestinos = destinos.values().stream()
                .map(item -> new Destino(item.nome, item.detalhe, item.ativos, item.cancelados))
                .sorted(Comparator.comparing(Destino::cidade, ordem).thenComparing(Destino::destino, ordem)).toList();
        var linhasDias = dias.entrySet().stream().map(item -> new Dia(item.getKey(), item.getValue())).toList();
        var linhasMeses = meses.entrySet().stream()
                .map(item -> new Ponto(MES.format(item.getKey()), item.getValue())).toList();
        var linhasSaidas = saidas.values().stream().map(item -> new Saida(item.nome, item.detalhe, item.ativos))
                .sorted(Comparator.comparing(Saida::horario, ordem)
                        .thenComparing(Comparator.comparingLong(Saida::quantidade).reversed())
                        .thenComparing(Saida::cidade, ordem)).toList();
        return new Resultado(registros.size(), linhasListas, linhasCidades, linhasDestinos,
                linhasDias, linhasMeses, linhasSaidas);
    }

    private static Object chave(UUID id, String nome) {
        return id != null ? id : nome;
    }

    private static String nome(String valor, String ausente) {
        return valor == null || valor.isEmpty() ? ausente : valor;
    }
}
