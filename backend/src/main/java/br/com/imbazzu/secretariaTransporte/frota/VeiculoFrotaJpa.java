package br.com.imbazzu.secretariaTransporte.frota;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "veiculos_frota")
@Getter
@Setter
@NoArgsConstructor
public class VeiculoFrotaJpa {
    @Id
    private UUID id;

    @Column(nullable = false, length = 7)
    private String placa;

    @Column(nullable = false, length = 11)
    private String renavam;

    @Column(length = 100)
    private String identificacao;

    @Column(name = "da_frota", nullable = false)
    private boolean daFrota;

    @Column(name = "tipo_veiculo_id")
    private UUID tipoVeiculoId;

    @Column(name = "data_arquivado")
    private LocalDateTime dataArquivado;
}
