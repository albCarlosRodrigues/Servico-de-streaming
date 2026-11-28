package br.com.streaming.service;

import br.com.streaming.api.ApiException;
import br.com.streaming.domain.*;
import br.com.streaming.persistence.StreamingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import static org.springframework.http.HttpStatus.*;

@Service
public class ConteudoService {
    private final ContaService contas;
    private final StreamingRepository repository;
    public ConteudoService(ContaService contas, StreamingRepository repository) { this.contas = contas; this.repository = repository; }

    @Transactional(readOnly = true)
    public List<Map<String,String>> catalogo(String identidade) {
        var contexto = contas.contexto(identidade, false);
        return repository.filmes().stream().filter(filme -> permitido(contexto, filme))
                .map(filme -> contexto.conta().plano() == Plano.PREMIUM ? Map.of("titulo", filme.titulo())
                        : Map.of("titulo", filme.titulo(), "planoMinimo", filme.planoMinimo().name())).toList();
    }

    @Transactional(readOnly = true)
    public Filme preparar(String identidade, long filmeId) { return autorizar(contas.contexto(identidade, false), filmeId); }

    @Transactional
    public Historico registrar(String identidade, long filmeId) {
        var contexto = contas.contexto(identidade, true);
        Filme filme = autorizar(contexto, filmeId);
        return repository.registrar(contexto.usuario().id(), filme, Instant.now());
    }

    @Transactional(readOnly = true)
    public List<Historico> historico(String identidade) { return repository.historico(contas.atual(identidade).id()); }

    private Filme autorizar(ContaService.Contexto contexto, long filmeId) {
        Filme filme = repository.filme(filmeId).orElseThrow(() -> new ApiException(NOT_FOUND, "Filme nao encontrado."));
        if (!contexto.conta().plano().permite(filme.planoMinimo())) throw new ApiException(FORBIDDEN, "O plano da conta nao permite este filme.");
        if (!contexto.usuario().perfil().permite(filme.classificacao(), contexto.usuario().permiteAdulto()))
            throw new ApiException(FORBIDDEN, "O perfil do usuario nao permite esta classificacao etaria.");
        return filme;
    }
    private boolean permitido(ContaService.Contexto contexto, Filme filme) {
        return contexto.conta().plano().permite(filme.planoMinimo())
                && contexto.usuario().perfil().permite(filme.classificacao(), contexto.usuario().permiteAdulto());
    }
}
