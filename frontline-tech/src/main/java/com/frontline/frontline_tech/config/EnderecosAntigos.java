package com.frontline.frontline_tech.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** A raiz do site abre o login; as telas de sugestões, que saíram, levam para "Nosso ministério" (favoritos e app instalado). */
@Configuration
public class EnderecosAntigos implements WebMvcConfigurer {
    @Override
    public void addViewControllers(ViewControllerRegistry r) {
        r.addRedirectViewController("/", "/login.html");
        r.addRedirectViewController("/index.html", "/login.html");
        r.addRedirectViewController("/admin.html", "/login.html");
        r.addRedirectViewController("/dashboard.html", "/ministerio.html");
    }
}
