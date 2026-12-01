package br.com.imbazzu.secretariaTransporte.auditoria.adapter.out.persistencia;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "auditoria_eventos")
@Getter
@Setter
@NoArgsConstructor
public class AuditoriaEventoJpa {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "entidade_tipo", nullable = false, length = 30)
    private String entidadeTipo;

    @Column(name = "entidade_id", nullable = false, updatable = false)
    private UUID entidadeId;

    @Column(name = "acao", nullable = false, length = 100)
    private String acao;

    @Column(name = "campos_alterados", nullable = false, length = 1000)
    private String camposAlterados;

    @Column(name = "ocorrido_em", nullable = false, updatable = false)
    private LocalDateTime ocorridoEm;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private UUID usuarioId;

    @Column(name = "usuario_nome", nullable = false, length = 150, updatable = false)
    private String usuarioNome;

    @Column(name = "pessoa_cpf", length = 11, updatable = false)
    private String pessoaCpf;

    @Column(name = "data_referencia", updatable = false)
    private LocalDate dataReferencia;

    @Column(name = "tipo_veiculo_nome", length = 100, updatable = false)
    private String tipoVeiculoNome;

    @Column(name = "motorista_nome", length = 150, updatable = false)
    private String motoristaNome;
}
