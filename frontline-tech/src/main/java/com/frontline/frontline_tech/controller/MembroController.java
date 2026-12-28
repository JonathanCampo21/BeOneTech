package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.AreasLigadas;
import com.frontline.frontline_tech.config.CatalogoUnidades;
import com.frontline.frontline_tech.config.LiderancaFrontline;
import com.frontline.frontline_tech.config.PermissaoFicha;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.AparelhoRepository;
import com.frontline.frontline_tech.repository.EscalaRepository;
import com.frontline.frontline_tech.repository.IndisponibilidadeRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/membros")
@CrossOrigin(origins = "*")
public class MembroController {

    @Autowired
    private MembroRepository membroRepository;

    @Autowired
    private AparelhoRepository aparelhoRepository;
    @Autowired
    private EscalaRepository escalaRepository;
    @Autowired
    private IndisponibilidadeRepository indisponibilidadeRepository;
    @Autowired
    private AreasLigadas areasLigadas;

    // 1. LISTAR: só quem está vinculado ao ministério, e só com as funções DESTE ministério.
    // Sem ministério (visão geral do pastor / gestão de usuários), traz todos com todas as funções.
    // O Dev é quem mantém o sistema, não um membro: não entra em lista nenhuma. Só ele, na gestão de acessos, vê contas de Dev.
    @GetMapping
    public List<Membro> listar(@RequestParam(required = false) String departamento,
                               @RequestParam(defaultValue = "false") boolean comDev, Authentication quem) {
        boolean verDev = comDev && Membro.logado(quem, membroRepository::findById).map(m -> "DEV".equals(cargoDe(m))).orElse(false);
        return listarMembros(departamento).stream().filter(m -> verDev || !"DEV".equals(cargoDe(m))).toList();
    }

    private static String cargoDe(Membro m) {
        return String.valueOf(m.getCargo()).trim().toUpperCase(java.util.Locale.ROOT);
    }

    public List<Membro> listarMembros(String departamento) {
        List<Membro> todosOsMembros = membroRepository.findAllByOrderByNomeAsc();

        if (departamento == null || departamento.trim().isEmpty()) {
            return todosOsMembros;
        }
        String dept = CatalogoUnidades.normalizar(departamento);
        List<String> areas = LiderancaFrontline.comPessoas(dept).stream().filter(areasLigadas.daqui()).toList();
        List<Membro> doMinisterio = todosOsMembros.stream()
                .filter(m -> m.getDepartamentos() != null && areas.stream().anyMatch(m.getDepartamentos()::contains))
                .toList();
        doMinisterio.forEach(m -> m.escoparFuncaoAo(areas));
        return doMinisterio;
    }

