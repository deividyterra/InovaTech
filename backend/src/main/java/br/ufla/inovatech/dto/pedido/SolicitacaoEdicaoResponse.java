package br.ufla.inovatech.dto.pedido;

import java.time.LocalDateTime;

//solicitação do garçom para editar ou excluir um pedido; tipo é EDICAO ou EXCLUSAO.
public record SolicitacaoEdicaoResponse (
    Integer id,
    Integer idPedido,
    String tipo,
    String garcom,
    String descricao,
    String status,
    LocalDateTime criadaEm
){}
