package com.frontline.frontline_tech.config;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Supplier;

/** De qual igreja são os dados desta tarefa. Sem igreja definida, nenhuma consulta devolve nada. */
@Component
public class IgrejaAtual implements CurrentTenantIdentifierResolver<Long>, HibernatePropertiesCustomizer {

    private static final long NENHUMA = 0, TODAS = -1;
    private static final ThreadLocal<Long> ATUAL = ThreadLocal.withInitial(() -> NENHUMA);

    public interface Escopo extends AutoCloseable { @Override void close(); }

    /** Vale até fechar (use com try); ao fechar, volta ao que era. */
    public static Escopo abrir(Long igreja) {
        long antes = ATUAL.get();
        ATUAL.set(igreja == null ? NENHUMA : igreja);
        return () -> ATUAL.set(antes);
    }

    /** Roda a tarefa com os dados de uma igreja só. */
    public static <T> T em(Long igreja, Supplier<T> tarefa) {
        try (Escopo e = abrir(igreja)) { return tarefa.get(); }
    }

    /** Sem filtro: só para achar de quem é a ficha ou o link, antes de saber a igreja. */
    public static <T> T emTodas(Supplier<T> tarefa) { return em(TODAS, tarefa); }

    public static Long atual() { return ATUAL.get(); }

    /** Uma igreja só: nem "nenhuma" nem "todas". Só assim se grava. */
    public static boolean definida() { return ATUAL.get() > 0; }

    public static boolean alcanca(Long igreja) { return ATUAL.get() == TODAS || definida() && ATUAL.get().equals(igreja); }

    @Override public Long resolveCurrentTenantIdentifier() { return ATUAL.get(); }
    @Override public boolean validateExistingCurrentSessions() { return true; }
    @Override public boolean isRoot(Long igreja) { return igreja == TODAS; }
    @Override public void customize(Map<String, Object> hibernate) { hibernate.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this); }
}
