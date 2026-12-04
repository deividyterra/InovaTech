package br.ufla.inovatech.controller;

import br.ufla.inovatech.dto.usuario.*;
import br.ufla.inovatech.service.RecuperacaoSenhaService;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.service.TokenService;
import br.ufla.inovatech.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/usuario")
public class UsuarioController {

    private final TokenService tokenService;
    private final UsuarioService usuarioService;
    private final RecuperacaoSenhaService recuperacaoSenhaService;

    // recebe os serviços usados pelas rotas.
    public UsuarioController(
            TokenService tokenService,
            UsuarioService usuarioService,
            RecuperacaoSenhaService recuperacaoSenhaService) {
        this.tokenService = tokenService;
        this.usuarioService = usuarioService;
        this.recuperacaoSenhaService = recuperacaoSenhaService;
    }

    // cadastra um novo usuário, apenas para administrador.
    @PostMapping("/cadastro")
    public ResponseEntity<TokenResponse> cadastrar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody @Valid CadastroRequest request){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        String token = usuarioService.cadastrar(request);
        return ResponseEntity.ok(new TokenResponse(token,"Cadastro realizado com sucesso",false));
    }

    // autentica o usuário pelo nome de usuário e senha e devolve o token.
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@RequestBody @Valid LoginRequest request){
        return ResponseEntity.ok(usuarioService.autenticar(request));
    }

    // solicita o envio do código de verificação por e-mail.
    @PostMapping("/recuperar-senha/solicitar")
    public ResponseEntity<Void> solicitarCodigoRecuperacao(
            @RequestBody @Valid SolicitarCodigoRequest request) {
        recuperacaoSenhaService.solicitarCodigo(request.email());
        return ResponseEntity.noContent().build();
    }

    // valida o código de 6 dígitos informado pelo usuário.
    @PostMapping("/recuperar-senha/validar")
    public ResponseEntity<Void> validarCodigoRecuperacao(
            @RequestBody @Valid ValidarCodigoRequest request) {
        recuperacaoSenhaService.validarCodigo(request.email(), request.codigo());
        return ResponseEntity.noContent().build();
    }

    // redefine a senha usando o e-mail e o código validado.
    @PostMapping("/recuperar-senha/redefinir")
    public ResponseEntity<Void> redefinirSenhaComCodigo(
            @RequestBody @Valid RedefinirSenhaCodigoRequest request) {
        recuperacaoSenhaService.redefinirSenha(
                request.email(),
                request.codigo(),
                request.novaSenha(),
                request.confirmarSenha()
        );
        return ResponseEntity.noContent().build();
    }

    // encerra a sessão do usuário logado.
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization){
        String token = Sanitizer.token(authorization);
        if (!tokenService.tokenValido(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        tokenService.encerrarSessao(token);
        return ResponseEntity.noContent().build();
    }

    // retorna os dados do próprio usuário logado.
    @GetMapping("/perfil")
    public ResponseEntity<LerResponse> consultarPerfil(
            @RequestHeader(value = "Authorization", required = false) String authorization){
        String token = Sanitizer.token(authorization);
        if (!tokenService.tokenValido(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        LerResponse usuario = usuarioService.consultarLogado(tokenService.extrairUsuario(token));
        return usuario != null
                ? ResponseEntity.ok(usuario)
                : ResponseEntity.notFound().build();
    }

    // exclui um usuário, apenas para administrador.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return usuarioService.deletar(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    // consulta os dados de um usuário específico, apenas para administrador.
    @GetMapping("/{id}")
    public ResponseEntity<LerResponse> consultarPorId(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        LerResponse usuario = usuarioService.consultarPorId(id);
        return usuario != null
                ? ResponseEntity.ok(usuario)
                : ResponseEntity.notFound().build();
    }

    // o administrador edita nome, e-mail e cpf do usuário, sem alterar login e perfil (RF-005.3).
    @PutMapping("/{id}")
    public ResponseEntity<LerResponse> atualizar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid AtualizaRequest request){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(usuarioService.atualizar(id, request));
    }

    // troca a senha, exigindo a senha atual quando o usuário altera a própria (RF-002).
    @PutMapping("/{id}/senha")
    public ResponseEntity<Void> alterarSenha(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid AlterarSenhaRequest request){
        String token = Sanitizer.token(authorization);
        if (!tokenService.tokenValido(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        usuarioService.alterarSenha(id, request, tokenService.extrairUsuario(token));
        return ResponseEntity.noContent().build();
    }

    // lista todos os usuários cadastrados, apenas para administrador.
    @GetMapping
    public ResponseEntity<List<LerResponse>> consultarTodos(
            @RequestHeader(value = "Authorization", required = false) String authorization){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if(status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.OK).body(usuarioService.consultarTodos());
    }

}