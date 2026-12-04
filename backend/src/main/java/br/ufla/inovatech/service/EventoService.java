package br.ufla.inovatech.service;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class EventoService {

    private static final long TEMPO_CONEXAO = Duration.ofMinutes(10).toMillis();

    private final Map<SseEmitter, Integer> conexoes = new ConcurrentHashMap<>();

    //abre a conexão de eventos do usuário logado e confirma que ela está ativa.
    public SseEmitter conectar(Integer idUsuario){
        SseEmitter emitter = new SseEmitter(TEMPO_CONEXAO);
        conexoes.put(emitter, idUsuario);
        emitter.onCompletion(() -> conexoes.remove(emitter));
        emitter.onTimeout(() -> conexoes.remove(emitter));
        emitter.onError(erro -> conexoes.remove(emitter));
        enviar(emitter, "conectado", "ok");
        return emitter;
    }

    //avisa todos os usuários conectados que o kanban mudou, depois que a mudança foi gravada.
    @TransactionalEventListener(fallbackExecution = true)
    public void aoAlterarKanban(KanbanAlteradoEvento evento){
        for(SseEmitter emitter : conexoes.keySet()){
            enviar(emitter, "kanban", "atualizado");
        }
    }

    //envia a notificação somente para as conexões do usuário destinatário.
    @TransactionalEventListener(fallbackExecution = true)
    public void aoCriarNotificacao(NotificacaoCriadaEvento evento){
        for(Map.Entry<SseEmitter, Integer> conexao : conexoes.entrySet()){
            if (conexao.getValue().equals(evento.idUsuario())) {
                enviar(conexao.getKey(), "notificacao", evento.notificacao());
            }
        }
    }

    //envia um evento e descarta a conexão quando o usuário já desconectou.
    private void enviar(SseEmitter emitter, String nome, Object dados){
        try {
            emitter.send(SseEmitter.event().name(nome).data(dados, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            conexoes.remove(emitter);
        }
    }
}
