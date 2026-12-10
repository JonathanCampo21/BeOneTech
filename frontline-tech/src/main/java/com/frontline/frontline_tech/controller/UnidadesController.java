package com.frontline.frontline_tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.config.CatalogoUnidades;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Entrega o catálogo como script síncrono, para as páginas lerem antes do auth.js. */
@RestController
public class UnidadesController {

    private final ObjectMapper mapper;

    public UnidadesController(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping(value = "/unidades.js", produces = "application/javascript;charset=UTF-8")
    public String script() throws IOException {
        ClassPathResource helpers = new ClassPathResource("static/unidades-helpers.js");
        String js = helpers.exists() ? helpers.getContentAsString(StandardCharsets.UTF_8) : "";
        return "window.UNIDADES = " + mapper.writeValueAsString(CatalogoUnidades.UNIDADES) + ";\n" + js;
    }
}
