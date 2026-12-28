package com.frontline.frontline_tech.repository;

import com.frontline.frontline_tech.model.Igreja;
import com.frontline.frontline_tech.model.Membro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import java.util.List;
import java.util.Optional;

@Repository
public interface MembroRepository extends JpaRepository<Membro, Long> {
    
    /** Só a hora do acesso: salvar a ficha inteira a cada clique desfaria uma mudança feita por outra pessoa no mesmo instante. 0 = ficha não existe. */
    @Transactional
    @Modifying
    @Query("update Membro m set m.ultimaAtividade = :agora where m.id = :id")
    int registrarAcesso(Long id, LocalDateTime agora);

    /** De qual igreja é a ficha; vazio = ficha não existe ou a igreja está desativada. */
    @Query("select i from Igreja i, Membro m where m.id = :id and i.id = m.igrejaId and (i.ativa is null or i.ativa = true)")
    Optional<Igreja> igrejaDe(Long id);

    /** [igreja, quantas pessoas]. O Dev mantém o sistema, não é membro. */
    @Query("select m.igrejaId, count(m) from Membro m where coalesce(upper(m.cargo), '') <> 'DEV' group by m.igrejaId")
    List<Object[]> pessoasPorIgreja();

    /** [igreja, id, nome, acompanha as filhas?] */
    @Query("select m.igrejaId, m.id, m.nome, m.veFilhas from Membro m where upper(m.cargo) = 'PASTOR' order by m.nome")
    List<Object[]> pastoresPorIgreja();

    /** [id, nome, cargo, o que lidera]: o que outra igreja pode saber de alguém; contato e foto ficam de fora. */
    @Query("select m.id, m.nome, coalesce(upper(m.cargo), 'MEMBRO'), m.liderDe from Membro m")
    List<Object[]> nomesECargos();

    /** [id da pessoa, área]: uma linha por ministério em que ela está. */
    @Query("select m.id, d from Membro m join m.departamentos d where coalesce(upper(m.cargo), '') <> 'DEV'")
    List<Object[]> areasDasPessoas();

    // O método antigo que o sistema já usava (NÃO PODEMOS APAGAR)
    Optional<Membro> findByNome(String nome);

    // Os métodos para listar em ordem alfabética
    List<Membro> findAllByOrderByNomeAsc();

    // O método para pesquisar e ordenar
    List<Membro> findByNomeContainingIgnoreCaseOrderByNomeAsc(String nome);

    // ---> NOVO: Busca apenas os membros que tenham o departamento especificado na lista deles!
    List<Membro> findByDepartamentosContainingOrderByNomeAsc(String departamento);
}
