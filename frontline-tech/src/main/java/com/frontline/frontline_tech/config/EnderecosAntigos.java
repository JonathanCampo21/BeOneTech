package com.frontline.frontline_tech.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** As telas que saíram levam para o Portal (favoritos e app instalado). */
@Configuration
public class EnderecosAntigos implements WebMvcConfigurer {
    @Override
    public void addViewControllers(ViewControllerRegistry r) {
        r.addRedirectViewController("/admin.html", "/login.html");
        r.addRedirectViewController("/dashboard.html", "/portal.html");
        r.addRedirectViewController("/ministerio.html", "/portal.html");
    }
}
