package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.UsuarioTokenDTO;
import br.ufla.inovatech.dto.pedido.AtualizaStatusItemRequest;
import br.ufla.inovatech.dto.pedido.ColunaKanbanResponse;
import br.ufla.inovatech.dto.pedido.CriarPedidoRequest;
import br.ufla.inovatech.dto.pedido.ItemEntregueResponse;
import br.ufla.inovatech.dto.pedido.ItemKanbanResponse;
import br.ufla.inovatech.dto.pedido.ItemStatusResponse;
import br.ufla.inovatech.dto.pedido.PagamentoResponse;
import br.ufla.inovatech.dto.pedido.PedidoEntregueResponse;
import br.ufla.inovatech.dto.pedido.PedidoKanbanResponse;
import br.ufla.inovatech.dto.pedido.SolicitacaoEdicaoRequest;
import br.ufla.inovatech.dto.pedido.SolicitacaoEdicaoResponse;
import br.ufla.inovatech.model.HistoricoStatus;
import br.ufla.inovatech.model.ItemPedido;
import br.ufla.inovatech.model.Pagamento;
import br.ufla.inovatech.model.Pedido;
import br.ufla.inovatech.model.Prato;
import br.ufla.inovatech.model.SolicitacaoEdicao;
import br.ufla.inovatech.repository.HistoricoStatusRepository;
import br.ufla.inovatech.repository.ItemPedidoRepository;
import br.ufla.inovatech.repository.PagamentoRepository;
import br.ufla.inovatech.repository.PedidoRepository;
import br.ufla.inovatech.repository.PratoRepository;
import br.ufla.inovatech.repository.SolicitacaoEdicaoRepository;
import br.ufla.inovatech.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PedidoService {

    private static final List<String> COLUNAS_KANBAN = List.of("AGUARDANDO_CONFIRMACAO", "EM_PREPARO", "PRONTO", "ENTREGUE");

    private final PedidoRepository pedidoRepository;
    private final ItemPedidoRepository itemPedidoRepository;
    private final SolicitacaoEdicaoRepository solicitacaoEdicaoRepository;
    private final HistoricoStatusRepository historicoStatusRepository;
    private final PagamentoRepository pagamentoRepository;
    private final PratoRepository pratoRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoService notificacaoService;
    private final TokenService tokenService;
    private final ApplicationEventPublisher eventos;
    private final Duration tempoConfirmacao;

    //recebe os repositórios e serviços usados no fluxo dos pedidos e o Tempo de Confirmação configurado.
    public PedidoService(PedidoRepository pedidoRepository,
                         ItemPedidoRepository itemPedidoRepository,
                         SolicitacaoEdicaoRepository solicitacaoEdicaoRepository,
                         HistoricoStatusRepository historicoStatusRepository,
                         PagamentoRepository pagamentoRepository,
                         PratoRepository pratoRepository,
                         UsuarioRepository usuarioRepository,
                         NotificacaoService notificacaoService,
                         TokenService tokenService,
                         ApplicationEventPublisher eventos,
                         @Value("${pedido.tempo-confirmacao-minutos}") long tempoConfirmacaoMinutos) {
        this.pedidoRepository = pedidoRepository;
        this.itemPedidoRepository = itemPedidoRepository;
        this.solicitacaoEdicaoRepository = solicitacaoEdicaoRepository;
        this.historicoStatusRepository = historicoStatusRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.pratoRepository = pratoRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoService = notificacaoService;
        this.tokenService = tokenService;
        this.eventos = eventos;
        this.tempoConfirmacao = Duration.ofMinutes(tempoConfirmacaoMinutos);
    }

    //valida o token e se o perfil do usuário está entre os perfis permitidos na rota.
    public HttpStatus validarPerfil(String token, String... perfis) {
        if (!tokenService.tokenValido(token)) return HttpStatus.UNAUTHORIZED;
        if (!List.of(perfis).contains(tokenService.extrairPerfil(token))) return HttpStatus.FORBIDDEN;
        return HttpStatus.OK;
    }

    //registra um novo pedido criado pelo garçom e seus respectivos itens.
    @Transactional
    public PedidoKanbanResponse criarPedido(CriarPedidoRequest request, UsuarioTokenDTO garcom) {
        LocalDateTime agora = LocalDateTime.now();

        Pedido pedido = new Pedido();
        pedido.setGarcom(usuarioRepository.getReferenceById(garcom.id()));
        pedido.setNumeroMesa(request.numeroMesa());
        pedido.setNomeComanda(request.nomeComanda());
        pedido.setStatus("AGUARDANDO_CONFIRMACAO");
        pedido.setCriadoEm(agora);
        pedido = pedidoRepository.save(pedido);

        for (CriarPedidoRequest.ItemPedidoRequest itemReq : request.itens()) {
            Prato prato = pratoRepository.findById(itemReq.idPrato())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Prato não encontrado"));

            if (Boolean.FALSE.equals(prato.getAtivo())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "O prato selecionado está indisponível");
            }

            ItemPedido item = new ItemPedido();
            item.setPedido(pedido);
            item.setPrato(prato);
            item.setQuantidade(itemReq.quantidade());
            item.setValorPedido(prato.getPreco().multiply(BigDecimal.valueOf(itemReq.quantidade())));
            item.setObservacao(itemReq.observacao());
            item.setStatus("NA_FILA");

            itemPedidoRepository.save(item);
            pedido.getItens().add(item);
        }

        registrarHistorico(pedido, null, pedido.getStatus(), garcom.id());
        eventos.publishEvent(new KanbanAlteradoEvento());

        return paraKanbanResponse(pedido, agora);
    }

    //monta o kanban com uma coluna por status, sem os pedidos encerrados e com os de maior espera primeiro.
    @Transactional(readOnly = true)
    public List<ColunaKanbanResponse> consultarKanban() {
        Map<String, List<PedidoKanbanResponse>> colunas = new LinkedHashMap<>();
        for (String status : COLUNAS_KANBAN) {
            colunas.put(status, new ArrayList<>());
        }

        LocalDateTime agora = LocalDateTime.now();
        for (Pedido p : pedidoRepository.findByStatusNotOrderByCriadoEmAsc("ENCERRADO")) {
            List<PedidoKanbanResponse> coluna = colunas.get(p.getStatus());
            if (coluna != null) {
                coluna.add(paraKanbanResponse(p, agora));
            }
        }

        List<ColunaKanbanResponse> kanban = new ArrayList<>();
        for (Map.Entry<String, List<PedidoKanbanResponse>> coluna : colunas.entrySet()) {
            kanban.add(new ColunaKanbanResponse(coluna.getKey(), coluna.getValue()));
        }
        return kanban;
    }

    //lista ao caixa os pedidos entregues que aguardam pagamento, com o valor total de cada um.
    @Transactional(readOnly = true)
    public List<PedidoEntregueResponse> consultarEntregues() {
        List<Pedido> pedidos = pedidoRepository.findByStatusOrderByEntregueEmAsc("ENTREGUE");
        List<PedidoEntregueResponse> responses = new ArrayList<>();
        for (Pedido p : pedidos) {
            responses.add(paraEntregueResponse(p));
        }
        return responses;
    }

    //registra o pagamento do pedido entregue com o caixa responsável e encerra o pedido.
    @Transactional
    public PagamentoResponse registrarPagamento(Integer idPedido, UsuarioTokenDTO caixa) {
        Pedido pedido = pedidoRepository.findById(idPedido).orElse(null);
        if (pedido == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
        }
        if (!"ENTREGUE".equals(pedido.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Apenas Pedidos no Status Entregue podem ter o Pagamento registrado");
        }
        BigDecimal valor = valorTotal(pedido);
        if (valor.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O Pedido não possui itens para pagamento");
        }

        LocalDateTime agora = LocalDateTime.now();
        Pagamento pagamento = new Pagamento();
        pagamento.setPedido(pedido);
        pagamento.setCaixa(usuarioRepository.getReferenceById(caixa.id()));
        pagamento.setValor(valor);
        pagamento.setPagoEm(agora);
        pagamentoRepository.save(pagamento);

        pedido.setStatus("ENCERRADO");
        pedido.setEncerradoEm(agora);
        pedidoRepository.save(pedido);
        registrarHistorico(pedido, null, pedido.getStatus(), caixa.id());

        eventos.publishEvent(new KanbanAlteradoEvento());
        return new PagamentoResponse(pagamento.getId(), pedido.getId(), pagamento.getValor(), pagamento.getPagoEm(),
                pedido.getStatus());
    }

    //grava a solicitação de edição do garçom dono do pedido e avisa os gestores de pedidos.
    @Transactional
    public SolicitacaoEdicaoResponse solicitarEdicao(Integer idPedido, SolicitacaoEdicaoRequest request, UsuarioTokenDTO solicitante) {
        Pedido pedido = pedidoRepository.findById(idPedido).orElse(null);
        if (pedido == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
        }
        if (!pedido.getGarcom().getId().equals(solicitante.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você só pode solicitar a edição dos seus próprios pedidos");
        }
        if (!emTempoDeConfirmacao(pedido)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O Pedido já seguiu para a Cozinha");
        }

        SolicitacaoEdicao solicitacao = new SolicitacaoEdicao();
        solicitacao.setPedido(pedido);
        solicitacao.setGarcom(pedido.getGarcom());
        solicitacao.setDescricao(request.descricao());
        solicitacao.setStatus("PENDENTE");
        solicitacao.setCriadaEm(LocalDateTime.now());
        solicitacaoEdicaoRepository.save(solicitacao);

        notificacaoService.notificarSolicitacaoEdicao(solicitacao);

        return new SolicitacaoEdicaoResponse(solicitacao.getId(), pedido.getId(), solicitacao.getDescricao(),
                solicitacao.getStatus(), solicitacao.getCriadaEm());
    }

    //avança o status do item na ordem Na Fila, Em Preparo e Pronto e fecha o pedido quando todos ficam prontos.
    @Transactional
    public ItemStatusResponse atualizarStatusItem(Integer idItem, AtualizaStatusItemRequest request, UsuarioTokenDTO solicitante) {
        ItemPedido item = itemPedidoRepository.findById(idItem).orElse(null);
        if (item == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item do Pedido não encontrado");
        }
        if (item.getChef() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O Item do Pedido ainda não foi alocado a um Chef de Cozinha");
        }
        if ("CHEF_COZINHA".equals(solicitante.perfil()) && !item.getChef().getId().equals(solicitante.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você só pode alterar os Itens do Pedido alocados a você");
        }

        Pedido pedido = item.getPedido();
        if (!"EM_PREPARO".equals(pedido.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O Pedido não está em preparo");
        }
        if (!request.status().equals(proximoStatus(item.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O status do Item do Pedido deve seguir a ordem Na Fila, Em Preparo e Pronto");
        }

        item.setStatus(request.status());
        itemPedidoRepository.save(item);
        registrarHistorico(pedido, item, item.getStatus(), solicitante.id());

        if (todosProntos(pedido)) {
            pedido.setStatus("PRONTO");
            pedidoRepository.save(pedido);
            registrarHistorico(pedido, null, pedido.getStatus(), solicitante.id());
            notificacaoService.notificarPedidoPronto(pedido);
        }

        eventos.publishEvent(new KanbanAlteradoEvento());
        return new ItemStatusResponse(item.getId(), pedido.getId(), item.getStatus(), pedido.getStatus());
    }

    //move para Em Preparo os pedidos cujo Tempo de Confirmação já terminou.
    @Transactional
    public void confirmarPedidosExpirados() {
        LocalDateTime agora = LocalDateTime.now();
        List<Pedido> pedidos = pedidoRepository.findByStatusAndCriadoEmBefore("AGUARDANDO_CONFIRMACAO", agora.minus(tempoConfirmacao));
        if (pedidos.isEmpty()) return;

        for (Pedido p : pedidos) {
            p.setStatus("EM_PREPARO");
            p.setConfirmadoEm(agora);
            pedidoRepository.save(p);
            registrarHistorico(p, null, p.getStatus(), null);
        }
        eventos.publishEvent(new KanbanAlteradoEvento());
    }

    //informa se o pedido ainda aguarda confirmação e está dentro do Tempo de Confirmação.
    private boolean emTempoDeConfirmacao(Pedido pedido) {
        return "AGUARDANDO_CONFIRMACAO".equals(pedido.getStatus())
                && LocalDateTime.now().isBefore(pedido.getCriadoEm().plus(tempoConfirmacao));
    }

    //retorna o único status para o qual o item pode avançar.
    private String proximoStatus(String status) {
        if ("NA_FILA".equals(status)) return "EM_PREPARO";
        if ("EM_PREPARO".equals(status)) return "PRONTO";
        return null;
    }

    //verifica se todos os itens do pedido já estão prontos.
    private boolean todosProntos(Pedido pedido) {
        for (ItemPedido i : pedido.getItens()) {
            if (!"PRONTO".equals(i.getStatus())) {
                return false;
            }
        }
        return true;
    }

    //registra a mudança de status com data e hora e o usuário responsável.
    private void registrarHistorico(Pedido pedido, ItemPedido item, String status, Integer idUsuario) {
        HistoricoStatus historico = new HistoricoStatus();
        historico.setPedido(pedido);
        historico.setItem(item);
        historico.setStatus(status);
        historico.setUsuario(idUsuario != null ? usuarioRepository.getReferenceById(idUsuario) : null);
        historico.setAlteradoEm(LocalDateTime.now());
        historicoStatusRepository.save(historico);
    }

    //converte o pedido para o cartão exibido no kanban, com o tempo de espera e o chef de cada item.
    private PedidoKanbanResponse paraKanbanResponse(Pedido p, LocalDateTime agora) {
        List<ItemKanbanResponse> itens = new ArrayList<>();
        for (ItemPedido i : p.getItens()) {
            String chef = i.getChef() != null ? i.getChef().getNome() : null;
            itens.add(new ItemKanbanResponse(i.getId(), i.getPrato().getNome(), i.getQuantidade(), i.getObservacao(),
                    i.getStatus(), chef));
        }
        long tempoEspera = Duration.between(p.getCriadoEm(), agora).getSeconds();
        return new PedidoKanbanResponse(p.getId(), p.getNumeroMesa(), p.getNomeComanda(), p.getGarcom().getNome(),
                p.getStatus(), p.getCriadoEm(), tempoEspera, itens);
    }

    //soma o valor de cada item para chegar ao valor total do pedido.
    private BigDecimal valorTotal(Pedido p) {
        BigDecimal valorTotal = BigDecimal.ZERO;
        for (ItemPedido i : p.getItens()) {
            valorTotal = valorTotal.add(i.getValorPedido());
        }
        return valorTotal;
    }

    //converte o pedido entregue com o preço unitário de cada item e o valor total.
    private PedidoEntregueResponse paraEntregueResponse(Pedido p) {
        List<ItemEntregueResponse> itens = new ArrayList<>();
        for (ItemPedido i : p.getItens()) {
            BigDecimal precoUnitario = i.getValorPedido().divide(BigDecimal.valueOf(i.getQuantidade()), 2, RoundingMode.HALF_UP);
            itens.add(new ItemEntregueResponse(i.getId(), i.getPrato().getNome(), i.getQuantidade(), precoUnitario,
                    i.getValorPedido(), i.getObservacao()));
        }
        return new PedidoEntregueResponse(p.getId(), p.getNumeroMesa(), p.getNomeComanda(), p.getGarcom().getNome(),
                p.getEntregueEm(), itens, valorTotal(p));
    }
}