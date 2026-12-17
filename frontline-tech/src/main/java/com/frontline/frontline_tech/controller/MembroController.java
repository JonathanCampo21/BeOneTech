package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.CatalogoUnidades;
import com.frontline.frontline_tech.config.LiderancaFrontline;
import com.frontline.frontline_tech.config.PermissaoFicha;
import com.frontline.frontline_tech.config.PermissaoFicha.Retrato;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.AparelhoRepository;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/membros")
@CrossOrigin(origins = "*")
public class MembroController {

    @Autowired
    private MembroRepository membroRepository;

    @Autowired
    private AparelhoRepository aparelhoRepository;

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
        List<String> areas = LiderancaFrontline.comPessoas(dept);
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

        String nomeFormatado = nome.trim();
        Optional<Membro> membroExistenteOpt = membroRepository.findAll().stream()
                .filter(m -> m.getNome() != null && m.getNome().trim().equalsIgnoreCase(nomeFormatado))
                .findFirst();

        return membroExistenteOpt.map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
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

        Optional<Membro> membroExistenteOpt = membroRepository.findAll().stream()
                .filter(m -> m.getNome() != null && m.getNome().trim().equalsIgnoreCase(nomeFormatado))
                .findFirst();

        Membro membro;
        String liderAntes = membroExistenteOpt.map(Membro::getLiderDe).orElse(null);
        Retrato antes = membroExistenteOpt.map(Retrato::de).orElse(null);
        if (membroExistenteOpt.isPresent()) {
            membro = membroExistenteOpt.get();
            if (novoMembro.getLiderDe() != null) {
                membro.setLiderDe(lideranca(novoMembro.getLiderDe()));
            }
            if (novoMembro.getGestorDe() != null) membro.setGestorDe(lideranca(novoMembro.getGestorDe()));
        } else {
            membro = novoMembro;
            membro.setId(null); // id no corpo sobrescreveria a ficha de outra pessoa
            membro.setNome(nomeFormatado);
            membro.setLiderDe(lideranca(membro.getLiderDe()));
            membro.setGestorDe(lideranca(membro.getGestorDe()));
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
        String recusa = PermissaoFicha.recusaMudar(autor, antes, Retrato.de(membro));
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
                    if (membroAtualizado.getNome() != null && !membroAtualizado.getNome().trim().isEmpty()) {
                        membro.setNome(membroAtualizado.getNome().trim());
                    }
                    if (membroAtualizado.getCargo() != null) membro.setCargo(membroAtualizado.getCargo());
                    if (membroAtualizado.getWhatsapp() != null) membro.setWhatsapp(membroAtualizado.getWhatsapp());
                    if (membroAtualizado.getFotoPerfil() != null) membro.setFotoPerfil(membroAtualizado.getFotoPerfil());
                    if (membroAtualizado.getLiderDe() != null) membro.setLiderDe(lideranca(membroAtualizado.getLiderDe()));
                    if (membroAtualizado.getGestorDe() != null) membro.setGestorDe(lideranca(membroAtualizado.getGestorDe()));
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
                        membro.setGestorDe(Membro.separar(membro.getGestorDe()).stream().filter(depts::contains)
                                .collect(Collectors.joining(", ")));
                    }

                    if (!dept.isEmpty() && membroAtualizado.getFuncaoInformada() != null) {
                        membro.definirFuncoes(dept, membroAtualizado.getFuncaoInformada());
                    }

                    LiderancaFrontline.sincronizar(membro, liderAntes);
                    // Recusada, a ficha alterada em memória não é salva
                    String recusa = PermissaoFicha.recusaMudar(autor, antes, Retrato.de(membro));
                    if (recusa != null) return recusar(recusa);
                    Membro salvo = membroRepository.save(membro);
                    if (!dept.isEmpty()) salvo.escoparFuncaoAo(List.of(dept));
                    return ResponseEntity.ok(salvo);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // 5. LIDERANÇA DO FRONTLINE: quem a recebe entra sozinho na lista do ministério em cada unidade.
    // funcoes = o que a pessoa faz em cada unidade (chave "BASE:LOUVOR"); chave não enviada fica como está.
    public record DadosLideranca(Long id, String nome, String whatsapp, Map<String, String> funcoes) {}

    @PostMapping("/lideranca-frontline")
    public ResponseEntity<?> salvarLiderancaFrontline(@RequestParam String area, @RequestBody DadosLideranca dados, Authentication quem) {
        String chave = CatalogoUnidades.normalizar(area);
        if (!LiderancaFrontline.existe(chave)) return ResponseEntity.badRequest().body("Área do Frontline desconhecida.");
        if (!ehChefia(quem)) return ResponseEntity.status(403).body("Só Pastor, Dev ou Admin pode mudar a liderança do Frontline.");

        Membro membro;
        if (dados.id() != null) {
            membro = membroRepository.findById(dados.id()).orElse(null);
            if (membro == null) return ResponseEntity.notFound().build();
        } else {
            if (dados.nome() == null || dados.nome().isBlank()) return ResponseEntity.badRequest().body("Escreva o nome.");
            String nome = dados.nome().trim();
            // Mesmo nome já cadastrado: usa a ficha que existe, como no cadastro de membros
            membro = membroRepository.findAll().stream()
                    .filter(m -> m.getNome() != null && m.getNome().trim().equalsIgnoreCase(nome)).findFirst().orElse(null);
            if (membro == null) {
                membro = new Membro();
                membro.setNome(nome);
                membro.setSenha(Membro.SENHA_PADRAO);
                membro.setWhatsapp(dados.whatsapp());
            }
        }

        String antes = membro.getLiderDe();
        List<String> lidera = new ArrayList<>(Membro.separar(antes));
        if (!lidera.contains(chave)) lidera.add(chave);
        membro.setLiderDe(String.join(", ", lidera));
        String cargo = membro.getCargo();
        if (cargo == null || cargo.isBlank() || cargo.equals("MEMBRO") || cargo.equals("CONVIDADO")) membro.setCargo("LIDER");
        LiderancaFrontline.sincronizar(membro, antes);
        if (dados.funcoes() != null) {
            for (String dept : LiderancaFrontline.ministeriosDe(chave))
                if (dados.funcoes().get(dept) != null) membro.definirFuncoes(dept, dados.funcoes().get(dept));
        }
        return ResponseEntity.ok(membroRepository.save(membro));
    }

    @DeleteMapping("/{id}/lideranca-frontline")
    public ResponseEntity<?> removerLiderancaFrontline(@PathVariable Long id, @RequestParam String area, Authentication quem) {
        String chave = CatalogoUnidades.normalizar(area);
        if (!ehChefia(quem)) return ResponseEntity.status(403).body("Só Pastor, Dev ou Admin pode mudar a liderança do Frontline.");
        Membro membro = membroRepository.findById(id).orElse(null);
        if (membro == null) return ResponseEntity.notFound().build();
        String antes = membro.getLiderDe();
        membro.setLiderDe(Membro.separar(antes).stream().filter(d -> !d.equals(chave)).collect(Collectors.joining(", ")));
        if (membro.getLiderDe().isEmpty() && "LIDER".equals(membro.getCargo())) membro.setCargo("MEMBRO");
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
