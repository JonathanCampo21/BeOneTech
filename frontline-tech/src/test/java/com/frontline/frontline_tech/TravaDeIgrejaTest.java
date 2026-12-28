package com.frontline.frontline_tech;

import com.frontline.frontline_tech.model.*;
import com.frontline.frontline_tech.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

import static com.frontline.frontline_tech.config.IgrejaAtual.em;
import static com.frontline.frontline_tech.config.IgrejaAtual.emTodas;
import static org.junit.jupiter.api.Assertions.*;

/** Duas igrejas no mesmo banco: uma nunca alcança o dado da outra, por nenhum caminho dos repositórios. */
@BancoDeTeste
class TravaDeIgrejaTest {

    @Autowired IgrejaRepository igrejas;
    @Autowired MembroRepository membros;
    @Autowired EscalaRepository escalas;
    @Autowired LouvorRepository louvores;
    @Autowired IndisponibilidadeRepository faltas;
    @Autowired JdbcTemplate sql;

    Long a, b, membroA, escalaA, louvorA, faltaA;

    @BeforeEach
    void duasIgrejas() {
        for (String t : List.of("membro_funcoes", "membro_departamentos", "membro", "escala", "louvor", "indisponibilidade")) sql.update("delete from " + t);
        a = igrejas.save(new Igreja("Igreja A", Igreja.Tipo.REGIONAL)).getId();
        b = igrejas.save(new Igreja("Igreja B", Igreja.Tipo.FILHA)).getId();
        membroA = em(a, () -> membros.save(membro("Ana Silva"))).getId();
        escalaA = em(a, () -> { Escala e = new Escala(); e.setTitulo("Culto A"); e.setData("2026-12-30"); e.setDepartamento("BEONE:LOUVOR"); e.garantirCodigoLink(); return escalas.save(e); }).getId();
        louvorA = em(a, () -> { Louvor l = new Louvor(); l.setTitulo("Louvor A"); return louvores.save(l); }).getId();
        faltaA = em(a, () -> { Indisponibilidade f = new Indisponibilidade(); f.setNomeMembro("Ana Silva"); f.setData("2026-12-30"); return faltas.save(f); }).getId();
    }

    static Membro membro(String nome) {
        Membro m = new Membro();
        m.setNome(nome);
        m.setCargo("MEMBRO");
        m.setDepartamentos(new java.util.ArrayList<>(List.of("BEONE:LOUVOR")));
        m.definirFuncoes("BEONE:LOUVOR", "Vocal");
        return m;
    }

    @Test
    void aPropriaIgrejaVeTudoOQueEDela() {
        assertAll(() -> assertTrue(em(a, () -> membros.findById(membroA)).isPresent()),
                () -> assertEquals(a, em(a, () -> membros.findById(membroA)).get().getIgrejaId()),
                () -> assertEquals(1, em(a, () -> escalas.findAll()).size()),
                () -> assertEquals(1, em(a, () -> faltas.findByData("2026-12-30")).size()),
                () -> assertTrue(em(a, () -> louvores.existsById(louvorA))));
    }

    @Test
    void outraIgrejaOuNenhumaNaoLeNada() {
        for (Long quem : new Long[]{b, null}) {
            Supplier<List<Object>> tudo = () -> {
                List<Object> r = new java.util.ArrayList<>();
                r.addAll(membros.findAll()); r.addAll(escalas.findAll()); r.addAll(louvores.findAll()); r.addAll(faltas.findAll());
                r.addAll(membros.findAllByOrderByNomeAsc()); r.addAll(membros.findByNomeContainingIgnoreCaseOrderByNomeAsc("ana"));
                r.addAll(membros.findByDepartamentosContainingOrderByNomeAsc("BEONE:LOUVOR")); r.addAll(membros.findAllById(List.of(membroA)));
                r.addAll(escalas.findByDepartamento("BEONE:LOUVOR")); r.addAll(escalas.findByData("2026-12-30"));
                r.addAll(faltas.findByData("2026-12-30")); r.addAll(faltas.findByNomeMembro("Ana Silva"));
                membros.findByNome("Ana Silva").ifPresent(r::add);
                return r;
            };
            assertEquals(List.of(), em(quem, tudo));
            assertAll("por id, igreja " + quem,
                    () -> assertTrue(em(quem, () -> membros.findById(membroA)).isEmpty(), "membro"),
                    () -> assertTrue(em(quem, () -> escalas.findById(escalaA)).isEmpty(), "escala"),
                    () -> assertTrue(em(quem, () -> louvores.findById(louvorA)).isEmpty(), "louvor"),
                    () -> assertTrue(em(quem, () -> faltas.findById(faltaA)).isEmpty(), "falta"),
                    () -> assertFalse(em(quem, () -> membros.existsById(membroA)), "existe"),
                    () -> assertEquals(0L, em(quem, () -> membros.count()), "conta"));
        }
    }

    @Test
    void outraIgrejaNaoMudaNemApaga() {
        Membro deA = em(a, () -> membros.findById(membroA)).get();
        List<Runnable> tentativas = List.of(
                () -> membros.registrarAcesso(membroA, LocalDateTime.now()),
                () -> escalas.marcarLembrete(escalaA, "2026-12-30"),
                () -> membros.deleteById(membroA), () -> louvores.deleteById(louvorA), () -> faltas.deleteById(faltaA),
                () -> membros.deleteAllById(List.of(membroA)), () -> membros.delete(deA), () -> escalas.deleteAll(),
                () -> { deA.setNome("Invadida"); membros.save(deA); });
        for (Runnable t : tentativas) try { em(b, () -> { t.run(); return null; }); } catch (RuntimeException recusado) { /* recusar também serve */ }
        assertAll(() -> assertEquals("Ana Silva", sql.queryForObject("select nome from membro where id=?", String.class, membroA)),
                () -> assertEquals(a, sql.queryForObject("select igreja_id from membro where id=?", Long.class, membroA)),
                () -> assertNull(sql.queryForObject("select ultima_atividade from membro where id=?", Object.class, membroA)),
                () -> assertNull(sql.queryForObject("select lembrete_de from escala where id=?", String.class, escalaA)),
                () -> assertEquals(1, sql.queryForObject("select count(*) from membro_departamentos where membro_id=?", Integer.class, membroA)),
                () -> assertEquals(1, sql.queryForObject("select count(*) from louvor", Integer.class)),
                () -> assertEquals(1, sql.queryForObject("select count(*) from indisponibilidade", Integer.class)));
    }

    @Test
    void semIgrejaNaoCriaRegistro() {
        assertThrows(RuntimeException.class, () -> membros.save(membro("Sem Igreja")));
        assertThrows(RuntimeException.class, () -> emTodas(() -> membros.save(membro("Sem Igreja"))));
        assertEquals(1, sql.queryForObject("select count(*) from membro", Integer.class));
    }

    @Test
    void emTodasAchaDeQualquerIgreja() {
        em(b, () -> membros.save(membro("Ana Silva")));
        assertEquals(2, emTodas(() -> membros.findAll()).size());
        assertEquals(1, emTodas(() -> membros.registrarAcesso(membroA, LocalDateTime.now())));
        assertEquals(1, em(b, () -> membros.findAll()).size());
    }
}
