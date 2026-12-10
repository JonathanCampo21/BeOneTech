package com.frontline.frontline_tech.controller;

import com.frontline.frontline_tech.config.CatalogoUnidades;
import com.frontline.frontline_tech.model.Membro;
import com.frontline.frontline_tech.repository.MembroRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/membros")
@CrossOrigin(origins = "*")
public class MembroController {

    @Autowired
    private MembroRepository membroRepository;

    // 1. LISTAR: só quem está vinculado ao ministério, e só com as funções DESTE ministério.
    // Sem ministério (visão geral do pastor / gestão de usuários), traz todos com todas as funções.
    @GetMapping
    public List<Membro> listarMembros(@RequestParam(required = false) String departamento) {
        List<Membro> todosOsMembros = membroRepository.findAllByOrderByNomeAsc();

        if (departamento == null || departamento.trim().isEmpty()) {
            return todosOsMembros;
        }
        String dept = CatalogoUnidades.normalizar(departamento);
        List<Membro> doMinisterio = todosOsMembros.stream()
                .filter(m -> m.getDepartamentos() != null && m.getDepartamentos().contains(dept))
                .toList();
        doMinisterio.forEach(m -> m.escoparFuncaoAo(dept));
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
    public ResponseEntity<Membro> adicionarMembro(@RequestBody Membro novoMembro, @RequestParam(required = false) String departamentoAtual) {
        if (novoMembro.getNome() == null || novoMembro.getNome().trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        String nomeFormatado = novoMembro.getNome().trim();
        String dept = CatalogoUnidades.normalizar(departamentoAtual);

        Optional<Membro> membroExistenteOpt = membroRepository.findAll().stream()
                .filter(m -> m.getNome() != null && m.getNome().trim().equalsIgnoreCase(nomeFormatado))
                .findFirst();

        Membro membro;
        if (membroExistenteOpt.isPresent()) {
            membro = membroExistenteOpt.get();
            if (novoMembro.getLiderDe() != null) {
                membro.setLiderDe(lideranca(novoMembro.getLiderDe()));
            }
        } else {
            membro = novoMembro;
            membro.setNome(nomeFormatado);
            membro.setLiderDe(lideranca(membro.getLiderDe()));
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

        Membro salvo = membroRepository.save(membro);
        if (!dept.isEmpty()) salvo.escoparFuncaoAo(dept);
        return ResponseEntity.ok(salvo);
    }

    @DeleteMapping("/{id}")
    public void excluirMembro(@PathVariable Long id) {
        membroRepository.deleteById(id);
    }

    // 4. PUT: altera só os campos enviados. "funcao" exige ?departamento= e vale só para esse ministério.
    @PutMapping("/{id}")
    public ResponseEntity<Membro> atualizarMembro(@PathVariable Long id, @RequestBody Membro membroAtualizado,
                                                  @RequestParam(required = false) String departamento) {
        String dept = CatalogoUnidades.normalizar(departamento);
        return membroRepository.findById(id)
                .map(membro -> {
                    if (membroAtualizado.getNome() != null && !membroAtualizado.getNome().trim().isEmpty()) {
                        membro.setNome(membroAtualizado.getNome().trim());
                    }
                    if (membroAtualizado.getCargo() != null) membro.setCargo(membroAtualizado.getCargo());
                    if (membroAtualizado.getWhatsapp() != null) membro.setWhatsapp(membroAtualizado.getWhatsapp());
                    if (membroAtualizado.getFotoPerfil() != null) membro.setFotoPerfil(membroAtualizado.getFotoPerfil());
                    if (membroAtualizado.getLiderDe() != null) membro.setLiderDe(lideranca(membroAtualizado.getLiderDe()));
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

                    Membro salvo = membroRepository.save(membro);
                    if (!dept.isEmpty()) salvo.escoparFuncaoAo(dept);
                    return ResponseEntity.ok(salvo);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    /** Liderança com chaves de unidade (página antiga pode mandar "LOUVOR"). A do Frontline não depende de ser membro. */
    private static String lideranca(String texto) {
        return texto == null ? null : Membro.separar(texto).stream().map(CatalogoUnidades::normalizar)
                .distinct().collect(Collectors.joining(", "));
    }
}
