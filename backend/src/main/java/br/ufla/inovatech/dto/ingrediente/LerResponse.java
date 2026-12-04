package br.ufla.inovatech.dto.ingrediente;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LerResponse (
    Integer id,
    String nome,
    String unidadeMedida,
    BigDecimal quantidadeEstoque,
    LocalDateTime atualizadoEm
){}
