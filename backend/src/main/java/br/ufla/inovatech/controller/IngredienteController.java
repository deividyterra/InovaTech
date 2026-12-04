package br.ufla.inovatech.controller;

import br.ufla.inovatech.dto.ingrediente.*;
import br.ufla.inovatech.service.IngredienteService;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/ingrediente")
public class IngredienteController {

    private final IngredienteService ingredienteService;
    private final UsuarioService usuarioService;

    public IngredienteController(IngredienteService ingredienteService, UsuarioService usuarioService) {
        this.ingredienteService = ingredienteService;
        this.usuarioService = usuarioService;
    }

    @PostMapping("/cadastro")
    public ResponseEntity<LerResponse> cadastrar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody @Valid CadastroRequest request){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(ingredienteService.cadastrar(request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ingredienteService.deletar(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<LerResponse> consultarPorId(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        LerResponse ingrediente = ingredienteService.consultarPorId(id);
        return ingrediente != null
                ? ResponseEntity.ok(ingrediente)
                : ResponseEntity.notFound().build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<LerResponse> atualizar(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Integer id,
            @RequestBody @Valid AtualizaRequest request){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if (status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.ok(ingredienteService.atualizar(id, request));
    }

    @GetMapping
    public ResponseEntity<List<LerResponse>> consultarTodos(
            @RequestHeader(value = "Authorization", required = false) String authorization){
        HttpStatus status = usuarioService.validarPermissao(Sanitizer.token(authorization));
        if(status != HttpStatus.OK) {
            return ResponseEntity.status(status).build();
        }
        return ResponseEntity.status(HttpStatus.OK).body(ingredienteService.consultarTodos());
    }

}
