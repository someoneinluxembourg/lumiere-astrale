package org.lumiere.astrale.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.lumiere.astrale.Configuracao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Tres portas: o site, aberto; a API, so' com chave; e a edicao dos textos, so' com usuario e
 * senha (os da configuracao).
 */
@Configuration
public class Seguranca {

    private static final Logger log = LoggerFactory.getLogger(Seguranca.class);

    private static final String CSP = "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; "
                                      + "script-src 'self'; font-src 'self'; object-src 'none'; base-uri 'self'; "
                                      + "form-action 'self'; frame-ancestors 'none'";

    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http, ChavesDeApi chaves) throws Exception {
        http.securityMatcher("/api/v1/**")
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new FiltroDaChave(chaves), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(401);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"erro\":\"Chave de acesso ausente ou inválida.\"}");
                }));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain site(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/admin/entrar").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().permitAll())
                .formLogin(f -> f.loginPage("/admin/entrar").defaultSuccessUrl("/admin", true)
                        .failureUrl("/admin/entrar?erro"))
                .logout(l -> l.logoutUrl("/admin/sair").logoutSuccessUrl("/"))
                // o formulario do mapa e a busca de cidades nao mudam nada de ninguem
                .csrf(c -> c.ignoringRequestMatchers("/mapa", "/cidades", "/mapa.pdf", "/transitos", "/transitos.pdf", "/revolucao",
                        "/revolucao.pdf", "/sinastria", "/sinastria.pdf"))
                .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(CSP))
                        .referrerPolicy(r -> r.policy(
                                org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)));
        return http.build();
    }

    @Bean
    PasswordEncoder codificador() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService usuarios(Configuracao config, PasswordEncoder codificador) {
        Configuracao.Admin a = config.admin();
        if (a == null || a.senha() == null || a.senha().isBlank()) {
            log.warn("Sem ASTRALE_ADMIN_SENHA: a edicao dos textos fica fechada");
            return new InMemoryUserDetailsManager();
        }
        String usuario = a.usuario() == null || a.usuario().isBlank() ? "admin" : a.usuario();
        return new InMemoryUserDetailsManager(User.withUsername(usuario).password(codificador.encode(a.senha()))
                .roles("ADMIN").build());
    }

    /** Confere a chave em "Authorization: Bearer la_..." ou "X-Api-Key: la_...". */
    static final class FiltroDaChave extends OncePerRequestFilter {

        private final ChavesDeApi chaves;

        FiltroDaChave(ChavesDeApi chaves) {
            this.chaves = chaves;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            String chave = req.getHeader("X-Api-Key");
            String aut = req.getHeader("Authorization");
            if (chave == null && aut != null && aut.startsWith("Bearer ")) {
                chave = aut.substring(7).strip();
            }
            if (chave != null) {
                chaves.conferir(chave).ifPresent(c -> SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken("chave:" + c.nome(), null,
                                List.of(new SimpleGrantedAuthority("ROLE_API")))));
            }
            chain.doFilter(req, res);
        }
    }
}
