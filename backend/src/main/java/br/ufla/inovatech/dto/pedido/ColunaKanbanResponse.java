package br.ufla.inovatech.dto.pedido;

import java.util.List;

public record ColunaKanbanResponse (
    String status,
    List<PedidoKanbanResponse> pedidos
){}
