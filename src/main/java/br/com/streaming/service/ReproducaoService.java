package br.com.streaming.service;

import br.com.streaming.api.ApiException;
import br.com.streaming.domain.Historico;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.time.Duration;

@Service
public class ReproducaoService {
    private final ConteudoService conteudo;
    public ReproducaoService(ConteudoService conteudo) { this.conteudo = conteudo; }

    public Historico assistir(String identidade, long filmeId) {
        var filme = conteudo.preparar(identidade, filmeId);
        try {
            Thread.sleep(Duration.ofSeconds(filme.duracaoSegundos()));
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Reproducao interrompida. Nenhum historico registrado.");
        }
        // Revalida depois da espera: uma exclusao ou migracao pode ter ocorrido durante a reproducao.
        return conteudo.registrar(identidade, filmeId);
    }
}
