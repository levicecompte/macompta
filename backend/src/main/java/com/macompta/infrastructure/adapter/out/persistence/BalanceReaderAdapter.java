package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.BalanceReader;
import com.macompta.domain.model.Balance;
import com.macompta.domain.model.LigneBalance;
import com.macompta.domain.model.NumeroCompte;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Repository
class BalanceReaderAdapter implements BalanceReader {

    private static final String BALANCE = """
            select l.compteNumero, c.libelle, sum(l.debit), sum(l.credit)
            from LigneEcritureJpaEntity l
            join CompteJpaEntity c on c.numero = l.compteNumero
            group by l.compteNumero, c.libelle
            order by l.compteNumero
            """;

    private final EntityManager entityManager;

    BalanceReaderAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(readOnly = true)
    public Balance calculer() {
        List<LigneBalance> lignes = entityManager.createQuery(BALANCE, Tuple.class).getResultList().stream()
                .map(t -> new LigneBalance(
                        new NumeroCompte(t.get(0, String.class)),
                        t.get(1, String.class),
                        t.get(2, BigDecimal.class),
                        t.get(3, BigDecimal.class)))
                .toList();
        return new Balance(lignes);
    }
}
