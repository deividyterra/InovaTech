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

    //recebe os serviços usados pelas rotas de ingrediente.
    public IngredienteController(IngredienteService ingredienteService, UsuarioService usuarioService) {
        this.ingredienteService = ingredienteService;
        this.usuarioService = usuarioService;
    }

    //cadastra um novo ingrediente no estoque, apenas para administrador.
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

    //exclui um ingrediente que não esteja em nenhum prato, apenas para administrador.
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

    //consulta os dados de um ingrediente específico, apenas para administrador.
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

    //atualiza os dados e a quantidade em estoque de um ingrediente, apenas para administrador.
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

    //lista todos os ingredientes com a quantidade em estoque, apenas para administrador.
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
