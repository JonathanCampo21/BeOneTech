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
        assertEquals(List.of("LOUVOR", "COMUNICAÇÃO", "TECNICA", "JOIN", "SALT"), ministerios("BASE"));
    }

    @Test
    void frontlineEhUniaoSemRepetir() {
        assertEquals(List.of("LOUVOR", "COMUNICAÇÃO", "SALT", "27+", "JOIN", "KIDS", "TECNICA"), ministerios("FRONTLINE"));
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
