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

    public IngredienteService(IngredienteRepository ingredienteRepository){
        this.ingredienteRepository = ingredienteRepository;
    }

    public LerResponse cadastrar(CadastroRequest request){
        Ingrediente ingrediente = new Ingrediente();
        ingrediente.setNome(request.nome());
        ingrediente.setUnidadeMedida(request.unidadeMedida());
        ingrediente.setQuantidadeEstoque(BigDecimal.ZERO);
        ingrediente.setAtualizadoEm(LocalDateTime.now());
        ingredienteRepository.save(ingrediente);

        return paraResponse(ingrediente);
    }

    public Ingrediente consultarId(Integer id){
        return ingredienteRepository.findById(id).orElse(null);
    }

    public LerResponse consultarPorId(Integer id){
        Ingrediente ingrediente = consultarId(id);
        return ingrediente != null ? paraResponse(ingrediente) : null;
    }

    public List<LerResponse> consultarTodos(){
        List<Ingrediente> ingredientes = ingredienteRepository.findAllByOrderByNomeAsc();
        List<LerResponse> responses = new ArrayList<>();
        for(Ingrediente i : ingredientes){
            responses.add(paraResponse(i));
        }
        return responses;
    }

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

    private LerResponse paraResponse(Ingrediente i){
        return new LerResponse(i.getId(), i.getNome(), i.getUnidadeMedida(), i.getQuantidadeEstoque(), i.getAtualizadoEm());
    }

}
