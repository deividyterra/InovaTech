package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.notificacao.NotificacaoResponse;
import br.ufla.inovatech.model.Notificacao;
import br.ufla.inovatech.model.Pedido;
import br.ufla.inovatech.model.SolicitacaoEdicao;
import br.ufla.inovatech.model.SolicitacaoExclusao;
import br.ufla.inovatech.model.Usuario;
import br.ufla.inovatech.repository.NotificacaoRepository;
import br.ufla.inovatech.repository.UsuarioRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class NotificacaoService {

    private NotificacaoRepository notificacaoRepository;
    private UsuarioRepository usuarioRepository;
    private ApplicationEventPublisher eventos;

    //recebe os repositórios e o publicador usado para avisar os usuários conectados.
    public NotificacaoService(NotificacaoRepository notificacaoRepository,UsuarioRepository usuarioRepository,ApplicationEventPublisher eventos){
        this.notificacaoRepository = notificacaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.eventos = eventos;
    }

    //avisa somente o garçom que registrou o pedido que ele está pronto, informando a mesa.
    public void notificarPedidoPronto(Pedido pedido){
        criar(pedido.getGarcom(), pedido, "PEDIDO_PRONTO", "O Pedido da " + identificacao(pedido) + " está pronto.");
    }

    //avisa todos os gestores de pedidos sobre uma nova solicitação de edição ou de exclusão do pedido.
    public void notificarSolicitacaoEdicao(SolicitacaoEdicao solicitacao){
        Pedido pedido = solicitacao.getPedido();
        notificarSolicitacao(pedido, solicitacao.getGarcom(), "a edição", solicitacao.getDescricao());
    }

    public void notificarSolicitacaoExclusao(SolicitacaoExclusao solicitacao){
        notificarSolicitacao(solicitacao.getPedido(), solicitacao.getGarcom(), "a exclusão", solicitacao.getDescricao());
    }

    private void notificarSolicitacao(Pedido pedido, Usuario garcom, String acao, String descricao){
        String mensagem = "O Garçom " + garcom.getNome() + " solicitou " + acao + " do Pedido da "
            + identificacao(pedido) + ": " + descricao;
        for(Usuario gestor : usuarioRepository.findByPerfil("GESTOR_PEDIDOS")){
            criar(gestor, pedido, "SOLICITACAO_EDICAO", mensagem);
        }
    }

    //avisa o garçom que registrou o pedido que ele foi editado e por qual gestor de pedidos (RN35).
    public void notificarPedidoEditado(Pedido pedido){
        criar(pedido.getGarcom(), pedido, "PEDIDO_EDITADO", "O Pedido da " + identificacao(pedido)
                + " foi editado pelo Gestor de Pedidos " + pedido.getUltimoEditor().getNome() + ".");
    }

    //marca como lidas as notificações de solicitação do pedido, para todos os gestores, depois que elas foram respondidas.
    public void encerrarSolicitacoes(Integer idPedido){
        LocalDateTime agora = LocalDateTime.now();
        List<Notificacao> notificacoes = notificacaoRepository.findByPedidoIdAndTipoAndLidaFalse(idPedido, "SOLICITACAO_EDICAO");
        for(Notificacao n : notificacoes){
            n.setLida(true);
            n.setLidaEm(agora);
        }
        notificacaoRepository.saveAll(notificacoes);
    }

    //lista as notificações ainda não lidas do usuário, que ficam pendentes até ele abrir.
    public List<NotificacaoResponse> consultarPendentes(Integer idUsuario){
        List<Notificacao> notificacoes = notificacaoRepository.findByUsuarioIdAndLidaFalseOrderByCriadaEmAsc(idUsuario);
        List<NotificacaoResponse> responses = new ArrayList<>();
        for(Notificacao n : notificacoes){
            responses.add(paraResponse(n));
        }
        return responses;
    }

    //marca a notificação como lida, desde que ela seja do próprio usuário.
    public boolean marcarComoLida(Integer id, Integer idUsuario){
        Notificacao notificacao = notificacaoRepository.findById(id).orElse(null);
        if (notificacao == null) return false;

        if (!notificacao.getUsuario().getId().equals(idUsuario)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você só pode marcar as suas próprias notificações");
        }

        notificacao.setLida(true);
        notificacao.setLidaEm(LocalDateTime.now());
        notificacaoRepository.save(notificacao);
        return true;
    }

    //grava a notificação e pede o envio em tempo real ao destinatário.
    private void criar(Usuario usuario, Pedido pedido, String tipo, String mensagem){
        Notificacao notificacao = new Notificacao();
        notificacao.setUsuario(usuario);
        notificacao.setPedido(pedido);
        notificacao.setTipo(tipo);
        notificacao.setMensagem(mensagem);
        notificacao.setCriadaEm(LocalDateTime.now());
        notificacaoRepository.save(notificacao);

        eventos.publishEvent(new NotificacaoCriadaEvento(usuario.getId(), paraResponse(notificacao)));
    }

    //monta o texto que identifica o pedido pela mesa ou pela comanda.
    private String identificacao(Pedido pedido){
        return pedido.getNumeroMesa() != null
                ? "Mesa " + pedido.getNumeroMesa()
                : "Comanda " + pedido.getNomeComanda();
    }

    //converte a notificação para a resposta enviada ao usuário.
    private NotificacaoResponse paraResponse(Notificacao n){
        Integer idPedido = n.getPedido() != null ? n.getPedido().getId() : null;
        return new NotificacaoResponse(n.getId(), n.getTipo(), n.getMensagem(), idPedido, n.getCriadaEm());
    }

}
