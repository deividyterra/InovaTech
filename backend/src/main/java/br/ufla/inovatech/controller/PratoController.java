package br.ufla.inovatech.controller;

import br.ufla.inovatech.dto.prato.*;
import br.ufla.inovatech.service.PratoService;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.service.TokenService;
import br.ufla.inovatech.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/prato")
public class PratoController {

    private final PratoService pratoService;
    private final UsuarioService usuarioService;
    private final TokenService tokenService;

    //recebe os serviços usados pelas rotas de prato.
    public PratoController(PratoService pratoService, UsuarioService usuarioService, TokenService tokenService) {
        this.pratoService = pratoService;
        this.usuarioService = usuarioService;
        this.tokenService = tokenService;
    }

    //cadastra um novo prato no cardápio, apenas para administrador.
    @PostMapping("/cadastro")
    public ResponseEntity<LerResponse> cadastrar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody @Valid CadastroRequest request){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(pratoService.cadastrar(request));
    }

    //exclui um prato do cardápio, apenas para administrador.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return pratoService.deletar(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    //consulta os dados de um prato específico, apenas para administrador.
    @GetMapping("/{id}")
    public ResponseEntity<LerResponse> consultarPorId(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        LerResponse prato = pratoService.consultarPorId(id);
        return prato != null
                ? ResponseEntity.ok(prato)
                : ResponseEntity.notFound().build();
    }

    //atualiza os dados e os ingredientes de um prato, apenas para administrador.
    @PutMapping("/{id}")
    public ResponseEntity<LerResponse> atualizar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid AtualizaRequest request){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(pratoService.atualizar(id, request));
    }

    //lista todos os pratos cadastrados, apenas para administrador.
    @GetMapping
    public ResponseEntity<List<LerResponse>> consultarTodos(
            @RequestHeader(value = "Authorization", required = false) String authorization){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if(status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.OK).body(pratoService.consultarTodos());
    }

    //lista o menu para qualquer usuário logado, indicando os pratos indisponíveis.
    @GetMapping("/menu")
    public ResponseEntity<List<MenuResponse>> consultarMenu(
            @RequestHeader(value = "Authorization", required = false) String authorization){
        if (!tokenService.tokenValido(Sanitizer.token(authorization))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(pratoService.consultarMenu());
    }

    //exibe um prato do menu com seus ingredientes para qualquer usuário logado.
    @GetMapping("/menu/{id}")
    public ResponseEntity<MenuResponse> consultarMenuPorId(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id){
        if (!tokenService.tokenValido(Sanitizer.token(authorization))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        MenuResponse prato = pratoService.consultarMenuPorId(id);
        return prato != null
                ? ResponseEntity.ok(prato)
                : ResponseEntity.notFound().build();
    }

}
