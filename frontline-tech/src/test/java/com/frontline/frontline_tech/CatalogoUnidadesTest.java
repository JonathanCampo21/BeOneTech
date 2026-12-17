package com.frontline.frontline_tech;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.frontline.frontline_tech.config.CatalogoUnidades;
import com.frontline.frontline_tech.controller.UnidadesController;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CatalogoUnidadesTest {

    private List<String> ministerios(String unidade) {
        return CatalogoUnidades.UNIDADES.stream().filter(u -> u.chave().equals(unidade)).findFirst().orElseThrow()
                .ministerios().stream().map(CatalogoUnidades.Ministerio::chave).toList();
    }

    @Test
    void catalogoTemAsTresUnidadesNaOrdem() {
        assertEquals(List.of("FRONTLINE", "BEONE", "BASE"),
                CatalogoUnidades.UNIDADES.stream().map(CatalogoUnidades.Unidade::chave).toList());
    }

    @Test
    void baseTemOsMinisteriosInformados() {
        assertEquals(List.of("LOUVOR", "COMUNICAÇÃO", "TECNICA", "JOIN", "SALT", "DIRECAO"), ministerios("BASE"));
    }

    @Test
    void direcaoDeCultoNaBeOneENaBase() {
        assertTrue(ministerios("BEONE").contains("DIRECAO"));
        assertEquals(List.of("Coordenador", "Apoio Direção"), CatalogoUnidades.funcoesDaUnidade("BEONE").get("DIRECAO"));
        assertEquals(List.of("Coordenador", "Apoio Direção"), CatalogoUnidades.funcoesDaUnidade("BASE").get("DIRECAO"));
    }

    @Test
    void frontlineEhUniaoSemRepetir() {
        assertEquals(List.of("LOUVOR", "COMUNICAÇÃO", "TECNICA", "SALT", "JOIN", "KIDS", "DIRECAO"), ministerios("FRONTLINE"));
        // o líder do Frontline monta escala com as mesmas funções das unidades
        assertEquals(CatalogoUnidades.funcoesDaUnidade("BEONE").get("KIDS"), CatalogoUnidades.funcoesDaUnidade("FRONTLINE").get("KIDS"));
        assertEquals(CatalogoUnidades.funcoesDaUnidade("BASE").get("TECNICA"), CatalogoUnidades.funcoesDaUnidade("FRONTLINE").get("TECNICA"));
    }

    @Test
    void funcoesDaBeOneIguaisAoCatalogoAntigo() {
        assertEquals(List.of("Vocal", "Violão", "Guitarra", "Baixo", "Bateria", "Teclado", "Ministro", "Diretor Musical"),
                CatalogoUnidades.funcoesDaUnidade("BEONE").get("LOUVOR"));
        assertEquals(CatalogoUnidades.funcoesDaUnidade("BEONE").get("JOIN"),
                CatalogoUnidades.funcoesDaUnidade("BASE").get("JOIN"));
    }

    @Test
    void scriptExpoeUnidades() throws Exception {
        String js = new UnidadesController(new ObjectMapper()).script();
        assertTrue(js.startsWith("window.UNIDADES = ["), js.substring(0, Math.min(60, js.length())));
        assertTrue(js.contains("\"marca-base\""));
        assertTrue(js.contains("\"cor\":\"#ff6fd0\""));
    }
}
