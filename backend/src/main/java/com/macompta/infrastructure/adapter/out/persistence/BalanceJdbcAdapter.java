package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.BalanceReader;
import com.macompta.application.port.out.CritereLignes;
import com.macompta.domain.model.Balance;
import com.macompta.domain.model.LigneBalance;
import com.macompta.domain.model.NumeroCompte;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
class BalanceJdbcAdapter implements BalanceReader {

    private final JdbcClient jdbc;

    BalanceJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Balance calculer(UUID dossierId, CritereLignes critere) {
        Sql.Conditions c = EcritureJdbcAdapter.conditions(dossierId, critere);
        List<LigneBalance> lignes = jdbc.sql("""
                        select l.compte_numero, c.libelle, sum(l.debit) as debit, sum(l.credit) as credit
                        from ligne_ecriture l
                        join ecriture e on e.id = l.ecriture_id
                        join compte c on c.dossier_id = l.dossier_id and c.numero = l.compte_numero
                        """ + c.where() + " group by l.compte_numero, c.libelle order by l.compte_numero")
                .params(c.parametres())
                .query((rs, n) -> new LigneBalance(new NumeroCompte(rs.getString("compte_numero")), rs.getString("libelle"),
                        rs.getBigDecimal("debit"), rs.getBigDecimal("credit")))
                .list();
        return new Balance(lignes);
    }
}
