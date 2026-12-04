package br.ufla.inovatech.controller;

import br.ufla.inovatech.service.EventoService;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.service.TokenService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/evento")
public class EventoController {

    private final EventoService eventoService;
    private final TokenService tokenService;

    //recebe os serviços usados pela conexão de eventos.
    public EventoController(EventoService eventoService, TokenService tokenService) {
        this.eventoService = eventoService;
        this.tokenService = tokenService;
    }

    //abre a conexão de eventos em tempo real do usuário logado, com mudanças do kanban e notificações.
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> conectar(
            @RequestHeader(value = "Authorization", required = false) String authorization){
        String token = Sanitizer.token(authorization);
        if (!tokenService.tokenValido(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(eventoService.conectar(tokenService.extrairUsuario(token).id()));
    }

}
