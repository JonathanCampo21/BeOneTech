package com.frontline.frontline_tech.config;

import com.frontline.frontline_tech.repository.IgrejaRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/** A primeira igreja recebe tudo o que já existia. Roda ao ligar, antes de o site atender; repetir não muda nada. */
@Component
public class IgrejaInicial {

    public static final long ID = 1;

    private final JdbcTemplate sql;

    // O repositório entra só para as tabelas já existirem quando esta classe rodar
    public IgrejaInicial(JdbcTemplate sql, IgrejaRepository igrejas) { this.sql = sql; }

    @PostConstruct
    public void preparar() {
        // "ignore": os dois endereços do site usam o mesmo banco e podem ligar juntos
        sql.update("insert ignore into igreja (id, nome, tipo) values (?, 'Atitude Petrópolis', 'REGIONAL')", ID);
        for (String tabela : List.of("membro", "escala", "louvor", "indisponibilidade")) {
            // Valor padrão: durante a troca de versão, a anterior ainda grava sem informar a igreja
            sql.execute("alter table " + tabela + " alter column igreja_id set default " + ID);
            sql.update("update " + tabela + " set igreja_id = ? where igreja_id is null or igreja_id = 0", ID);
        }
    }
}
