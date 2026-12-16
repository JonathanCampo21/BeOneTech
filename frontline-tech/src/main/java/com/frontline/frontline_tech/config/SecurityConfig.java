package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.security.SecurityFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private SecurityFilter securityFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(request -> {
                    CorsConfiguration config = new CorsConfiguration();
                    config.setAllowedOrigins(List.of("*"));
                    config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
                    config.setAllowedHeaders(List.of("*"));
                    return config;
                }))
                .authorizeHttpRequests(auth -> auth
                        // 1. TELA ABERTA: O Front-end não precisa de token para carregar visualmente
                        .requestMatchers("/", "/index.html", "/*.html", "/style.css", "/*.js", "/images/**", "/static/**").permitAll()

                        // 2. PORTA DO LOGIN: A rota de fazer login tem que ser pública
                        .requestMatchers("/api/auth/login").permitAll()

                        // -> Sem login: ler os louvores e abrir UMA escala pelo código do link do WhatsApp
                        .requestMatchers(HttpMethod.GET, "/api/escalas/link/*", "/api/louvores/**").permitAll()
                        // -> Sem login: o calendário pessoal (o app de calendário não faz login; a chave do link confere a pessoa)
                        .requestMatchers(HttpMethod.GET, "/api/agenda/*/*").permitAll()

                        // 3. A CATRACA: Daqui pra baixo, TUDO dentro de /api exige o Token!
                        .requestMatchers("/api/**").authenticated()

                        .anyRequest().permitAll()
                )

                // Avisa ao Spring que não vamos usar sessões antigas, só o nosso JWT Stateless
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Coloca o nosso Segurança NA FRENTE da porta
                .addFilterBefore(securityFilter, UsernamePasswordAuthenticationFilter.class)

                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(frame -> frame.disable()));

        return http.build();
    }
}
