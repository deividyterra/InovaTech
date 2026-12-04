package br.ufla.inovatech.dto.pedido;

public record ItemStatusResponse (
    Integer id,
    Integer idPedido,
    String status,
    String statusPedido
){}
