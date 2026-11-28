package br.com.streaming.service;

import br.com.streaming.api.*;
import br.com.streaming.domain.*;
import br.com.streaming.persistence.StreamingRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import static org.springframework.http.HttpStatus.*;

@Service
public class ContaService {
    private final StreamingRepository repository;
    private final PasswordEncoder senhas;
    public ContaService(StreamingRepository repository, PasswordEncoder senhas) { this.repository = repository; this.senhas = senhas; }

    @Transactional
    public Usuario cadastrar(Cadastros.Assinante dados) {
        validarCredenciais(dados.email(), dados.senha());
        if (repository.usuario(dados.email()).isPresent()) throw new ApiException(CONFLICT, "Email ja cadastrado.");
        long contaId = repository.criarConta(dados.plano());
        return repository.criarUsuario(contaId, dados.nome(), dados.email(), senhas.encode(dados.senha()), dados.idade(), TipoUsuario.ASSINANTE, false);
    }
    public Usuario atual(String identidade) {
        return repository.usuarioPorId(Long.parseLong(identidade)).orElseThrow(() -> new ApiException(UNAUTHORIZED, "Usuario nao existe mais. Entre novamente."));
    }

    public record Contexto(Usuario usuario, Conta conta) { }
    public record Cota(Plano plano, int limite, int usados, int disponiveis) { }

    public Contexto contexto(String identidade, boolean bloquear) {
        Usuario usuario = atual(identidade);
        Conta conta = repository.conta(usuario.contaId(), bloquear)
                .orElseThrow(() -> new ApiException(UNAUTHORIZED, "Conta removida."));
        // Um downgrade pode ter removido o usuario enquanto esta transacao aguardava o bloqueio.
        if (bloquear) usuario = atual(identidade);
        return new Contexto(usuario, conta);
    }

    private Contexto assinante(String identidade) {
        if (atual(identidade).tipo() != TipoUsuario.ASSINANTE) throw new ApiException(FORBIDDEN, "Somente o assinante pode gerenciar a conta.");
        return contexto(identidade, true);
    }

    @Transactional
    public Usuario adicionar(String identidade, Cadastros.Convidado dados) {
        Contexto contexto = assinante(identidade);
        validarCredenciais(dados.email(), dados.senha());
        if (dados.permiteAdulto() && Perfil.daIdade(dados.idade()) != Perfil.ADOLESCENTE)
            throw new ApiException(BAD_REQUEST, "Permissao adulta e exclusiva de perfil adolescente.");
        if (repository.convidados(contexto.conta().id()) >= contexto.conta().plano().cota())
            throw new ApiException(CONFLICT, "Cota de compartilhamento do plano atingida.");
        if (repository.usuario(dados.email()).isPresent()) throw new ApiException(CONFLICT, "Email ja cadastrado.");
        return repository.criarUsuario(contexto.conta().id(), dados.nome(), dados.email(), senhas.encode(dados.senha()),
                dados.idade(), TipoUsuario.NAO_ASSINANTE, dados.permiteAdulto());
    }

    @Transactional
    public void remover(String identidade, long usuarioId) {
        Contexto contexto = assinante(identidade);
        Usuario alvo = repository.usuarioDaConta(contexto.conta().id(), usuarioId)
                .orElseThrow(() -> new ApiException(NOT_FOUND, "Usuario nao encontrado nesta conta."));
        if (alvo.tipo() == TipoUsuario.ASSINANTE) throw new ApiException(BAD_REQUEST, "Use a exclusao da conta para remover o assinante.");
        repository.removerUsuario(alvo.id());
    }

    @Transactional
    public Cota cota(String identidade) {
        Contexto contexto = contexto(identidade, true);
        int usados = repository.convidados(contexto.conta().id());
        int limite = contexto.conta().plano().cota();
        return new Cota(contexto.conta().plano(), limite, usados, Math.max(0, limite - usados));
    }

    @Transactional
    public Conta migrar(String identidade, Plano destino) {
        Contexto contexto = assinante(identidade);
        Plano origem = contexto.conta().plano();
        if (origem == destino) throw new ApiException(CONFLICT, "A conta ja possui este plano.");
        if (destino.inferiorA(origem)) repository.removerConvidados(contexto.conta().id());
        repository.mudarPlano(contexto.conta().id(), destino);
        return new Conta(contexto.conta().id(), destino);
    }

    @Transactional
    public void excluir(String identidade) {
        Contexto contexto = assinante(identidade);
        repository.removerConta(contexto.conta().id());
    }
    private void validarCredenciais(String email, String senha) {
        String normalizado = StreamingRepository.normalizarEmail(email);
        if (!normalizado.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") || senha.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ApiException(BAD_REQUEST, "Email invalido ou senha excede 72 bytes UTF-8.");
    }
}
