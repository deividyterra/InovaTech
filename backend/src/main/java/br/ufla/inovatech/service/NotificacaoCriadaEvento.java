package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.notificacao.NotificacaoResponse;

public record NotificacaoCriadaEvento(Integer idUsuario, NotificacaoResponse notificacao) {
}
