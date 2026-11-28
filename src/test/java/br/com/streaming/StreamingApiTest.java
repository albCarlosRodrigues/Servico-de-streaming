package br.com.streaming;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class StreamingApiTest {
    @Autowired MockMvc http;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    private static final String SENHA = "Senha-forte-123";

    @Test void criaAssinanteComContaPerfilAdultoESenhaProtegida() throws Exception {
        String email = email();
        JsonNode usuario = body(enviar(post("/api/contas"), null,
                cadastro(email, 18, "BASIC")).andExpect(status().isCreated()).andReturn());
        assertThat(usuario.get("tipo").asText()).isEqualTo("ASSINANTE");
        assertThat(usuario.get("perfil").asText()).isEqualTo("ADULTO");
        assertThat(usuario.has("senha")).isFalse();
        String hash = jdbc.queryForObject("select senha from usuario where email=?", String.class, email);
        assertThat(hash).startsWith("$2").isNotEqualTo(SENHA);
        login(email);
    }

    @ParameterizedTest @CsvSource({"-1", "0", "17", "131"})
    void rejeitaIdadeInvalidaDoAssinante(int idade) throws Exception {
        enviar(post("/api/contas"), null, cadastro(email(), idade, "BASIC"))
                .andExpect(status().isBadRequest());
    }

    @Test void rejeitaNomeVazioEmailInvalidoESenhaCurta() throws Exception {
        enviar(post("/api/contas"), null, Map.of("nome", " ", "email", "invalido", "senha", "123", "idade", 30, "plano", "BASIC"))
                .andExpect(status().isBadRequest());
    }

    @Test void emailDuplicadoIgnoraMaiusculasEEspacos() throws Exception {
        String email = email();
        enviar(post("/api/contas"), null, cadastro(email, 30, "BASIC")).andExpect(status().isCreated());
        enviar(post("/api/contas"), null, cadastro("  " + email.toUpperCase() + "  ", 30, "BASIC"))
                .andExpect(status().isConflict());
    }

    @Test void autenticacaoExigeSenhaCorretaESessao() throws Exception {
        String email = email();
        enviar(post("/api/contas"), null, cadastro(email, 30, "BASIC")).andExpect(status().isCreated());
        http.perform(post("/api/sessoes").with(csrf()).param("username", email).param("password", "errada"))
                .andExpect(status().isUnauthorized());
        http.perform(get("/api/filmes")).andExpect(status().isUnauthorized());
        http.perform(get("/api/filmes").session(login(email))).andExpect(status().isOk());
    }

    @Test void operacoesDeEscritaExigemCsrf() throws Exception {
        http.perform(post("/api/contas").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(cadastro(email(), 30, "BASIC")))).andExpect(status().isForbidden());
        http.perform(get("/api/csrf")).andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test void logoutInvalidaSessao() throws Exception {
        MockHttpSession sessao = assinante("BASIC");
        http.perform(post("/api/sessoes/sair").session(sessao).with(csrf())).andExpect(status().isNoContent());
        assertThat(sessao.isInvalid()).isTrue();
        http.perform(get("/api/filmes")).andExpect(status().isUnauthorized());
    }

    @Test void assinanteAdicionaERemoveConvidadoDaPropriaConta() throws Exception {
        MockHttpSession sessao = assinante("STANDARD");
        String email = email();
        JsonNode convidado = convidado(sessao, email, 10, false);
        assertThat(convidado.get("tipo").asText()).isEqualTo("NAO_ASSINANTE");
        assertThat(convidado.get("perfil").asText()).isEqualTo("INFANTIL");
        MockHttpSession sessaoConvidado = login(email);
        http.perform(delete("/api/conta/usuarios/" + convidado.get("id").asLong()).session(sessao).with(csrf()))
                .andExpect(status().isNoContent());
        http.perform(get("/api/filmes").session(sessaoConvidado)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from usuario where email=?", Integer.class, email)).isZero();
    }

    @Test void naoAssinanteNaoPodeAdicionarRemoverMigrarOuExcluirConta() throws Exception {
        MockHttpSession dono = assinante("STANDARD");
        String email = email();
        long id = convidado(dono, email, 20, false).get("id").asLong();
        MockHttpSession convidado = login(email);
        enviar(post("/api/conta/usuarios"), convidado, dadosConvidado(email(), 20, false)).andExpect(status().isForbidden());
        http.perform(delete("/api/conta/usuarios/" + id).session(convidado).with(csrf())).andExpect(status().isForbidden());
        enviar(put("/api/conta/plano"), convidado, Map.of("plano", "PREMIUM")).andExpect(status().isForbidden());
        http.perform(delete("/api/conta").session(convidado).with(csrf())).andExpect(status().isForbidden());
    }

    @Test void naoCriaConvidadoAnonimoNemAceitaTipoOuPerfilForjado() throws Exception {
        enviar(post("/api/conta/usuarios"), null, dadosConvidado(email(), 20, false)).andExpect(status().isUnauthorized());
        MockHttpSession dono = assinante("PREMIUM");
        enviar(post("/api/conta/usuarios"), dono, Map.of("nome", "Teste", "email", email(), "senha", SENHA,
                "idade", 10, "tipo", "ASSINANTE", "perfil", "ADULTO" )).andExpect(status().isBadRequest());
    }

    @Test void naoRemoveUsuariosDeOutraContaNemAssinante() throws Exception {
        MockHttpSession dono = assinante("PREMIUM");
        MockHttpSession outro = assinante("STANDARD");
        long id = convidado(outro, email(), 20, false).get("id").asLong();
        http.perform(delete("/api/conta/usuarios/" + id).session(dono).with(csrf())).andExpect(status().isNotFound());
        long proprio = body(http.perform(get("/api/usuarios/me").session(dono)).andReturn()).get("id").asLong();
        http.perform(delete("/api/conta/usuarios/" + proprio).session(dono).with(csrf())).andExpect(status().isBadRequest());
    }

    @ParameterizedTest @CsvSource({"BASIC,0", "STANDARD,2", "PREMIUM,4"})
    void cotaImpedeNovoConvidadoAoAtingirLimite(String plano, int limite) throws Exception {
        MockHttpSession sessao = assinante(plano);
        http.perform(get("/api/conta/cota").session(sessao)).andExpect(status().isOk())
                .andExpect(jsonPath("$.limite").value(limite)).andExpect(jsonPath("$.disponiveis").value(limite));
        for (int i=0; i<limite; i++) convidado(sessao, email(), 20, false);
        enviar(post("/api/conta/usuarios"), sessao, dadosConvidado(email(), 20, false)).andExpect(status().isConflict());
        http.perform(get("/api/conta/cota").session(sessao)).andExpect(jsonPath("$.usados").value(limite))
                .andExpect(jsonPath("$.disponiveis").value(0));
    }

    @Test void removerConvidadoLiberaCota() throws Exception {
        MockHttpSession dono = assinante("STANDARD");
        long id = convidado(dono, email(), 20, false).get("id").asLong();
        convidado(dono, email(), 20, false);
        http.perform(delete("/api/conta/usuarios/" + id).session(dono).with(csrf())).andExpect(status().isNoContent());
        convidado(dono, email(), 20, false);
    }

    @ParameterizedTest @CsvSource({"0,INFANTIL", "11,INFANTIL", "12,ADOLESCENTE", "17,ADOLESCENTE", "18,ADULTO"})
    void calculaPerfilNosLimitesDeIdade(int idade, String perfil) throws Exception {
        JsonNode convidado = convidado(assinante("STANDARD"), email(), idade, false);
        assertThat(convidado.get("perfil").asText()).isEqualTo(perfil);
    }

    @ParameterizedTest @CsvSource({"BASIC,4", "STANDARD,8", "PREMIUM,12"})
    void catalogoRespeitaPlanoEFormatoPremium(String plano, int quantidade) throws Exception {
        MockHttpSession sessao = assinante(plano);
        JsonNode filmes = body(http.perform(get("/api/filmes").session(sessao)).andExpect(status().isOk()).andReturn());
        assertThat(filmes.size()).isEqualTo(quantidade);
        for (JsonNode filme : filmes) {
            assertThat(filme.has("titulo")).isTrue();
            assertThat(filme.has("planoMinimo")).isEqualTo(!plano.equals("PREMIUM"));
            assertThat(filme.size()).isEqualTo(plano.equals("PREMIUM") ? 1 : 2);
        }
    }

    @ParameterizedTest @CsvSource({"8,false,6", "12,false,9", "17,false,9", "12,true,12", "18,false,12"})
    void catalogoRespeitaPerfilEPermissaoAdolescente(int idade, boolean permissao, int quantidade) throws Exception {
        MockHttpSession dono = assinante("PREMIUM");
        String email = email();
        convidado(dono, email, idade, permissao);
        http.perform(get("/api/filmes").session(login(email))).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(quantidade));
    }

    @Test void criancaNaoRecebeExcecaoDeConteudoAdulto() throws Exception {
        enviar(post("/api/conta/usuarios"), assinante("PREMIUM"), dadosConvidado(email(), 11, true))
                .andExpect(status().isBadRequest());
    }

    @Test void upgradeMantemConvidadosEAtualizaCatalogoDeTodos() throws Exception {
        MockHttpSession dono = assinante("STANDARD");
        String email = email();
        convidado(dono, email, 20, false);
        MockHttpSession outro = login(email);
        enviar(put("/api/conta/plano"), dono, Map.of("plano", "PREMIUM")).andExpect(status().isOk());
        http.perform(get("/api/filmes").session(outro)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(12)).andExpect(jsonPath("$[0].planoMinimo").doesNotExist());
        http.perform(get("/api/conta/cota").session(dono)).andExpect(jsonPath("$.usados").value(1))
                .andExpect(jsonPath("$.disponiveis").value(3));
    }

    @ParameterizedTest @CsvSource({"PREMIUM,STANDARD,2", "PREMIUM,BASIC,0", "STANDARD,BASIC,0"})
    void downgradeExcluiTodosConvidadosEPermiteApenasNovaCota(String origem, String destino, int novaCota) throws Exception {
        MockHttpSession dono = assinante(origem);
        String email = email();
        convidado(dono, email, 20, false);
        MockHttpSession outro = login(email);
        assistir(outro, 1).andExpect(status().isOk());
        enviar(put("/api/conta/plano"), dono, Map.of("plano", destino)).andExpect(status().isOk());
        http.perform(get("/api/filmes").session(outro)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from usuario where email=?", Integer.class, email)).isZero();
        http.perform(get("/api/conta/cota").session(dono)).andExpect(jsonPath("$.usados").value(0))
                .andExpect(jsonPath("$.disponiveis").value(novaCota));
        for (int i=0; i<novaCota; i++) convidado(dono, email(), 20, false);
        enviar(post("/api/conta/usuarios"), dono, dadosConvidado(email(), 20, false)).andExpect(status().isConflict());
    }

    @Test void migrarParaMesmoPlanoRejeitaSemApagarConvidados() throws Exception {
        MockHttpSession dono = assinante("STANDARD");
        convidado(dono, email(), 20, false);
        enviar(put("/api/conta/plano"), dono, Map.of("plano", "STANDARD")).andExpect(status().isConflict());
        http.perform(get("/api/conta/cota").session(dono)).andExpect(jsonPath("$.usados").value(1));
    }

    @Test void assistirBloqueiaPlanoInsuficienteSemRegistrarHistorico() throws Exception {
        MockHttpSession dono = assinante("BASIC");
        assistir(dono, 9).andExpect(status().isForbidden()).andExpect(jsonPath("$.mensagem").isNotEmpty());
        http.perform(get("/api/historico").session(dono)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void assistirBloqueiaPerfilInfantilMasPermiteClassificacao12() throws Exception {
        MockHttpSession dono = assinante("PREMIUM");
        String email = email();
        convidado(dono, email, 8, false);
        MockHttpSession crianca = login(email);
        assistir(crianca, 3).andExpect(status().isForbidden());
        assistir(crianca, 4).andExpect(status().isForbidden());
        assistir(crianca, 2).andExpect(status().isOk());
        http.perform(get("/api/historico").session(crianca)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test void adolescenteAssiste16EExigePermissaoPara18() throws Exception {
        MockHttpSession dono = assinante("PREMIUM");
        String sem = email(), com = email();
        convidado(dono, sem, 12, false);
        convidado(dono, com, 12, true);
        MockHttpSession adolescente = login(sem);
        assistir(adolescente, 3).andExpect(status().isOk());
        assistir(adolescente, 4).andExpect(status().isForbidden());
        assistir(login(com), 4).andExpect(status().isOk());
    }

    @Test void historicoMantemOrdemRepeticoesEIsolamentoEntreUsuarios() throws Exception {
        MockHttpSession dono = assinante("STANDARD");
        String email = email();
        convidado(dono, email, 30, false);
        for (long id : new long[]{1,2,1,1}) assistir(dono, id).andExpect(status().isOk());
        JsonNode historico = body(http.perform(get("/api/historico").session(dono)).andExpect(status().isOk()).andReturn());
        assertThat(historico.findValuesAsText("filmeId")).containsExactly("1", "2", "1", "1");
        assertThat(historico.findValuesAsText("id")).doesNotHaveDuplicates();
        http.perform(get("/api/historico").session(login(email))).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void filmeInexistenteRetorna404SemHistorico() throws Exception {
        MockHttpSession dono = assinante("BASIC");
        assistir(dono, 999999).andExpect(status().isNotFound());
        http.perform(get("/api/historico").session(dono)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void exclusaoDaContaRemoveUsuariosHistoricosESessoes() throws Exception {
        MockHttpSession dono = assinante("STANDARD");
        JsonNode titular = body(http.perform(get("/api/usuarios/me").session(dono)).andReturn());
        String email = email();
        long convidadoId = convidado(dono, email, 20, false).get("id").asLong();
        MockHttpSession outro = login(email);
        assistir(dono, 1).andExpect(status().isOk());
        assistir(outro, 1).andExpect(status().isOk());
        http.perform(delete("/api/conta").session(dono).with(csrf())).andExpect(status().isNoContent());
        http.perform(get("/api/filmes").session(outro)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select count(*) from conta where id=?", Integer.class, titular.get("contaId").asLong())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from historico where usuario_id in (?,?)", Integer.class, titular.get("id").asLong(), convidadoId)).isZero();
    }

    @Test void adicoesConcorrentesNaoUltrapassamCota() throws Exception {
        MockHttpSession dono = assinante("STANDARD");
        convidado(dono, email(), 20, false);
        try (var executor = Executors.newFixedThreadPool(4)) {
            Callable<Integer> adicionar = () -> enviar(post("/api/conta/usuarios"), dono, dadosConvidado(email(), 20, false))
                    .andReturn().getResponse().getStatus();
            var resultados = executor.invokeAll(java.util.List.of(adicionar, adicionar, adicionar, adicionar), 20, TimeUnit.SECONDS);
            var status = new java.util.ArrayList<Integer>();
            for (var resultado : resultados) status.add(resultado.get());
            assertThat(status).containsExactlyInAnyOrder(201, 409, 409, 409);
        }
        http.perform(get("/api/conta/cota").session(dono)).andExpect(jsonPath("$.usados").value(2));
    }

    @Test void sessaoAntigaNaoPodeAcessarNovoCadastroComMesmoEmail() throws Exception {
        MockHttpSession dono = assinante("STANDARD");
        String email = email();
        long id = convidado(dono, email, 20, false).get("id").asLong();
        MockHttpSession antiga = login(email);
        http.perform(delete("/api/conta/usuarios/" + id).session(dono).with(csrf())).andExpect(status().isNoContent());
        enviar(post("/api/contas"), null, cadastro(email, 30, "PREMIUM")).andExpect(status().isCreated());
        http.perform(get("/api/usuarios/me").session(antiga)).andExpect(status().isUnauthorized());
        http.perform(get("/api/filmes").session(login(email))).andExpect(status().isOk());
    }

    @Test void rejeitaIdadeFracionariaSemArredondar() throws Exception {
        enviar(post("/api/contas"), null, Map.of("nome", "Pessoa", "email", email(), "senha", SENHA,
                "idade", 18.5, "plano", "BASIC")).andExpect(status().isBadRequest());
    }

    @Test void reproducaoAguardaDuracaoAntesDeRegistrar() throws Exception {
        MockHttpSession dono = assinante("PREMIUM");
        long inicio = System.nanoTime();
        assistir(dono, 12).andExpect(status().isOk()).andExpect(jsonPath("$.mensagem").value("Filme assistido com sucesso."));
        assertThat(System.nanoTime() - inicio).isGreaterThanOrEqualTo(TimeUnit.SECONDS.toNanos(1));
        http.perform(get("/api/historico").session(dono)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].filmeId").value(12)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test void loginTrocaIdentificadorDaSessao() throws Exception {
        String email = email();
        enviar(post("/api/contas"), null, cadastro(email, 30, "BASIC")).andExpect(status().isCreated());
        MockHttpSession antes = (MockHttpSession) http.perform(get("/api/csrf")).andReturn().getRequest().getSession(false);
        String idAnterior = antes.getId();
        http.perform(post("/api/sessoes").session(antes).with(csrf()).param("username", email).param("password", SENHA))
                .andExpect(status().isNoContent());
        assertThat(antes.getId()).isNotEqualTo(idAnterior);
    }

    @Test void payloadComTiposInvalidosOuCamposAusentesRetorna400() throws Exception {
        for (String dados : java.util.List.of("{}", "{\"idade\":\"vinte\"}", "{", "[]")) {
            http.perform(post("/api/contas").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(dados))
                    .andExpect(status().isBadRequest());
        }
        enviar(post("/api/contas"), null, cadastro(email(), 30, "VIP")).andExpect(status().isBadRequest());
        enviar(post("/api/contas"), null, Map.of("nome", "Pessoa", "email", email(), "senha", "密".repeat(30),
                "idade", 30, "plano", "BASIC")).andExpect(status().isBadRequest());
    }

    @ParameterizedTest @CsvSource({"BASIC,STANDARD,8", "BASIC,PREMIUM,12"})
    void upgradeDoBasicAmpliaCatalogo(String origem, String destino, int quantidade) throws Exception {
        MockHttpSession dono = assinante(origem);
        enviar(put("/api/conta/plano"), dono, Map.of("plano", destino)).andExpect(status().isOk());
        http.perform(get("/api/filmes").session(dono)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(quantidade));
    }

    @Test void tokenCsrfRealFuncionaAntesEDepoisDoLogin() throws Exception {
        MvcResult inicio = http.perform(get("/api/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession sessao = (MockHttpSession) inicio.getRequest().getSession(false);
        JsonNode token = body(inicio);
        String email = email();
        http.perform(post("/api/contas").session(sessao).header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(cadastro(email, 30, "BASIC"))))
                .andExpect(status().isCreated());
        http.perform(post("/api/sessoes").session(sessao).header(token.get("headerName").asText(), token.get("token").asText())
                .param("username", email).param("password", SENHA)).andExpect(status().isNoContent());
        JsonNode novoToken = body(http.perform(get("/api/csrf").session(sessao)).andExpect(status().isOk()).andReturn());
        http.perform(put("/api/conta/plano").session(sessao).header(novoToken.get("headerName").asText(), novoToken.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content("{\"plano\":\"STANDARD\"}")).andExpect(status().isOk());
        http.perform(put("/api/conta/plano").session(sessao).header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content("{\"plano\":\"PREMIUM\"}")).andExpect(status().isForbidden());
    }

    private MockHttpSession assinante(String plano) throws Exception {
        String email = email();
        enviar(post("/api/contas"), null, cadastro(email, 30, plano)).andExpect(status().isCreated());
        return login(email);
    }
    private MockHttpSession login(String email) throws Exception {
        MvcResult result = http.perform(post("/api/sessoes").with(csrf()).param("username", email).param("password", SENHA))
                .andExpect(status().isNoContent()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
    private JsonNode convidado(MockHttpSession sessao, String email, int idade, boolean permissao) throws Exception {
        return body(enviar(post("/api/conta/usuarios"), sessao, dadosConvidado(email, idade, permissao))
                .andExpect(status().isCreated()).andReturn());
    }
    private org.springframework.test.web.servlet.ResultActions assistir(MockHttpSession sessao, long filme) throws Exception {
        return http.perform(post("/api/filmes/" + filme + "/assistir").session(sessao).with(csrf()));
    }
    private org.springframework.test.web.servlet.ResultActions enviar(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            MockHttpSession sessao, Object dados) throws Exception {
        if (sessao != null) request.session(sessao);
        return http.perform(request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(dados)));
    }
    private JsonNode body(MvcResult result) throws Exception { return json.readTree(result.getResponse().getContentAsString()); }
    private String email() { return UUID.randomUUID() + "@teste.local"; }
    private Map<String,Object> cadastro(String email, int idade, String plano) {
        return Map.of("nome", "Pessoa teste", "email", email, "senha", SENHA, "idade", idade, "plano", plano);
    }
    private Map<String,Object> dadosConvidado(String email, int idade, boolean permissao) {
        return Map.of("nome", "Convidado teste", "email", email, "senha", SENHA, "idade", idade, "permiteAdulto", permissao);
    }
}
