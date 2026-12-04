package br.ufla.inovatech.dto.notificacao;

import java.time.LocalDateTime;

public record NotificacaoResponse (
    Integer id,
    String tipo,
    String mensagem,
    Integer idPedido,
    LocalDateTime criadaEm
){}
