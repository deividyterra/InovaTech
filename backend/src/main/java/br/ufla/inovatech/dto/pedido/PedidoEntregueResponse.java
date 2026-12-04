package br.ufla.inovatech.dto.pedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoEntregueResponse (
    Integer id,
    Integer numeroMesa,
    String nomeComanda,
    String garcom,
    LocalDateTime entregueEm,
    List<ItemEntregueResponse> itens,
    BigDecimal valorTotal
){}
