package br.ufla.inovatech.controller;

import br.ufla.inovatech.dto.notificacao.NotificacaoResponse;
import br.ufla.inovatech.service.NotificacaoService;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.service.TokenService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/notificacao")
public class NotificacaoController {

    private final NotificacaoService notificacaoService;
    private final TokenService tokenService;

    //recebe os serviços usados pelas rotas de notificação.
    public NotificacaoController(NotificacaoService notificacaoService, TokenService tokenService) {
        this.notificacaoService = notificacaoService;
        this.tokenService = tokenService;
    }

    //lista as notificações pendentes do usuário logado, usada logo após o login.
    @GetMapping
    public ResponseEntity<List<NotificacaoResponse>> consultarPendentes(
            @RequestHeader(value = "Authorization", required = false) String authorization){
        String token = Sanitizer.token(authorization);
        if (!tokenService.tokenValido(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(notificacaoService.consultarPendentes(tokenService.extrairUsuario(token).id()));
    }

    //marca uma notificação do usuário logado como lida.
    @PutMapping("/{id}/lida")
    public ResponseEntity<Void> marcarComoLida(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id){
        String token = Sanitizer.token(authorization);
        if (!tokenService.tokenValido(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return notificacaoService.marcarComoLida(id, tokenService.extrairUsuario(token).id())
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

}
