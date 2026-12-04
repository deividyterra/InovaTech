package br.ufla.inovatech.controller;

import br.ufla.inovatech.dto.estatistica.EstatisticaResponse;
import br.ufla.inovatech.service.EstatisticaService;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.service.UsuarioService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/estatistica")
public class EstatisticaController {

    private final EstatisticaService estatisticaService;
    private final UsuarioService usuarioService;

    //recebe os serviços usados na rota de estatísticas.
    public EstatisticaController(EstatisticaService estatisticaService, UsuarioService usuarioService) {
        this.estatisticaService = estatisticaService;
        this.usuarioService = usuarioService;
    }

    //exibe ao administrador os indicadores dos pedidos encerrados no período informado.
    @GetMapping
    public ResponseEntity<EstatisticaResponse> consultar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "inicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(value = "fim", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(estatisticaService.consultar(inicio, fim));
    }

}
