package br.com.imbazzu.secretariaTransporte.frota;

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
@Table(name = "observacoes_veiculo")
@Getter
@Setter
@NoArgsConstructor
public class ObservacaoVeiculoJpa {
    @Id
    private UUID id;

    @Column(name = "veiculo_id", nullable = false)
    private UUID veiculoId;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false, length = 1000)
    private String observacao;
}
