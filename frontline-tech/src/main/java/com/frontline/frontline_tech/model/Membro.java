package com.frontline.frontline_tech.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Lob;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.FetchType;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Transient;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Entity
public class Membro extends DaIgreja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    // Texto antigo com as funções de todos os ministérios misturadas. Só é lido pela MigracaoFuncoes.
    @JsonIgnore
    @Column(name = "funcao")
    private String funcaoLegada;

    // Funções da pessoa em cada ministério. Ex: {"LOUVOR": "Vocal, Violão", "SALT": "Conselheiro"}
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "membro_funcoes", joinColumns = @JoinColumn(name = "membro_id"))
    @MapKeyColumn(name = "departamento")
    @Column(name = "funcoes")
    @Fetch(FetchMode.SELECT) // evita JOIN com a lista de departamentos, que duplicaria os itens dela

    private Map<String, String> funcoesPorDepartamento = new HashMap<>();

    // Campo "funcao" da API: na entrada, as funções enviadas; na saída, as do ministério consultado.
    @Transient
    private String funcao;

    private String cargo;    // LIDER, PASTOR, MEMBRO
    private String whatsapp; // Número do Zap
    // Guarda só o hash BCrypt. A API aceita "senha" na entrada e nunca a devolve.
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String senha;

    // true enquanto a senha for a padrão ("123"): a pessoa ainda não tem acesso próprio
    @JsonIgnore
    private Boolean senhaProvisoria;

    public static final String SENHA_PADRAO = "123";
    private static final BCryptPasswordEncoder HASH = new BCryptPasswordEncoder();

    // ---> NOVO: MOCHILA DE LIDERANÇA (Diz de quais extensões ele é chefe)
    // Sem valor padrão: num PUT, null significa "não enviado" e preserva o que está salvo
    private String liderDe;

    // Unidades inteiras (BEONE, BASE). Líder da unidade: cuida de todos os ministérios dela, abaixo do Frontline.
    // Gestor: monta e muda as escalas e traz pessoas para os ministérios dela, sem marcar reunião. Só a chefia escolhe.
    private String liderDaUnidade;
    private String gestorDe;

    // Pastor que acompanha outras igrejas (Frontline Global). Só o Dev marca, no cadastro das igrejas; a ficha de membro não muda isto
    @JsonIgnore
    private Boolean veFilhas;

    // O pastor da sede delegou: marca eventos na Agenda global. Só muda por AgendaGlobalController
    @JsonIgnore
    private Boolean marcaAgenda;

    // =====================================
    // LISTA DE DEPARTAMENTOS DO MEMBRO
    // =====================================
    // Usamos EAGER para o Java sempre carregar os departamentos junto com o membro no login
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "membro_departamentos", joinColumns = @JoinColumn(name = "membro_id"))
    @Column(name = "departamento")
    private List<String> departamentos; // null num PUT = não enviado (não apaga os ministérios)

    // =====================================
    // CAMPO DO RADAR DE ACESSOS
    // =====================================
    private LocalDateTime ultimaAtividade;

    // Sobe a cada link novo do calendário pessoal (AgendaPessoal.chave); fica fora da API
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Integer versaoAgenda;

    public Integer getVersaoAgenda() { return versaoAgenda; }
    public void setVersaoAgenda(Integer versaoAgenda) { this.versaoAgenda = versaoAgenda; }

    // =====================================
    // CAMPO GIGANTE PARA A FOTO BASE64
    // =====================================
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String fotoPerfil;

    // --- Getters e Setters ---

    /** A ficha de quem fez a requisição (o token guarda o id). */
    public static Optional<Membro> logado(Authentication quem, Function<Long, Optional<Membro>> buscar) {
        String id = quem == null ? "" : String.valueOf(quem.getPrincipal());
        return id.matches("\\d+") ? buscar.apply(Long.parseLong(id)) : Optional.empty();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    // Sem ministério definido (visão geral), devolve todas as funções sem repetir.
    public String getFuncao() {
        if (funcao != null) return funcao;
        Set<String> todas = new LinkedHashSet<>();
        funcoesPorDepartamento.values().forEach(f -> todas.addAll(separar(f)));
        return String.join(", ", todas);
    }
    public void setFuncao(String funcao) { this.funcao = funcao; }

    // O valor que veio no corpo da requisição (null = não enviado), sem o cálculo do getFuncao().
    @JsonIgnore
    public String getFuncaoInformada() { return funcao; }

    // Restringe a resposta da API às funções de um ministério (não é salvo: o campo é @Transient).
    /** Mais de um ministério (área do Frontline): as funções somadas, sem repetir. */
    public void escoparFuncaoAo(List<String> departamentos) {
        this.funcao = departamentos.stream().flatMap(d -> separar(funcoesPorDepartamento.get(d)).stream())
                .distinct().collect(Collectors.joining(", "));
    }

    public String getFuncaoLegada() { return funcaoLegada; }
    public void setFuncaoLegada(String funcaoLegada) { this.funcaoLegada = funcaoLegada; }

    public Map<String, String> getFuncoesPorDepartamento() { return funcoesPorDepartamento; }
    public void setFuncoesPorDepartamento(Map<String, String> funcoesPorDepartamento) {
        this.funcoesPorDepartamento = funcoesPorDepartamento == null ? new HashMap<>() : funcoesPorDepartamento;
    }

    public void definirFuncoes(String departamento, String funcoes) {
        String limpo = String.join(", ", new LinkedHashSet<>(separar(funcoes)));
        if (limpo.isEmpty()) funcoesPorDepartamento.remove(departamento);
        else funcoesPorDepartamento.put(departamento, limpo);
    }

    public static List<String> separar(String funcoes) {
        if (funcoes == null) return List.of();
        return Arrays.stream(funcoes.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    public String getCargo() { return cargo; }
    public void setCargo(String cargo) { this.cargo = cargo; }

    public String getWhatsapp() { return whatsapp; }
    public void setWhatsapp(String whatsapp) { this.whatsapp = whatsapp; }

    public String getSenha() { return senha; }

    // Recebe a senha digitada e guarda o hash; vazio apaga a senha
    public void setSenha(String senhaDigitada) {
        if (senhaDigitada == null || senhaDigitada.isBlank()) {
            this.senha = null;
            this.senhaProvisoria = null;
            return;
        }
        this.senha = HASH.encode(senhaDigitada);
        this.senhaProvisoria = SENHA_PADRAO.equals(senhaDigitada);
    }

    public void copiarSenhaDe(Membro outro) {
        this.senha = outro.senha;
        this.senhaProvisoria = outro.senhaProvisoria;
    }

    public boolean confereSenha(String senhaDigitada) {
        return senha != null && senhaDigitada != null && HASH.matches(senhaDigitada, senha);
    }

    // Vai no JSON como "temAcesso": tem senha própria (não a padrão)
    public boolean isTemAcesso() {
        return senha != null && !Boolean.TRUE.equals(senhaProvisoria);
    }

    // Fichas antigas guardavam a senha em texto puro: troca pelo hash. Devolve true se mudou.
    public boolean migrarSenhaAntiga() {
        if (senha == null || senha.startsWith("$2")) return false;
        setSenha(senha);
        return true;
    }

    public String getFotoPerfil() { return fotoPerfil; }
    public void setFotoPerfil(String fotoPerfil) { this.fotoPerfil = fotoPerfil; }

    public LocalDateTime getUltimaAtividade() { return ultimaAtividade; }
    public void setUltimaAtividade(LocalDateTime ultimaAtividade) { this.ultimaAtividade = ultimaAtividade; }

    public List<String> getDepartamentos() { return departamentos; }
    public void setDepartamentos(List<String> departamentos) { this.departamentos = departamentos; }

    // --- Getters e Setters Liderança ---
    public String getLiderDe() { return liderDe; }
    public void setLiderDe(String liderDe) { this.liderDe = liderDe; }

    public String getLiderDaUnidade() { return liderDaUnidade; }
    public void setLiderDaUnidade(String liderDaUnidade) { this.liderDaUnidade = liderDaUnidade; }

    public String getGestorDe() { return gestorDe; }
    public void setGestorDe(String gestorDe) { this.gestorDe = gestorDe; }

    /** Vai no JSON para o menu; quem deixa de ser pastor deixa de ver. */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public boolean isFrontlineGlobal() { return Boolean.TRUE.equals(veFilhas) && "PASTOR".equalsIgnoreCase(cargo); }
    public void marcarVeFilhas(boolean ve) { this.veFilhas = ve; }

    // Nomes fora do padrão get/set de propósito: assim não entram nem saem no JSON da ficha
    public boolean marcaAgendaGlobal() { return Boolean.TRUE.equals(marcaAgenda); }
    public void delegarAgendaGlobal(boolean marca) { this.marcaAgenda = marca; }
}
