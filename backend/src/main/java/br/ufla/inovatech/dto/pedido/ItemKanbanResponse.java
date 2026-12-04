package br.ufla.inovatech.dto.pedido;

public record ItemKanbanResponse (
    Integer id,
    String prato,
    Integer quantidade,
    String observacao,
    String status,
    String chef
){}
