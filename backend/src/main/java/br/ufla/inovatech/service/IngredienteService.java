package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.ingrediente.AtualizaRequest;
import br.ufla.inovatech.dto.ingrediente.CadastroRequest;
import br.ufla.inovatech.dto.ingrediente.LerResponse;
import br.ufla.inovatech.model.Ingrediente;
import br.ufla.inovatech.repository.IngredienteRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class IngredienteService {

    private IngredienteRepository ingredienteRepository;

    //recebe o repositório de ingrediente.
    public IngredienteService(IngredienteRepository ingredienteRepository){
        this.ingredienteRepository = ingredienteRepository;
    }

    //cria o ingrediente sempre com quantidade zero no estoque.
    public LerResponse cadastrar(CadastroRequest request){
        Ingrediente ingrediente = new Ingrediente();
        ingrediente.setNome(request.nome());
        ingrediente.setUnidadeMedida(request.unidadeMedida());
        ingrediente.setQuantidadeEstoque(BigDecimal.ZERO);
        ingrediente.setAtualizadoEm(LocalDateTime.now());
        ingredienteRepository.save(ingrediente);

        return paraResponse(ingrediente);
    }

    //busca um ingrediente pelo id, retornando null se não existir.
    public Ingrediente consultarId(Integer id){
        return ingredienteRepository.findById(id).orElse(null);
    }

    //retorna os dados de um ingrediente ou null se não existir.
    public LerResponse consultarPorId(Integer id){
        Ingrediente ingrediente = consultarId(id);
        return ingrediente != null ? paraResponse(ingrediente) : null;
    }

    //retorna todos os ingredientes ordenados por nome.
    public List<LerResponse> consultarTodos(){
        List<Ingrediente> ingredientes = ingredienteRepository.findAllByOrderByNomeAsc();
        List<LerResponse> responses = new ArrayList<>();
        for(Ingrediente i : ingredientes){
            responses.add(paraResponse(i));
        }
        return responses;
    }

    //altera os dados e a quantidade em estoque do ingrediente.
    public LerResponse atualizar(Integer id, AtualizaRequest request){
        Ingrediente ingrediente = consultarId(id);
        if (ingrediente == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ingrediente não encontrado");
        }

        ingrediente.setNome(request.nome());
        ingrediente.setUnidadeMedida(request.unidadeMedida());
        ingrediente.setQuantidadeEstoque(request.quantidadeEstoque());
        ingrediente.setAtualizadoEm(LocalDateTime.now());
        ingredienteRepository.save(ingrediente);

        return paraResponse(ingrediente);
    }

    //exclui o ingrediente, impedindo a exclusão se ele estiver em algum prato.
    public boolean deletar(Integer id){
        Ingrediente ingrediente = consultarId(id);
        if (ingrediente == null) return false;

        if (ingredienteRepository.possuiPratos(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Não é possível excluir o Ingrediente, pois ele está associado a um ou mais Pratos");
        }

        ingredienteRepository.delete(ingrediente);
        return true;
    }

    //converte o ingrediente para a resposta da consulta.
    private LerResponse paraResponse(Ingrediente i){
        return new LerResponse(i.getId(), i.getNome(), i.getUnidadeMedida(), i.getQuantidadeEstoque(), i.getAtualizadoEm());
    }

}
