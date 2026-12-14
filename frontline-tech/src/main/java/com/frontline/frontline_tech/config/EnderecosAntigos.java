package com.frontline.frontline_tech.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** A raiz do site abre o login; as telas que saíram levam para o Portal (favoritos e app instalado). */
@Configuration
public class EnderecosAntigos implements WebMvcConfigurer {
    @Override
    public void addViewControllers(ViewControllerRegistry r) {
        r.addRedirectViewController("/", "/login.html");
        r.addRedirectViewController("/index.html", "/login.html");
        r.addRedirectViewController("/admin.html", "/login.html");
        r.addRedirectViewController("/dashboard.html", "/portal.html");
        r.addRedirectViewController("/ministerio.html", "/portal.html");
    }
}
