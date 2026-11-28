package br.com.streaming;

import br.com.streaming.api.ApiException;
import br.com.streaming.api.Cadastros;
import br.com.streaming.domain.Plano;
import br.com.streaming.domain.Usuario;
import br.com.streaming.service.ContaService;
import br.com.streaming.service.ConteudoService;
import br.com.streaming.service.ReproducaoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;

@SpringBootTest
class ReproducaoConcorrenteTest {
    @Autowired ContaService contas;
    @Autowired ConteudoService conteudo;
    @Autowired ReproducaoService reproducao;
    @Autowired JdbcTemplate jdbc;

    @Test void downgradeDuranteReproducaoBloqueiaFilmeENaoGravaHistorico() throws Exception {
        Usuario dono = dono();
        FutureTask<?> tarefa = new FutureTask<>(() -> reproducao.assistir(identidade(dono), 12));
        Thread thread = Thread.ofPlatform().start(tarefa);
        try {
            aguardarReproducao(thread);
            contas.migrar(identidade(dono), Plano.STANDARD);
            verificarFalha(tarefa, 403);
            assertThat(conteudo.historico(identidade(dono))).isEmpty();
        } finally { thread.interrupt(); thread.join(5000); }
    }

    @Test void exclusaoDuranteReproducaoImpedeRegistroDoConvidadoRemovido() throws Exception {
        Usuario dono = dono();
        Usuario convidado = contas.adicionar(identidade(dono), new Cadastros.Convidado("Convidado", email(), "Senha-123456", 20, false));
        FutureTask<?> tarefa = new FutureTask<>(() -> reproducao.assistir(identidade(convidado), 12));
        Thread thread = Thread.ofPlatform().start(tarefa);
        try {
            aguardarReproducao(thread);
            contas.remover(identidade(dono), convidado.id());
            verificarFalha(tarefa, 401);
            assertThat(jdbc.queryForObject("select count(*) from historico where usuario_id=?", Integer.class, convidado.id())).isZero();
        } finally { thread.interrupt(); thread.join(5000); }
    }

    @Test void interrupcaoNaoMarcaFilmeComoAssistido() throws Exception {
        Usuario dono = dono();
        FutureTask<?> tarefa = new FutureTask<>(() -> reproducao.assistir(identidade(dono), 12));
        Thread thread = Thread.ofPlatform().start(tarefa);
        try {
            aguardarReproducao(thread);
            thread.interrupt();
            verificarFalha(tarefa, 503);
            assertThat(conteudo.historico(identidade(dono))).isEmpty();
        } finally { thread.interrupt(); thread.join(5000); }
    }

    private Usuario dono() { return contas.cadastrar(new Cadastros.Assinante("Titular", email(), "Senha-123456", 30, Plano.PREMIUM)); }
    private String email() { return UUID.randomUUID() + "@concorrente.local"; }
    private String identidade(Usuario usuario) { return Long.toString(usuario.id()); }
    private void aguardarReproducao(Thread thread) {
        await().atMost(Duration.ofSeconds(5)).pollInterval(Duration.ofMillis(10))
                .until(() -> thread.getState() == Thread.State.TIMED_WAITING);
    }
    private void verificarFalha(FutureTask<?> tarefa, int status) throws Exception {
        ExecutionException erro = catchThrowableOfType(ExecutionException.class, () -> tarefa.get(5, TimeUnit.SECONDS));
        assertThat(erro).isNotNull();
        assertThat(erro.getCause()).isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status().value()).isEqualTo(status));
    }
}
