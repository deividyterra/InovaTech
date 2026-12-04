package br.ufla.inovatech.dto.pedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagamentoResponse (
    Integer id,
    Integer idPedido,
    BigDecimal valor,
    LocalDateTime pagoEm,
    String statusPedido
){}
