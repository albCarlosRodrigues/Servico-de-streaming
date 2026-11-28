package br.com.streaming.security;

import br.com.streaming.persistence.StreamingRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean UserDetailsService usuarios(StreamingRepository repository) {
        return email -> repository.usuario(email).map(u -> User.withUsername(Long.toString(u.id())).password(u.senha()).roles(u.tipo().name()).build())
                .orElseThrow(() -> new UsernameNotFoundException("Credenciais invalidas"));
    }
    @Bean SecurityFilterChain security(HttpSecurity http, StreamingRepository repository) throws Exception {
        return http.authorizeHttpRequests(a -> a.requestMatchers("/api/csrf", "/api/contas", "/api/sessoes", "/error").permitAll().anyRequest().authenticated())
                .requestCache(c -> c.disable())
                .exceptionHandling(e -> e.authenticationEntryPoint((req,res,ex) -> responder(res,401,"Autenticacao necessaria."))
                        .accessDeniedHandler((req,res,ex) -> responder(res,403,"Operacao proibida ou token CSRF ausente/invalido.")))
                .formLogin(f -> f.loginProcessingUrl("/api/sessoes").successHandler((req,res,auth) -> res.setStatus(204))
                        .failureHandler((req,res,ex) -> responder(res,401,"Credenciais invalidas.")))
                .logout(l -> l.logoutUrl("/api/sessoes/sair").logoutSuccessHandler((req,res,auth) -> res.setStatus(204)))
                .addFilterBefore(new OncePerRequestFilter() {
                    @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
                        var auth = SecurityContextHolder.getContext().getAuthentication();
                        if (auth != null && !(auth instanceof AnonymousAuthenticationToken) && repository.usuarioPorId(Long.parseLong(auth.getName())).isEmpty()) {
                            SecurityContextHolder.clearContext();
                            var session = req.getSession(false);
                            if (session != null) session.invalidate();
                            responder(res,401,"Usuario removido. Sessao encerrada.");
                            return;
                        }
                        chain.doFilter(req,res);
                    }
                }, AuthorizationFilter.class).build();
    }
    private static void responder(HttpServletResponse response, int status, String mensagem) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"mensagem\":\"" + mensagem + "\"}");
    }
}
