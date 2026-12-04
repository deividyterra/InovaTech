package br.ufla.inovatech.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SessaoService {

    private final Map<String, Instant> ultimoAcesso = new ConcurrentHashMap<>();
    private final Duration inatividade;

    //carrega o tempo máximo de inatividade da sessão.
    public SessaoService(@Value("${sessao.inatividade-minutos}") long inatividadeMinutos) {
        this.inatividade = Duration.ofMinutes(inatividadeMinutos);
    }

    //cria uma nova sessão e remove as que já expiraram.
    public String iniciar() {
        Instant agora = Instant.now();
        ultimoAcesso.values().removeIf(acesso -> expirou(acesso, agora));

        String sessao = UUID.randomUUID().toString();
        ultimoAcesso.put(sessao, agora);
        return sessao;
    }

    //atualiza o último acesso da sessão, retornando false se ela expirou.
    public boolean renovar(String sessao) {
        if (sessao == null) return false;

        Instant agora = Instant.now();
        Instant acesso = ultimoAcesso.get(sessao);
        if (acesso == null) return false;
        if (expirou(acesso, agora)) {
            ultimoAcesso.remove(sessao);
            return false;
        }

        ultimoAcesso.put(sessao, agora);
        return true;
    }

    //remove a sessão, encerrando o acesso do token.
    public void encerrar(String sessao) {
        if (sessao == null) return;
        ultimoAcesso.remove(sessao);
    }

    //verifica se passou o tempo de inatividade desde o último acesso.
    private boolean expirou(Instant acesso, Instant agora) {
        return Duration.between(acesso, agora).compareTo(inatividade) > 0;
    }
}
