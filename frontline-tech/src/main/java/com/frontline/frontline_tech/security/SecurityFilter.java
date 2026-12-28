package com.frontline.frontline_tech.security;

import com.frontline.frontline_tech.config.IgrejaAtual;
import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.repository.MembroRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;

@Component
public class SecurityFilter extends OncePerRequestFilter {

    @Autowired
    private TokenService tokenService;

    @Autowired
    private MembroRepository membroRepository; // <-- Agora usamos o MembroRepository!

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        Long igreja = null; // sem login, nenhum dado de igreja é alcançado
        var token = recuperarToken(request);

        if (token != null) {
            var subject = tokenService.validarToken(token);

            // A igreja vem da ficha, nunca do pedido; sem ficha com esse id, ou com a igreja desativada, não há login
            Long id = subject.matches("\\d+") ? Long.valueOf(subject) : null;
            Igreja dela = id == null ? null : IgrejaAtual.emTodas(() -> membroRepository.igrejaDe(id)).orElse(null);
            if (dela != null) {
                igreja = dela.getId();
                // A tela esconde estas áreas; em toda resposta, para quem já estava com login saber da mudança
                response.setHeader("X-Areas-Desligadas", URLEncoder.encode(String.join(",", dela.getAreasDesligadas()), StandardCharsets.UTF_8));
                IgrejaAtual.em(igreja, () -> membroRepository.registrarAcesso(id, LocalDateTime.now())); // o radar
                var authentication = new UsernamePasswordAuthenticationToken(subject, null, Collections.emptyList());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }

        try (var escopo = IgrejaAtual.abrir(igreja)) {
            filterChain.doFilter(request, response);
        }
    }

    private String recuperarToken(HttpServletRequest request) {
        var authHeader = request.getHeader("Authorization");
        if (authHeader == null) return null;
        return authHeader.replace("Bearer ", ""); 
    }
}
