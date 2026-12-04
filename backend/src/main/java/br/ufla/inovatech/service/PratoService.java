package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.prato.AtualizaRequest;
import br.ufla.inovatech.dto.prato.CadastroRequest;
import br.ufla.inovatech.dto.prato.IngredienteRequest;
import br.ufla.inovatech.dto.prato.IngredienteResponse;
import br.ufla.inovatech.dto.prato.LerResponse;
import br.ufla.inovatech.model.Ingrediente;
import br.ufla.inovatech.model.Prato;
import br.ufla.inovatech.model.PratoIngrediente;
import br.ufla.inovatech.repository.IngredienteRepository;
import br.ufla.inovatech.repository.PratoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PratoService {

    private PratoRepository pratoRepository;
    private IngredienteRepository ingredienteRepository;

    public PratoService(PratoRepository pratoRepository,IngredienteRepository ingredienteRepository){
        this.pratoRepository = pratoRepository;
        this.ingredienteRepository = ingredienteRepository;
    }

    @Transactional
    public LerResponse cadastrar(CadastroRequest request){
        Prato prato = new Prato();
        prato.setNome(request.nome());
        prato.setDescricao(request.descricao());
        prato.setPreco(request.preco());
        vincularIngredientes(prato, request.ingredientes());
        pratoRepository.save(prato);

        return paraResponse(prato);
    }

    public Prato consultarId(Integer id){
        return pratoRepository.findByIdAndAtivoTrue(id);
    }

    @Transactional(readOnly = true)
    public LerResponse consultarPorId(Integer id){
        Prato prato = consultarId(id);
        return prato != null ? paraResponse(prato) : null;
    }

    @Transactional(readOnly = true)
    public List<LerResponse> consultarTodos(){
        List<Prato> pratos = pratoRepository.findByAtivoTrueOrderByNomeAsc();
        List<LerResponse> responses = new ArrayList<>();
        for(Prato p : pratos){
            responses.add(paraResponse(p));
        }
        return responses;
    }

    @Transactional
    public LerResponse atualizar(Integer id, AtualizaRequest request){
        Prato prato = consultarId(id);
        if (prato == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Prato não encontrado");
        }

        prato.setNome(request.nome());
        prato.setDescricao(request.descricao());
        prato.setPreco(request.preco());
        vincularIngredientes(prato, request.ingredientes());
        pratoRepository.save(prato);

        return paraResponse(prato);
    }

    @Transactional
    public boolean deletar(Integer id){
        Prato prato = consultarId(id);
        if (prato == null) return false;

        if (pratoRepository.possuiPedidos(id)) {
            prato.setAtivo(false);
            pratoRepository.save(prato);
            return true;
        }

        pratoRepository.delete(prato);
        return true;
    }

    private void vincularIngredientes(Prato prato, List<IngredienteRequest> ingredientes){
        Map<Integer, PratoIngrediente> vinculados = new HashMap<>();
        for(PratoIngrediente pi : prato.getIngredientes()){
            vinculados.put(pi.getIngrediente().getId(), pi);
        }

        Set<Integer> informados = new HashSet<>();
        for(IngredienteRequest item : ingredientes){
            if (!informados.add(item.idIngrediente())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingrediente informado mais de uma vez");
            }

            PratoIngrediente vinculo = vinculados.get(item.idIngrediente());
            if (vinculo == null) {
                Ingrediente ingrediente = ingredienteRepository.findById(item.idIngrediente()).orElse(null);
                if (ingrediente == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingrediente não cadastrado");
                }
                vinculo = new PratoIngrediente(prato, ingrediente);
                prato.getIngredientes().add(vinculo);
            }
            vinculo.setQuantidade(item.quantidade());
        }

        prato.getIngredientes().removeIf(pi -> !informados.contains(pi.getIngrediente().getId()));
    }

    private LerResponse paraResponse(Prato p){
        List<IngredienteResponse> ingredientes = new ArrayList<>();
        for(PratoIngrediente pi : p.getIngredientes()){
            Ingrediente i = pi.getIngrediente();
            ingredientes.add(new IngredienteResponse(i.getId(), i.getNome(), i.getUnidadeMedida(), pi.getQuantidade()));
        }
        return new LerResponse(p.getId(), p.getNome(), p.getDescricao(), p.getPreco(), ingredientes);
    }

}
