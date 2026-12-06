package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.UsuarioTokenDTO;
import br.ufla.inovatech.dto.pedido.AlocarChefRequest;
import br.ufla.inovatech.dto.pedido.AtualizaStatusItemRequest;
import br.ufla.inovatech.dto.pedido.ChefResponse;
import br.ufla.inovatech.dto.pedido.ColunaKanbanResponse;
import br.ufla.inovatech.dto.pedido.CriarPedidoRequest;
import br.ufla.inovatech.dto.pedido.EditarPedidoRequest;
import br.ufla.inovatech.dto.pedido.ItemEntregueResponse;
import br.ufla.inovatech.dto.pedido.ItemKanbanResponse;
import br.ufla.inovatech.dto.pedido.ItemStatusResponse;
import br.ufla.inovatech.dto.pedido.PagamentoResponse;
import br.ufla.inovatech.dto.pedido.PedidoEntregueResponse;
import br.ufla.inovatech.dto.pedido.PedidoKanbanResponse;
import br.ufla.inovatech.dto.pedido.SolicitacaoEdicaoRequest;
import br.ufla.inovatech.dto.pedido.SolicitacaoEdicaoResponse;
import br.ufla.inovatech.dto.pedido.TotalEntreguesResponse;
import br.ufla.inovatech.model.HistoricoStatus;
import br.ufla.inovatech.model.ItemPedido;
import br.ufla.inovatech.model.Pagamento;
import br.ufla.inovatech.model.Pedido;
import br.ufla.inovatech.model.Prato;
import br.ufla.inovatech.model.SolicitacaoEdicao;
import br.ufla.inovatech.model.Usuario;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
    private final DisponibilidadeService disponibilidadeService;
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
                         DisponibilidadeService disponibilidadeService,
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
        this.disponibilidadeService = disponibilidadeService;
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

    //registra o pedido do garçom com seus itens, depois de verificar a disponibilidade de cada item (RF-013)
    //e descontar os ingredientes do estoque (RN27). Basta um item indisponível para o pedido inteiro ser recusado.
    @Transactional
    public PedidoKanbanResponse criarPedido(CriarPedidoRequest request, UsuarioTokenDTO garcom) {
        String comanda = request.nomeComanda() == null || request.nomeComanda().isBlank() ? null : request.nomeComanda();
        if (request.numeroMesa() == null && comanda == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe a Mesa ou a Comanda do Pedido");
        }

        Map<Integer, Prato> pratos = new HashMap<>();
        Map<Integer, Integer> quantidades = new LinkedHashMap<>();
        for (CriarPedidoRequest.ItemPedidoRequest itemReq : request.itens()) {
            pratos.computeIfAbsent(itemReq.idPrato(), this::buscarPrato);
            quantidades.merge(itemReq.idPrato(), itemReq.quantidade(), Integer::sum);
        }
        disponibilidadeService.ajustarEstoque(Map.of(), quantidades, "O Pedido não foi registrado.");

        LocalDateTime agora = LocalDateTime.now();
        Pedido pedido = new Pedido();
        pedido.setGarcom(usuarioRepository.getReferenceById(garcom.id()));
        pedido.setNumeroMesa(request.numeroMesa());
        pedido.setNomeComanda(comanda);
        pedido.setStatus("AGUARDANDO_CONFIRMACAO");
        pedido.setCriadoEm(agora);
        pedido = pedidoRepository.save(pedido);

        for (CriarPedidoRequest.ItemPedidoRequest itemReq : request.itens()) {
            pedido.getItens().add(novoItem(pedido, pratos.get(itemReq.idPrato()), itemReq.quantidade(), itemReq.observacao()));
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

    //lista ao caixa os pedidos entregues que aguardam pagamento, com o valor total de cada um. Quando informados,
    //filtra pelo número da mesa e pelo nome da comanda (trecho do nome, sem diferenciar maiúsculas) (RF-020).
    @Transactional(readOnly = true)
    public List<PedidoEntregueResponse> consultarEntregues(Integer mesa, String comanda) {
        String filtroComanda = comanda == null || comanda.isBlank() ? null : comanda.trim().toLowerCase(Locale.ROOT);
        List<PedidoEntregueResponse> responses = new ArrayList<>();
        for (Pedido p : pedidoRepository.findByStatusOrderByEntregueEmAsc("ENTREGUE")) {
            if (mesa != null && !mesa.equals(p.getNumeroMesa())) {
                continue;
            }
            if (filtroComanda != null
                    && (p.getNomeComanda() == null || !p.getNomeComanda().toLowerCase(Locale.ROOT).contains(filtroComanda))) {
                continue;
            }
            responses.add(paraEntregueResponse(p));
        }
        return responses;
    }

    //soma os valores totais dos pedidos entregues que passam pelo mesmo filtro de mesa e comanda (UC-019).
    @Transactional(readOnly = true)
    public TotalEntreguesResponse consultarTotalEntregues(Integer mesa, String comanda) {
        List<PedidoEntregueResponse> pedidos = consultarEntregues(mesa, comanda);
        BigDecimal valorTotal = BigDecimal.ZERO;
        for (PedidoEntregueResponse p : pedidos) {
            valorTotal = valorTotal.add(p.valorTotal());
        }
        return new TotalEntreguesResponse(pedidos.size(), valorTotal);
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

    //grava a solicitação de edição do garçom dono do pedido e avisa os gestores de pedidos (RF-014).
    @Transactional
    public SolicitacaoEdicaoResponse solicitarEdicao(Integer idPedido, SolicitacaoEdicaoRequest request, UsuarioTokenDTO solicitante) {
        return registrarSolicitacao(idPedido, request, solicitante, "EDICAO");
    }

    //grava a solicitação de exclusão do garçom dono do pedido e avisa os gestores de pedidos (RF-015).
    @Transactional
    public SolicitacaoEdicaoResponse solicitarExclusao(Integer idPedido, SolicitacaoEdicaoRequest request, UsuarioTokenDTO solicitante) {
        return registrarSolicitacao(idPedido, request, solicitante, "EXCLUSAO");
    }

    //lista ao gestor de pedidos as solicitações de edição e de exclusão que ainda aguardam resposta.
    @Transactional(readOnly = true)
    public List<SolicitacaoEdicaoResponse> consultarSolicitacoesPendentes() {
        List<SolicitacaoEdicaoResponse> responses = new ArrayList<>();
        for (SolicitacaoEdicao s : solicitacaoEdicaoRepository.findByStatusOrderByCriadaEmAsc("PENDENTE")) {
            responses.add(paraSolicitacaoResponse(s));
        }
        return responses;
    }

    //o gestor de pedidos recusa uma solicitação pendente, registrando quem respondeu e quando.
    @Transactional
    public SolicitacaoEdicaoResponse recusarSolicitacao(Integer idSolicitacao, UsuarioTokenDTO gestor) {
        SolicitacaoEdicao solicitacao = solicitacaoEdicaoRepository.findById(idSolicitacao).orElse(null);
        if (solicitacao == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitação não encontrada");
        }
        if (!"PENDENTE".equals(solicitacao.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A Solicitação já foi respondida");
        }

        responderSolicitacao(solicitacao, "RECUSADA", gestor.id());
        encerrarSolicitacoesRespondidas(solicitacao.getPedido().getId());
        return paraSolicitacaoResponse(solicitacao);
    }

    //aplica a edição do gestor de pedidos (RF-011). A requisição traz a lista completa de itens: item com id é
    //alterado, item sem id é incluído e item existente que não veio é removido. O estoque é ajustado pela diferença
    //(RN36), o gestor responsável é registrado e o garçom que registrou o pedido é avisado (RN35).
    @Transactional
    public PedidoKanbanResponse editarPedido(Integer idPedido, EditarPedidoRequest request, UsuarioTokenDTO gestor) {
        Pedido pedido = buscarPedidoNaoEncerrado(idPedido, "Pedidos no Status Encerrado não podem ser editados");

        Map<Integer, ItemPedido> atuais = new HashMap<>();
        for (ItemPedido item : pedido.getItens()) {
            atuais.put(item.getId(), item);
        }
        Map<Integer, Integer> antes = quantidadesPorPrato(pedido.getItens());

        // valida a requisição inteira antes de mudar qualquer coisa
        Set<Integer> mantidos = new HashSet<>();
        Map<Integer, Prato> pratosNovos = new HashMap<>();
        Map<Integer, Integer> depois = new LinkedHashMap<>();
        for (EditarPedidoRequest.ItemEdicaoRequest itemReq : request.itens()) {
            if (itemReq.id() == null) {
                if (itemReq.idPrato() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o prato de cada novo Item do Pedido");
                }
                pratosNovos.computeIfAbsent(itemReq.idPrato(), this::buscarPrato);
                depois.merge(itemReq.idPrato(), itemReq.quantidade(), Integer::sum);
                continue;
            }

            ItemPedido item = atuais.get(itemReq.id());
            if (item == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Item do Pedido " + itemReq.id() + " não encontrado neste Pedido");
            }
            if (!mantidos.add(item.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "O Item do Pedido " + item.getId() + " foi informado mais de uma vez");
            }
            if (itemReq.idPrato() != null && !itemReq.idPrato().equals(item.getPrato().getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Para trocar o prato de um Item do Pedido, remova o item e inclua um novo");
            }
            boolean alterado = !itemReq.quantidade().equals(item.getQuantidade())
                    || !Objects.equals(itemReq.observacao(), item.getObservacao());
            if (alterado && !"NA_FILA".equals(item.getStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "O Item do Pedido " + item.getId() + " já começou a ser preparado e só pode ser removido");
            }
            depois.merge(item.getPrato().getId(), itemReq.quantidade(), Integer::sum);
        }

        disponibilidadeService.ajustarEstoque(antes, depois, "A edição do Pedido não foi gravada.");

        for (ItemPedido item : new ArrayList<>(pedido.getItens())) {
            if (!mantidos.contains(item.getId())) {
                pedido.getItens().remove(item);
                itemPedidoRepository.delete(item);
            }
        }
        for (EditarPedidoRequest.ItemEdicaoRequest itemReq : request.itens()) {
            if (itemReq.id() == null) {
                pedido.getItens().add(novoItem(pedido, pratosNovos.get(itemReq.idPrato()), itemReq.quantidade(), itemReq.observacao()));
            } else {
                alterarItem(atuais.get(itemReq.id()), itemReq.quantidade(), itemReq.observacao());
            }
        }

        LocalDateTime agora = LocalDateTime.now();
        atualizarStatusAposEdicao(pedido, gestor.id());
        pedido.setUltimoEditor(usuarioRepository.getReferenceById(gestor.id()));
        pedido.setEditadoEm(agora);
        pedidoRepository.save(pedido);

        for (SolicitacaoEdicao s : solicitacaoEdicaoRepository.findByPedidoIdAndTipoAndStatus(pedido.getId(), "EDICAO", "PENDENTE")) {
            responderSolicitacao(s, "ACEITA", gestor.id());
        }
        encerrarSolicitacoesRespondidas(pedido.getId());
        notificacaoService.notificarPedidoEditado(pedido);

        eventos.publishEvent(new KanbanAlteradoEvento());
        return paraKanbanResponse(pedido, agora);
    }

    //exclui o pedido que ainda não foi encerrado (RF-012). Os ingredientes não voltam ao estoque. Itens, histórico,
    //solicitações e notificações do pedido são apagados junto pelo banco.
    @Transactional
    public void excluirPedido(Integer idPedido) {
        Pedido pedido = buscarPedidoNaoEncerrado(idPedido, "Pedidos no Status Encerrado não podem ser excluídos");

        itemPedidoRepository.deleteAll(pedido.getItens());
        pedido.getItens().clear();
        pedidoRepository.delete(pedido);

        eventos.publishEvent(new KanbanAlteradoEvento());
    }

    //lista ao gestor de pedidos os chefs de cozinha que podem receber itens, em ordem alfabética.
    @Transactional(readOnly = true)
    public List<ChefResponse> consultarChefs() {
        List<ChefResponse> chefs = new ArrayList<>();
        for (Usuario chef : usuarioRepository.findByPerfilOrderByNomeAsc("CHEF_COZINHA")) {
            chefs.add(new ChefResponse(chef.getId(), chef.getNome()));
        }
        return chefs;
    }

    //aloca o item do pedido em preparo a um único chef de cozinha (RF-016), que pode ser trocado enquanto
    //o item não estiver pronto (RN37 e RN38).
    @Transactional
    public ItemKanbanResponse alocarChef(Integer idItem, AlocarChefRequest request) {
        ItemPedido item = itemPedidoRepository.findById(idItem).orElse(null);
        if (item == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item do Pedido não encontrado");
        }
        if (!"EM_PREPARO".equals(item.getPedido().getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Os Itens do Pedido só podem ser alocados depois que o Pedido segue para a Cozinha");
        }
        if ("PRONTO".equals(item.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Um Item do Pedido Pronto não pode ser realocado");
        }
        Usuario chef = usuarioRepository.findById(request.idChef()).orElse(null);
        if (chef == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Chef de Cozinha não encontrado");
        }
        if (!"CHEF_COZINHA".equals(chef.getPerfil())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O usuário informado não é um Chef de Cozinha");
        }

        item.setChef(chef);
        itemPedidoRepository.save(item);

        eventos.publishEvent(new KanbanAlteradoEvento());
        return paraItemKanbanResponse(item);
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

    //o garçom informa que levou o pedido pronto ao cliente, que passa a aguardar o pagamento no caixa (RF-019).
    @Transactional
    public PedidoKanbanResponse registrarEntrega(Integer idPedido, UsuarioTokenDTO garcom) {
        Pedido pedido = pedidoRepository.bloquear(idPedido).orElse(null);
        if (pedido == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
        }
        if (!"PRONTO".equals(pedido.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Apenas Pedidos no Status Pronto podem ser registrados como entregues");
        }

        LocalDateTime agora = LocalDateTime.now();
        pedido.setStatus("ENTREGUE");
        pedido.setEntregueEm(agora);
        pedidoRepository.save(pedido);
        registrarHistorico(pedido, null, pedido.getStatus(), garcom.id());

        eventos.publishEvent(new KanbanAlteradoEvento());
        return paraKanbanResponse(pedido, agora);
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

    //grava a solicitação do tipo informado feita pelo garçom dono do pedido durante o Tempo de Confirmação
    //(RN31 e RN32) e avisa os gestores de pedidos.
    private SolicitacaoEdicaoResponse registrarSolicitacao(Integer idPedido, SolicitacaoEdicaoRequest request,
                                                           UsuarioTokenDTO solicitante, String tipo) {
        Pedido pedido = pedidoRepository.findById(idPedido).orElse(null);
        if (pedido == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
        }
        if (!pedido.getGarcom().getId().equals(solicitante.id())) {
            String acao = "EXCLUSAO".equals(tipo) ? "a exclusão" : "a edição";
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você só pode solicitar " + acao + " dos seus próprios pedidos");
        }
        if (!emTempoDeConfirmacao(pedido)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O Pedido já seguiu para a Cozinha");
        }

        SolicitacaoEdicao solicitacao = new SolicitacaoEdicao();
        solicitacao.setPedido(pedido);
        solicitacao.setGarcom(pedido.getGarcom());
        solicitacao.setDescricao(request.descricao());
        solicitacao.setTipo(tipo);
        solicitacao.setStatus("PENDENTE");
        solicitacao.setCriadaEm(LocalDateTime.now());
        solicitacaoEdicaoRepository.save(solicitacao);

        notificacaoService.notificarSolicitacaoEdicao(solicitacao);

        return paraSolicitacaoResponse(solicitacao);
    }

    //grava a resposta do gestor de pedidos na solicitação.
    private void responderSolicitacao(SolicitacaoEdicao solicitacao, String status, Integer idGestor) {
        solicitacao.setStatus(status);
        solicitacao.setGestor(usuarioRepository.getReferenceById(idGestor));
        solicitacao.setRespondidaEm(LocalDateTime.now());
        solicitacaoEdicaoRepository.save(solicitacao);
    }

    //quando o pedido não tem mais solicitações pendentes, tira os avisos de solicitação dos gestores.
    private void encerrarSolicitacoesRespondidas(Integer idPedido) {
        if (!solicitacaoEdicaoRepository.existsByPedidoIdAndStatus(idPedido, "PENDENTE")) {
            notificacaoService.encerrarSolicitacoes(idPedido);
        }
    }

    //busca e bloqueia o pedido que vai ser editado ou excluído, que não pode estar encerrado (RN34).
    private Pedido buscarPedidoNaoEncerrado(Integer idPedido, String mensagemEncerrado) {
        Pedido pedido = pedidoRepository.bloquear(idPedido).orElse(null);
        if (pedido == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado");
        }
        if ("ENCERRADO".equals(pedido.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, mensagemEncerrado);
        }
        return pedido;
    }

    //busca o prato informado no pedido.
    private Prato buscarPrato(Integer idPrato) {
        return pratoRepository.findById(idPrato)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Prato não encontrado"));
    }

    //grava um novo item na fila, com o valor calculado pelo preço vigente do prato (RN47).
    private ItemPedido novoItem(Pedido pedido, Prato prato, int quantidade, String observacao) {
        ItemPedido item = new ItemPedido();
        item.setPedido(pedido);
        item.setPrato(prato);
        item.setQuantidade(quantidade);
        item.setValorPedido(prato.getPreco().multiply(BigDecimal.valueOf(quantidade)));
        item.setObservacao(observacao);
        item.setStatus("NA_FILA");
        return itemPedidoRepository.save(item);
    }

    //altera a quantidade e a observação do item, mantendo o preço unitário gravado no registro do pedido (RN47).
    private void alterarItem(ItemPedido item, int quantidade, String observacao) {
        if (item.getQuantidade() != quantidade) {
            BigDecimal precoUnitario = item.getValorPedido()
                    .divide(BigDecimal.valueOf(item.getQuantidade()), 2, RoundingMode.HALF_UP);
            item.setValorPedido(precoUnitario.multiply(BigDecimal.valueOf(quantidade)));
            item.setQuantidade(quantidade);
        }
        item.setObservacao(observacao);
        itemPedidoRepository.save(item);
    }

    //depois da edição, devolve à cozinha o pedido que ganhou itens a preparar ou marca como pronto o pedido em
    //preparo que ficou só com itens prontos, avisando o garçom.
    private void atualizarStatusAposEdicao(Pedido pedido, Integer idGestor) {
        String status = pedido.getStatus();
        if ("AGUARDANDO_CONFIRMACAO".equals(status)) {
            return;
        }
        boolean prontos = todosProntos(pedido);
        if (!prontos && ("PRONTO".equals(status) || "ENTREGUE".equals(status))) {
            pedido.setStatus("EM_PREPARO");
            pedido.setEntregueEm(null);
            registrarHistorico(pedido, null, pedido.getStatus(), idGestor);
        } else if (prontos && "EM_PREPARO".equals(status)) {
            pedido.setStatus("PRONTO");
            registrarHistorico(pedido, null, pedido.getStatus(), idGestor);
            notificacaoService.notificarPedidoPronto(pedido);
        }
    }

    //soma a quantidade pedida de cada prato entre os itens informados.
    private Map<Integer, Integer> quantidadesPorPrato(List<ItemPedido> itens) {
        Map<Integer, Integer> quantidades = new LinkedHashMap<>();
        for (ItemPedido item : itens) {
            quantidades.merge(item.getPrato().getId(), item.getQuantidade(), Integer::sum);
        }
        return quantidades;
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
            itens.add(paraItemKanbanResponse(i));
        }
        long tempoEspera = Duration.between(p.getCriadoEm(), agora).getSeconds();
        return new PedidoKanbanResponse(p.getId(), p.getNumeroMesa(), p.getNomeComanda(), p.getGarcom().getNome(),
                p.getStatus(), p.getCriadoEm(), tempoEspera, itens);
    }

    //converte o item do pedido como aparece no cartão do kanban.
    private ItemKanbanResponse paraItemKanbanResponse(ItemPedido i) {
        String chef = i.getChef() != null ? i.getChef().getNome() : null;
        return new ItemKanbanResponse(i.getId(), i.getPrato().getNome(), i.getQuantidade(), i.getObservacao(),
                i.getStatus(), chef);
    }

    //converte a solicitação de edição ou exclusão para a resposta da API.
    private SolicitacaoEdicaoResponse paraSolicitacaoResponse(SolicitacaoEdicao s) {
        return new SolicitacaoEdicaoResponse(s.getId(), s.getPedido().getId(), s.getTipo(), s.getGarcom().getNome(),
                s.getDescricao(), s.getStatus(), s.getCriadaEm());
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
