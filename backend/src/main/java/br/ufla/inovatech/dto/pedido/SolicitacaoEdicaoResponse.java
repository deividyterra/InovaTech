package br.ufla.inovatech.dto.pedido;

import java.time.LocalDateTime;

public record SolicitacaoEdicaoResponse (
    Integer id,
    Integer idPedido,
    String tipo,
    String garcom,
    String descricao,
    String status,
    LocalDateTime criadaEm
){}
