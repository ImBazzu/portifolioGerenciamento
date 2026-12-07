package br.com.imbazzu.secretariaTransporte.frota;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "multas")
@Getter
@Setter
@NoArgsConstructor
public class MultaJpa {
    @Id
    private UUID id;

    @Column(name = "veiculo_id")
    private UUID veiculoId;

    @Column(name = "motorista_id")
    private UUID motoristaId;

    @Column(name = "cidade_id")
    private UUID cidadeId;

    @Column(name = "numero_auto", length = 50)
    private String numeroAuto;

    @Column(name = "codigo_infracao", length = 20)
    private String codigoInfracao;

    @Column(name = "pontos")
    private Integer pontos;

    @Column(name = "codigo_boleto", length = 44)
    private String codigoBoleto;

    @Column(nullable = false, length = 7)
    private String placa;

    @Column(nullable = false, length = 11)
    private String renavam;

    @Column(name = "data_infracao", nullable = false)
    private LocalDate dataInfracao;

    @Column(name = "hora_infracao", nullable = false)
    private LocalTime horaInfracao;

    @Column(nullable = false, length = 120)
    private String municipio;

    @Column(nullable = false, length = 200)
    private String tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusMulta status;

    @Column(name = "data_arquivado")
    private LocalDateTime dataArquivado;
}
