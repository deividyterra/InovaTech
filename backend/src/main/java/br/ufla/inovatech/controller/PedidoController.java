package br.ufla.inovatech.controller;

import br.ufla.inovatech.dto.pedido.*;
import br.ufla.inovatech.service.PedidoService;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.service.TokenService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/pedido")
public class PedidoController {

    private final PedidoService pedidoService;
    private final TokenService tokenService;

    //recebe os serviços usados pelas rotas de pedido.
    public PedidoController(PedidoService pedidoService, TokenService tokenService) {
        this.pedidoService = pedidoService;
        this.tokenService = tokenService;
    }

    //registra um novo pedido feito pelo garçom ou administrador.
    @PostMapping
    public ResponseEntity<PedidoKanbanResponse> criar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody @Valid CriarPedidoRequest request) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "GARCOM", "ADMINISTRADOR");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pedidoService.criarPedido(request, tokenService.extrairUsuario(token)));
    }

    //exibe o kanban de pedidos para qualquer usuário logado.
    @GetMapping("/kanban")
    public ResponseEntity<List<ColunaKanbanResponse>> consultarKanban(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        if (!tokenService.tokenValido(Sanitizer.token(authorization))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(pedidoService.consultarKanban());
    }

    //lista ao caixa os pedidos entregues que aguardam pagamento, podendo filtrar pela mesa ou pela comanda.
    @GetMapping("/entregues")
    public ResponseEntity<List<PedidoEntregueResponse>> consultarEntregues(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) Integer mesa,
            @RequestParam(required = false) String comanda) {
        HttpStatus status = pedidoService.validarPerfil(Sanitizer.token(authorization), "CAIXA");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.consultarEntregues(mesa, comanda));
    }

    //mostra ao caixa a quantidade e a soma dos valores totais dos pedidos entregues, com o mesmo filtro da lista.
    @GetMapping("/entregues/total")
    public ResponseEntity<TotalEntreguesResponse> consultarTotalEntregues(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) Integer mesa,
            @RequestParam(required = false) String comanda) {
        HttpStatus status = pedidoService.validarPerfil(Sanitizer.token(authorization), "CAIXA");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.consultarTotalEntregues(mesa, comanda));
    }

    //o caixa confirma o pagamento de um pedido entregue, encerrando o pedido.
    @PostMapping("/{id}/pagamento")
    public ResponseEntity<PagamentoResponse> registrarPagamento(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "CAIXA");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pedidoService.registrarPagamento(id, tokenService.extrairUsuario(token)));
    }

    //registra a solicitação de edição feita pelo garçom durante o Tempo de Confirmação.
    @PostMapping("/{id}/solicitacao-edicao")
    public ResponseEntity<SolicitacaoEdicaoResponse> solicitarEdicao(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid SolicitacaoEdicaoRequest request) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "GARCOM");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pedidoService.solicitarEdicao(id, request, tokenService.extrairUsuario(token)));
    }

    //registra a solicitação de exclusão feita pelo garçom durante o Tempo de Confirmação.
    @PostMapping("/{id}/solicitacao-exclusao")
    public ResponseEntity<SolicitacaoEdicaoResponse> solicitarExclusao(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid SolicitacaoEdicaoRequest request) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "GARCOM");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pedidoService.solicitarExclusao(id, request, tokenService.extrairUsuario(token)));
    }

    //lista ao gestor de pedidos as solicitações de edição e de exclusão que aguardam resposta.
    @GetMapping("/solicitacoes")
    public ResponseEntity<List<SolicitacaoEdicaoResponse>> consultarSolicitacoesPendentes(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        HttpStatus status = pedidoService.validarPerfil(Sanitizer.token(authorization), "GESTOR_PEDIDOS");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.consultarSolicitacoesPendentes());
    }

    //o gestor de pedidos recusa uma solicitação de edição ou de exclusão.
    @PutMapping("/solicitacao/{id}/recusa")
    public ResponseEntity<SolicitacaoEdicaoResponse> recusarSolicitacao(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "GESTOR_PEDIDOS");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.recusarSolicitacao(id, tokenService.extrairUsuario(token)));
    }

    //o gestor de pedidos aceita uma solicitação de edição e a troca de prato e/ou de nome pedida pelo garçom é aplicada.
    @PutMapping("/solicitacao/{id}/aceite")
    public ResponseEntity<SolicitacaoEdicaoResponse> aceitarSolicitacao(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "GESTOR_PEDIDOS");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.aceitarSolicitacao(id, tokenService.extrairUsuario(token)));
    }

    //o gestor de pedidos edita os itens de um pedido que ainda não foi encerrado.
    @PutMapping("/{id}")
    public ResponseEntity<PedidoKanbanResponse> editar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid EditarPedidoRequest request) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "GESTOR_PEDIDOS");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.editarPedido(id, request, tokenService.extrairUsuario(token)));
    }

    //o gestor de pedidos exclui um pedido que ainda não foi encerrado.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id) {
        HttpStatus status = pedidoService.validarPerfil(Sanitizer.token(authorization), "GESTOR_PEDIDOS");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        pedidoService.excluirPedido(id);
        return ResponseEntity.noContent().build();
    }

    //o garçom registra que entregou o pedido pronto ao cliente.
    @PutMapping("/{id}/entrega")
    public ResponseEntity<PedidoKanbanResponse> registrarEntrega(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "GARCOM");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.registrarEntrega(id, tokenService.extrairUsuario(token)));
    }

    //lista ao gestor de pedidos ou ao administrador os chefs de cozinha que podem receber itens.
    @GetMapping("/chefs")
    public ResponseEntity<List<ChefResponse>> consultarChefs(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        HttpStatus status = pedidoService.validarPerfil(Sanitizer.token(authorization), "GESTOR_PEDIDOS", "ADMINISTRADOR");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.consultarChefs());
    }

    //o gestor de pedidos ou o administrador aloca um item do pedido a um chef de cozinha.
    @PutMapping("/item/{id}/chef")
    public ResponseEntity<ItemKanbanResponse> alocarChef(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid AlocarChefRequest request) {
        HttpStatus status = pedidoService.validarPerfil(Sanitizer.token(authorization), "GESTOR_PEDIDOS", "ADMINISTRADOR");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.alocarChef(id, request));
    }

    //atualiza o status de um item do pedido pelo chef responsável, pelo gestor de pedidos ou pelo administrador.
    @PutMapping("/item/{id}/status")
    public ResponseEntity<ItemStatusResponse> atualizarStatusItem(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid AtualizaStatusItemRequest request) {
        String token = Sanitizer.token(authorization);
        HttpStatus status = pedidoService.validarPerfil(token, "CHEF_COZINHA", "GESTOR_PEDIDOS", "ADMINISTRADOR");
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pedidoService.atualizarStatusItem(id, request, tokenService.extrairUsuario(token)));
    }
}