    // 2. SCANNER / BUSCA POR NOME: Usado pelo front-end para verificar duplicidade global
    @GetMapping("/buscar-por-nome")
    public ResponseEntity<Membro> buscarPorNome(@RequestParam String nome) {
        if (nome == null || nome.trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        return porNome(nome).map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** A ficha com esse nome. O login não diferencia acentos nem maiúsculas, então aqui também não; havendo duas, vale a idêntica. */
    private Optional<Membro> porNome(String nome) {
        String limpo = AuthController.normalizar(nome);
        List<Membro> iguais = membroRepository.findAll().stream().filter(m -> AuthController.normalizar(m.getNome()).equals(limpo)).toList();
        return iguais.stream().filter(m -> m.getNome().trim().equalsIgnoreCase(nome.trim())).findFirst().or(() -> iguais.stream().findFirst());
    }

    // 3. POST: cria a ficha ou vincula uma ficha existente ao ministério atual.
    // As funções enviadas valem só para o ministério atual.
    @PostMapping
    public ResponseEntity<?> adicionarMembro(@RequestBody Membro novoMembro, @RequestParam(required = false) String departamentoAtual, Authentication quem) {
        Retrato autor = autor(quem);
        if (autor == null) return ResponseEntity.status(403).build();
        if (novoMembro.getNome() == null || novoMembro.getNome().trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        String nomeFormatado = novoMembro.getNome().trim();
        String dept = CatalogoUnidades.normalizar(departamentoAtual);

        Optional<Membro> membroExistenteOpt = porNome(nomeFormatado);

        Membro membro;
        String liderAntes = membroExistenteOpt.map(Membro::getLiderDe).orElse(null);
        Retrato antes = membroExistenteOpt.map(Retrato::de).orElse(null);
        if (membroExistenteOpt.isPresent()) {
            membro = membroExistenteOpt.get();
            if (novoMembro.getLiderDe() != null) {
                membro.setLiderDe(lideranca(novoMembro.getLiderDe()));
            }
            if (novoMembro.getGestorDe() != null) membro.setGestorDe(unidades(novoMembro.getGestorDe()));
            if (novoMembro.getLiderDaUnidade() != null) membro.setLiderDaUnidade(unidades(novoMembro.getLiderDaUnidade()));
        } else {
            membro = novoMembro;
            membro.setId(null); // id no corpo sobrescreveria a ficha de outra pessoa
            membro.setNome(nomeFormatado);
            membro.setLiderDe(lideranca(membro.getLiderDe()));
            membro.setGestorDe(unidades(membro.getGestorDe()));
            membro.setLiderDaUnidade(unidades(membro.getLiderDaUnidade()));
            membro.setDepartamentos(new ArrayList<>());
            membro.setFuncoesPorDepartamento(null);
            if (membro.getSenha() == null || membro.getSenha().isEmpty()) {
                membro.setSenha(Membro.SENHA_PADRAO);
            }
            if (membro.getCargo() == null || membro.getCargo().isEmpty()) {
                membro.setCargo("MEMBRO");
            }
        }

        if (membro.getDepartamentos() == null) {
            membro.setDepartamentos(new ArrayList<>());
        }
        if (!dept.isEmpty()) {
            if (!membro.getDepartamentos().contains(dept)) {
                membro.getDepartamentos().add(dept);
            }
            if (novoMembro.getFuncaoInformada() != null) {
                membro.definirFuncoes(dept, novoMembro.getFuncaoInformada());
            }
        }

        LiderancaFrontline.sincronizar(membro, liderAntes);
        String recusa = recusaMudar(autor, antes, Retrato.de(membro));
        if (recusa != null) return recusar(recusa);
        Membro salvo = membroRepository.save(membro);
        if (!dept.isEmpty()) salvo.escoparFuncaoAo(List.of(dept));
        return ResponseEntity.ok(salvo);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> excluirMembro(@PathVariable Long id, Authentication quem) {
        Retrato autor = autor(quem);
        if (autor == null) return ResponseEntity.status(403).build();
        Membro membro = membroRepository.findById(id).orElse(null);
        if (membro == null) return ResponseEntity.notFound().build();
        String recusa = PermissaoFicha.recusaExcluir(autor, Retrato.de(membro));
        if (recusa != null) return recusar(recusa);
        membroRepository.deleteById(id);
        aparelhoRepository.deleteByMembroId(id);
        return ResponseEntity.ok().build();
    }

    private Retrato autor(Authentication quem) {
        return Membro.logado(quem, membroRepository::findById).map(Retrato::de).orElse(null);
    }

    /** Além do que cada um pode: área desligada na igreja não recebe ninguém novo. Quem já estava lá fica guardado. */
    private String recusaMudar(Retrato autor, Retrato antes, Retrato depois) {
        String recusa = PermissaoFicha.recusaMudar(autor, antes, depois);
        if (recusa != null) return recusa;
        Retrato a = antes == null ? Retrato.de(new Membro()) : antes;
        // Quem lidera pelo Frontline entra sozinho nas duas unidades: não foi um pedido para a que está desligada
        Set<String> peloFrontline = depois.lidera().stream().filter(LiderancaFrontline::existe)
                .flatMap(x -> LiderancaFrontline.ministeriosDe(x).stream()).collect(Collectors.toSet());
        boolean podem = Stream.of(
                depois.depts().stream().filter(x -> !a.depts().contains(x) && !peloFrontline.contains(x)),
                depois.lidera().stream().filter(x -> !a.lidera().contains(x)),
                depois.gere().stream().filter(x -> !a.gere().contains(x)),
                depois.lideraUnidade().stream().filter(x -> !a.lideraUnidade().contains(x))).flatMap(x -> x).allMatch(areasLigadas.daqui());
        return podem ? null : AreasLigadas.RECUSA;
    }

    // 409 e não 403: no site, 403 quer dizer login vencido e derruba a sessão
    private static ResponseEntity<?> recusar(String motivo) {
        return ResponseEntity.status(409).body(motivo);
    }

    // 4. PUT: altera só os campos enviados. "funcao" exige ?departamento= e vale só para esse ministério.
    @PutMapping("/{id}")
    public ResponseEntity<?> atualizarMembro(@PathVariable Long id, @RequestBody Membro membroAtualizado,
                                             @RequestParam(required = false) String departamento, Authentication quem) {
        Retrato autor = autor(quem);
        if (autor == null) return ResponseEntity.status(403).build();
        String dept = CatalogoUnidades.normalizar(departamento);
        return membroRepository.findById(id)
                .<ResponseEntity<?>>map(membro -> {
                    Retrato antes = Retrato.de(membro);
                    String liderAntes = membro.getLiderDe();
                    boolean trocaNome = membroAtualizado.getNome() != null && !membroAtualizado.getNome().isBlank()
                            && !membroAtualizado.getNome().trim().equals(membro.getNome());
                    // Só ao trocar o nome: a lista de fichas é lida uma vez, com os nomes de antes
                    List<String> outros = !trocaNome ? List.of() : membroRepository.findAll().stream()
                            .filter(m -> !id.equals(m.getId())).map(m -> AuthController.normalizar(m.getNome())).toList();
                    String nomeNovo = AuthController.normalizar(membroAtualizado.getNome());
                    if (trocaNome && !nomeNovo.equals(AuthController.normalizar(antes.nome())) && outros.contains(nomeNovo))
                        return recusar("Já existe alguém com este nome. Use também o sobrenome.");
                    if (membroAtualizado.getNome() != null && !membroAtualizado.getNome().trim().isEmpty()) {
                        membro.setNome(membroAtualizado.getNome().trim());
                    }
                    if (membroAtualizado.getCargo() != null) membro.setCargo(membroAtualizado.getCargo());
                    if (membroAtualizado.getWhatsapp() != null) membro.setWhatsapp(membroAtualizado.getWhatsapp());
                    if (membroAtualizado.getFotoPerfil() != null) membro.setFotoPerfil(membroAtualizado.getFotoPerfil());
                    if (membroAtualizado.getLiderDe() != null) membro.setLiderDe(lideranca(membroAtualizado.getLiderDe()));
                    if (membroAtualizado.getGestorDe() != null) membro.setGestorDe(unidades(membroAtualizado.getGestorDe()));
                    if (membroAtualizado.getLiderDaUnidade() != null) membro.setLiderDaUnidade(unidades(membroAtualizado.getLiderDaUnidade()));
                    // Senha recebida já chega com hash (o Jackson usa setSenha): só copia
                    if (membroAtualizado.getSenha() != null) membro.copiarSenhaDe(membroAtualizado);

                    if (membroAtualizado.getDepartamentos() != null) {
                        List<String> depts = new ArrayList<>(membroAtualizado.getDepartamentos().stream()
                                .map(CatalogoUnidades::normalizar).filter(d -> !d.isEmpty()).distinct().toList());
                        membro.setDepartamentos(depts);
                        // Saiu de um ministério: some a função e a liderança dele lá
                        membro.getFuncoesPorDepartamento().keySet().retainAll(depts);
                        membro.setLiderDe(Membro.separar(membro.getLiderDe()).stream()
                                .filter(d -> depts.contains(d) || d.startsWith("FRONTLINE:"))
                                .collect(Collectors.joining(", ")));
                    }

                    if (!dept.isEmpty() && membroAtualizado.getFuncaoInformada() != null) {
                        membro.definirFuncoes(dept, membroAtualizado.getFuncaoInformada());
                    }

                    LiderancaFrontline.sincronizar(membro, liderAntes);
                    // Recusada, a ficha alterada em memória não é salva
                    String recusa = recusaMudar(autor, antes, Retrato.de(membro));
                    if (recusa != null) return recusar(recusa);
                    Membro salvo = membroRepository.save(membro);
                    // Escalas e faltas guardam o nome. Com outra ficha de mesmo nome não dá para saber de quem são: ficam como estão
                    if (trocaNome && !outros.contains(AuthController.normalizar(antes.nome()))) {
                        escalaRepository.saveAll(escalaRepository.findAll().stream()
                                .filter(e -> TrocaDeNome.naEscala(e, antes.nome(), salvo.getNome())).toList());
                        indisponibilidadeRepository.saveAll(indisponibilidadeRepository.findAll().stream()
                                .filter(f -> AuthController.normalizar(f.getNomeMembro()).equals(AuthController.normalizar(antes.nome())))
                                .peek(f -> f.setNomeMembro(salvo.getNome())).toList());
                    }
                    if (!dept.isEmpty()) salvo.escoparFuncaoAo(List.of(dept));
                    return ResponseEntity.ok(salvo);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // 5. LIDERANÇA ESCOLHIDA NO FRONTLINE: area "FRONTLINE:LOUVOR" lidera nas duas unidades; "BEONE:LOUVOR" ou
    // "BASE:LOUVOR", só naquela unidade. Quem a recebe entra sozinho na lista do ministério onde lidera.
    // funcoes = o que a pessoa faz em cada unidade (chave "BASE:LOUVOR"); chave não enviada fica como está.
    public record DadosLideranca(Long id, String nome, String whatsapp, Map<String, String> funcoes) {}

    @PostMapping("/lideranca-frontline")
    public ResponseEntity<?> salvarLiderancaFrontline(@RequestParam String area, @RequestBody DadosLideranca dados, Authentication quem) {
        String chave = CatalogoUnidades.normalizar(area);
        if (!LiderancaFrontline.escolhidaNoFrontline(chave)) return ResponseEntity.badRequest().body("Área do Frontline desconhecida.");
        if (!ehChefia(quem)) return ResponseEntity.status(403).body("Só Pastor, Dev ou Admin pode mudar a liderança do Frontline.");
        if (!areasLigadas.daqui().test(chave)) return recusar(AreasLigadas.RECUSA);

        ResponseEntity<?> erro = erroNaFicha(dados);
        if (erro != null) return erro;
        Membro membro = fichaDe(dados);

        String antes = membro.getLiderDe();
        List<String> lidera = new ArrayList<>(Membro.separar(antes));
        if (!lidera.contains(chave)) lidera.add(chave);
        membro.setLiderDe(String.join(", ", lidera));
        String cargo = membro.getCargo();
        if (cargo == null || cargo.isBlank() || cargo.equals("MEMBRO") || cargo.equals("CONVIDADO")) membro.setCargo("LIDER");
        LiderancaFrontline.sincronizar(membro, antes);
        if (!LiderancaFrontline.existe(chave)) { // líder do ministério numa unidade: entra na lista dela
            if (membro.getDepartamentos() == null) membro.setDepartamentos(new ArrayList<>());
            if (!membro.getDepartamentos().contains(chave)) membro.getDepartamentos().add(chave);
        }
        if (dados.funcoes() != null) {
            for (String dept : LiderancaFrontline.comPessoas(chave))
                if (dados.funcoes().get(dept) != null) membro.definirFuncoes(dept, dados.funcoes().get(dept));
        }
        return ResponseEntity.ok(membroRepository.save(membro));
    }

    /** null se os dados apontam uma ficha que existe ou um nome para criar; senão, a resposta de erro. */
    private ResponseEntity<?> erroNaFicha(DadosLideranca dados) {
        if (dados.id() != null) return membroRepository.findById(dados.id()).isPresent() ? null : ResponseEntity.notFound().build();
        return dados.nome() == null || dados.nome().isBlank() ? ResponseEntity.badRequest().body("Escreva o nome.") : null;
    }

    /** A ficha escolhida, a de mesmo nome (como no cadastro de membros) ou uma nova, ainda sem acesso. */
    private Membro fichaDe(DadosLideranca dados) {
        if (dados.id() != null) return membroRepository.findById(dados.id()).orElseThrow();
        String nome = dados.nome().trim();
        return porNome(nome).orElseGet(() -> {
                    Membro novo = new Membro();
                    novo.setNome(nome);
                    novo.setSenha(Membro.SENHA_PADRAO);
                    novo.setWhatsapp(dados.whatsapp());
                    return novo;
                });
    }

    // 6. LÍDER E GESTOR DO BE ONE E DA BASE: a unidade inteira, escolhidos pela chefia na tela do Frontline.
    // Na mesma unidade a pessoa é um ou outro; não entra em lista de ministério nenhuma por isso.
    @PostMapping("/lideranca-unidade")
    public ResponseEntity<?> salvarLiderancaUnidade(@RequestParam String unidade, @RequestParam String papel,
                                                    @RequestBody DadosLideranca dados, Authentication quem) {
        String u = unidades(unidade);
        if (u.isEmpty() || u.contains(",") || !Set.of("LIDER", "GESTOR").contains(papel)) return ResponseEntity.badRequest().body("Escolha Be One ou Base, e Líder ou Gestor.");
        if (!ehChefia(quem)) return ResponseEntity.status(403).body("Só Pastor, Dev ou Admin pode escolher o Líder e o Gestor da unidade.");
        if (!areasLigadas.daqui().test(u)) return recusar(AreasLigadas.RECUSA);
        ResponseEntity<?> erro = erroNaFicha(dados);
        if (erro != null) return erro;
        Membro membro = fichaDe(dados);
        boolean lider = papel.equals("LIDER");
        membro.setLiderDaUnidade(com(membro.getLiderDaUnidade(), u, lider));
        membro.setGestorDe(com(membro.getGestorDe(), u, !lider));
        String cargo = membro.getCargo();
        if (cargo == null || cargo.isBlank() || cargo.equals("CONVIDADO")) membro.setCargo("MEMBRO");
        if (lider && "MEMBRO".equals(membro.getCargo())) membro.setCargo("LIDER");
        semLiderancaViraMembro(membro);
        return ResponseEntity.ok(membroRepository.save(membro));
    }

    @DeleteMapping("/{id}/lideranca-unidade")
    public ResponseEntity<?> removerLiderancaUnidade(@PathVariable Long id, @RequestParam String unidade, Authentication quem) {
        String u = unidades(unidade);
        if (!ehChefia(quem)) return ResponseEntity.status(403).body("Só Pastor, Dev ou Admin pode escolher o Líder e o Gestor da unidade.");
        Membro membro = membroRepository.findById(id).orElse(null);
        if (membro == null) return ResponseEntity.notFound().build();
        membro.setLiderDaUnidade(com(membro.getLiderDaUnidade(), u, false));
        membro.setGestorDe(com(membro.getGestorDe(), u, false));
        semLiderancaViraMembro(membro);
        return ResponseEntity.ok(membroRepository.save(membro));
    }

    /** A lista de unidades com (ou sem) esta. */
    private static String com(String lista, String unidade, boolean incluir) {
        List<String> us = new ArrayList<>(Membro.separar(lista).stream().filter(x -> !x.equals(unidade)).toList());
        if (incluir) us.add(unidade);
        return String.join(", ", us);
    }

    private static void semLiderancaViraMembro(Membro m) {
        if ("LIDER".equals(m.getCargo()) && Membro.separar(m.getLiderDe()).isEmpty() && Membro.separar(m.getLiderDaUnidade()).isEmpty())
            m.setCargo("MEMBRO");
    }

    /** Só BEONE e BASE, sem repetir: o Frontline não tem Líder nem Gestor de unidade. */
    private static String unidades(String texto) {
        return texto == null ? null : Membro.separar(texto).stream().map(x -> x.toUpperCase(Locale.ROOT))
                .filter(x -> x.equals("BEONE") || x.equals("BASE")).distinct().collect(Collectors.joining(", "));
    }

    @DeleteMapping("/{id}/lideranca-frontline")
    public ResponseEntity<?> removerLiderancaFrontline(@PathVariable Long id, @RequestParam String area, Authentication quem) {
        String chave = CatalogoUnidades.normalizar(area);
        if (!ehChefia(quem)) return ResponseEntity.status(403).body("Só Pastor, Dev ou Admin pode mudar a liderança do Frontline.");
        Membro membro = membroRepository.findById(id).orElse(null);
        if (membro == null) return ResponseEntity.notFound().build();
        String antes = membro.getLiderDe();
        membro.setLiderDe(Membro.separar(antes).stream().filter(d -> !d.equals(chave)).collect(Collectors.joining(", ")));
        semLiderancaViraMembro(membro);
        LiderancaFrontline.sincronizar(membro, antes);
        return ResponseEntity.ok(membroRepository.save(membro));
    }

    private boolean ehChefia(Authentication quem) {
        Retrato autor = autor(quem);
        return autor != null && autor.chefia();
    }

    /** Liderança com chaves de unidade (página antiga pode mandar "LOUVOR"). A do Frontline não depende de ser membro. */
    private static String lideranca(String texto) {
        return texto == null ? null : Membro.separar(texto).stream().map(CatalogoUnidades::normalizar)
                .distinct().collect(Collectors.joining(", "));
    }
}
