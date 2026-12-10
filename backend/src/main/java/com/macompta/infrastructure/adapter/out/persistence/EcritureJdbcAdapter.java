package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.CritereLignes;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.domain.model.Ecriture;
import com.macompta.domain.model.LigneComptable;
import com.macompta.domain.model.LigneEcriture;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.StatutEcriture;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
class EcritureJdbcAdapter implements EcritureRepository {

    private static final String SELECTION_LIGNES = """
            select e.id as ecriture_id, l.id as ligne_id, e.numero_mouvement, e.journal, e.date_ecriture, e.piece,
                   e.libelle as libelle_ecriture, e.statut, l.compte_numero, c.libelle as libelle_compte, l.libelle,
                   l.debit, l.credit, l.echeance, l.mode_paiement, l.reference, l.analytique, l.quantite, l.lettrage,
                   l.pointage, cast(e.valide_le as date) as valide_le
            from ligne_ecriture l
            join ecriture e on e.id = l.ecriture_id
            join compte c on c.dossier_id = l.dossier_id and c.numero = l.compte_numero
            """;

    private final JdbcClient jdbc;

    EcritureJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Ecriture enregistrer(UUID dossierId, Ecriture ecriture) {
        Ecriture aEnregistrer = ecriture;
        if (ecriture.statut() == StatutEcriture.VALIDEE && ecriture.numeroMouvement() == null) {
            long numero = reserverMouvements(dossierId, 1);
            aEnregistrer = new Ecriture(ecriture.id(), numero, ecriture.journal(), ecriture.date(), ecriture.piece(),
                    ecriture.libelle(), StatutEcriture.VALIDEE, ecriture.lignes(), ecriture.origine());
        }
        jdbc.sql("""
                        insert into ecriture (id, dossier_id, date_ecriture, journal, libelle, numero_mouvement, piece,
                            statut, origine_id, valide_le)
                        values (:id, :d, :date, :journal, :libelle, :numero, :piece, :statut, :origine,
                            case when :statut = 'VALIDEE' then now() end)
                        """)
                .param("id", aEnregistrer.id()).param("d", dossierId).param("date", aEnregistrer.date())
                .param("journal", aEnregistrer.journal()).param("libelle", aEnregistrer.libelle())
                .param("numero", aEnregistrer.numeroMouvement()).param("piece", aEnregistrer.piece())
                .param("statut", aEnregistrer.statut().name()).param("origine", aEnregistrer.origine())
                .update();
        insererLignes(dossierId, aEnregistrer);
        return aEnregistrer;
    }

    @Override
    public Ecriture remplacer(UUID dossierId, Ecriture ecriture) {
        jdbc.sql("""
                        update ecriture set date_ecriture = :date, journal = :journal, libelle = :libelle, piece = :piece,
                            statut = :statut, numero_mouvement = null, valide_le = null
                        where dossier_id = :d and id = :id and statut <> 'VALIDEE'
                        """)
                .param("date", ecriture.date()).param("journal", ecriture.journal()).param("libelle", ecriture.libelle())
                .param("piece", ecriture.piece()).param("statut", ecriture.statut().name())
                .param("d", dossierId).param("id", ecriture.id())
                .update();
        jdbc.sql("delete from ligne_ecriture where ecriture_id = :id").param("id", ecriture.id()).update();
        insererLignes(dossierId, ecriture);
        return ecriture;
    }

    private void insererLignes(UUID dossierId, Ecriture ecriture) {
        List<LigneEcriture> lignes = ecriture.lignes();
        for (int rang = 0; rang < lignes.size(); rang++) {
            LigneEcriture l = lignes.get(rang);
            Map<String, Object> p = new HashMap<>();
            p.put("id", l.id());
            p.put("ecriture", ecriture.id());
            p.put("d", dossierId);
            p.put("rang", rang);
            p.put("compte", l.compte().valeur());
            p.put("libelle", l.libelle());
            p.put("debit", l.debit());
            p.put("credit", l.credit());
            p.put("echeance", l.echeance());
            p.put("mode", l.modePaiement());
            p.put("reference", l.reference());
            p.put("analytique", l.analytique());
            p.put("quantite", l.quantite());
            p.put("lettrage", l.lettrage());
            p.put("pointage", l.pointage());
            jdbc.sql("""
                            insert into ligne_ecriture (id, ecriture_id, dossier_id, rang, compte_numero, libelle, debit,
                                credit, echeance, mode_paiement, reference, analytique, quantite, lettrage, pointage)
                            values (:id, :ecriture, :d, :rang, :compte, :libelle, :debit, :credit, :echeance, :mode,
                                :reference, :analytique, :quantite, :lettrage, :pointage)
                            """)
                    .params(p).update();
        }
    }

    @Override
    public void supprimer(UUID dossierId, UUID ecritureId) {
        jdbc.sql("delete from ecriture where dossier_id = :d and id = :id").param("d", dossierId).param("id", ecritureId).update();
    }

    @Override
    public Optional<Ecriture> parId(UUID dossierId, UUID ecritureId) {
        Sql.Conditions c = new Sql.Conditions().et("e.dossier_id = :d", "d", dossierId).et("e.id = :id", "id", ecritureId);
        return charger(c, "", 0).stream().findFirst();
    }

    @Override
    public List<Ecriture> rechercher(UUID dossierId, Filtre f) {
        Sql.Conditions c = new Sql.Conditions()
                .et("e.dossier_id = :d", "d", dossierId)
                .et("e.date_ecriture >= :du", "du", f.du())
                .et("e.date_ecriture <= :au", "au", f.au())
                .et("e.journal = :journal", "journal", f.journal() == null || f.journal().isBlank() ? null : f.journal().toUpperCase())
                .et("e.statut = :statut", "statut", f.statut() == null ? null : f.statut().name())
                .et("exists (select 1 from ligne_ecriture x where x.ecriture_id = e.id and x.compte_numero like :compte)",
                        "compte", f.compte() == null || f.compte().isBlank() ? null : f.compte().strip().toUpperCase() + "%");
        if (f.texte() != null && !f.texte().isBlank()) {
            String texte = f.texte().strip();
            BigDecimal montant = montantRecherche(texte);
            String clause = "(e.libelle ilike :texte or e.piece ilike :texte"
                    + " or exists (select 1 from ligne_ecriture x where x.ecriture_id = e.id and x.libelle ilike :texte)"
                    + (montant != null ? " or exists (select 1 from ligne_ecriture x where x.ecriture_id = e.id"
                    + " and (x.debit = :montant or x.credit = :montant))" : "") + ")";
            c.et(clause, "texte", "%" + texte.replace("%", "\\%").replace("_", "\\_") + "%");
            if (montant != null) {
                c.parametre("montant", montant);
            }
        }
        return charger(c, " order by e.date_ecriture desc, e.cree_le desc", f.limite());
    }

    private static BigDecimal montantRecherche(String texte) {
        try {
            return new BigDecimal(texte.replace(" ", "").replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<Ecriture> charger(Sql.Conditions conditions, String tri, int limite) {
        String sql = "select e.id, e.numero_mouvement, e.journal, e.date_ecriture, e.piece, e.libelle, e.statut, e.origine_id"
                + " from ecriture e" + conditions.where() + tri + (limite > 0 ? " limit " + limite : "");
        List<Entete> entetes = jdbc.sql(sql).params(conditions.parametres())
                .query((rs, n) -> new Entete(Sql.uuid(rs, "id"), Sql.longOuNull(rs, "numero_mouvement"), rs.getString("journal"),
                        Sql.date(rs, "date_ecriture"), rs.getString("piece"), rs.getString("libelle"),
                        StatutEcriture.valueOf(rs.getString("statut")), Sql.uuid(rs, "origine_id")))
                .list();
        if (entetes.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<LigneEcriture>> lignes = new LinkedHashMap<>();
        entetes.forEach(e -> lignes.put(e.id(), new ArrayList<>()));
        List<UUID> ids = new ArrayList<>(lignes.keySet());
        for (int debut = 0; debut < ids.size(); debut += 1000) {
            List<UUID> lot = ids.subList(debut, Math.min(ids.size(), debut + 1000));
            jdbc.sql("""
                            select id, ecriture_id, compte_numero, libelle, debit, credit, echeance, mode_paiement, reference,
                                   analytique, quantite, lettrage, pointage
                            from ligne_ecriture where ecriture_id in (:ids) order by ecriture_id, rang
                            """)
                    .param("ids", lot)
                    .query((rs, n) -> {
                        lignes.get(Sql.uuid(rs, "ecriture_id")).add(new LigneEcriture(Sql.uuid(rs, "id"),
                                new NumeroCompte(rs.getString("compte_numero")), rs.getString("libelle"), rs.getBigDecimal("debit"),
                                rs.getBigDecimal("credit"), Sql.date(rs, "echeance"), rs.getString("mode_paiement"),
                                rs.getString("reference"), rs.getString("analytique"), rs.getBigDecimal("quantite"),
                                rs.getString("lettrage"), Sql.date(rs, "pointage")));
                        return null;
                    })
                    .list();
        }
        return entetes.stream().map(e -> new Ecriture(e.id(), e.numero(), e.journal(), e.date(), e.piece(), e.libelle(),
                e.statut(), lignes.get(e.id()), e.origine())).toList();
    }

    private record Entete(UUID id, Long numero, String journal, java.time.LocalDate date, String piece, String libelle,
                          StatutEcriture statut, UUID origine) {
    }

    @Override
    public int valider(UUID dossierId, List<UUID> ecritureIds) {
        if (ecritureIds.isEmpty()) {
            return 0;
        }
        List<UUID> ordre = jdbc.sql("""
                        select id from ecriture where dossier_id = :d and id in (:ids) and statut <> 'VALIDEE'
                        order by date_ecriture, cree_le, id
                        """)
                .param("d", dossierId).param("ids", ecritureIds).query((rs, n) -> Sql.uuid(rs, "id")).list();
        if (ordre.isEmpty()) {
            return 0;
        }
        long dernier = reserverMouvements(dossierId, ordre.size());
        long numero = dernier - ordre.size() + 1;
        for (UUID id : ordre) {
            jdbc.sql("update ecriture set statut = 'VALIDEE', numero_mouvement = :n, valide_le = now() where id = :id")
                    .param("n", numero++).param("id", id).update();
        }
        return ordre.size();
    }

    /** Réserve n numéros de mouvement consécutifs et renvoie le dernier. */
    private long reserverMouvements(UUID dossierId, int n) {
        return jdbc.sql("update dossier set dernier_mouvement = dernier_mouvement + :n where id = :d returning dernier_mouvement")
                .param("n", n).param("d", dossierId).query(Long.class).single();
    }

    @Override
    public boolean pieceExiste(UUID dossierId, String journal, String piece, UUID saufEcriture) {
        Sql.Conditions c = new Sql.Conditions().et("dossier_id = :d", "d", dossierId).et("journal = :j", "j", journal)
                .et("piece = :p", "p", piece).et("id <> :sauf", "sauf", saufEcriture);
        return jdbc.sql("select exists (select 1 from ecriture" + c.where() + ")").params(c.parametres())
                .query(Boolean.class).single();
    }

    @Override
    public long compter(UUID dossierId, CritereLignes critere) {
        Sql.Conditions c = conditions(dossierId, critere);
        return jdbc.sql("select count(*) from ligne_ecriture l join ecriture e on e.id = l.ecriture_id" + c.where())
                .params(c.parametres()).query(Long.class).single();
    }

    @Override
    public List<LigneComptable> lignes(UUID dossierId, CritereLignes critere) {
        Sql.Conditions c = conditions(dossierId, critere);
        return jdbc.sql(SELECTION_LIGNES + c.where()
                        + " order by e.date_ecriture, e.numero_mouvement nulls last, e.cree_le, e.id, l.rang")
                .params(c.parametres()).query(EcritureJdbcAdapter::lireLigne).list();
    }

    @Override
    public List<LigneComptable> lignesParId(UUID dossierId, Collection<UUID> ligneIds) {
        if (ligneIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(SELECTION_LIGNES + " where l.dossier_id = :d and l.id in (:ids) order by e.date_ecriture, l.rang")
                .param("d", dossierId).param("ids", List.copyOf(ligneIds)).query(EcritureJdbcAdapter::lireLigne).list();
    }

    @Override
    public void lettrer(UUID dossierId, Collection<UUID> ligneIds, String code) {
        jdbc.sql("update ligne_ecriture set lettrage = :code where dossier_id = :d and id in (:ids)")
                .param("code", code).param("d", dossierId).param("ids", List.copyOf(ligneIds)).update();
    }

    @Override
    public void delettrer(UUID dossierId, NumeroCompte compte, String code) {
        jdbc.sql("update ligne_ecriture set lettrage = null where dossier_id = :d and compte_numero = :c and lettrage = :code")
                .param("d", dossierId).param("c", compte.valeur()).param("code", code).update();
    }

    @Override
    public void pointer(UUID dossierId, Collection<UUID> ligneIds, java.time.LocalDate dateReleve) {
        jdbc.sql("update ligne_ecriture set pointage = cast(:date as date) where dossier_id = :d and id in (:ids)")
                .param("date", dateReleve).param("d", dossierId).param("ids", List.copyOf(ligneIds)).update();
    }

    /** Critères communs des états (ETA-02), traduits en SQL. */
    static Sql.Conditions conditions(UUID dossierId, CritereLignes critere) {
        Sql.Conditions c = new Sql.Conditions()
                .et("l.dossier_id = :d", "d", dossierId)
                .et("e.date_ecriture >= :du", "du", critere.du())
                .et("e.date_ecriture <= :au", "au", critere.au())
                .et("e.journal = :journal", "journal", critere.journal())
                .et("l.compte_numero like :racine", "racine", critere.racine() == null ? null : critere.racine() + "%")
                .et("l.compte_numero = :compte", "compte", critere.compte())
                .et("l.analytique = :analytique", "analytique", critere.analytique());
        if (critere.statuts().size() < StatutEcriture.values().length) {
            c.et("e.statut in (:statuts)", "statuts", critere.statuts().stream().map(Enum::name).toList());
        }
        if (critere.lettrees() != null) {
            c.et(critere.lettrees() ? "l.lettrage is not null" : "l.lettrage is null");
        }
        if (critere.pointees() != null) {
            c.et(critere.pointees() ? "l.pointage is not null" : "l.pointage is null");
        }
        return c;
    }

    private static LigneComptable lireLigne(ResultSet rs, int ligne) throws SQLException {
        return new LigneComptable(Sql.uuid(rs, "ecriture_id"), Sql.uuid(rs, "ligne_id"), Sql.longOuNull(rs, "numero_mouvement"),
                rs.getString("journal"), Sql.date(rs, "date_ecriture"), rs.getString("piece"), rs.getString("libelle_ecriture"),
                StatutEcriture.valueOf(rs.getString("statut")), rs.getString("compte_numero"), rs.getString("libelle_compte"),
                rs.getString("libelle"), rs.getBigDecimal("debit"), rs.getBigDecimal("credit"), Sql.date(rs, "echeance"),
                rs.getString("mode_paiement"), rs.getString("reference"), rs.getString("analytique"),
                rs.getBigDecimal("quantite"), rs.getString("lettrage"), Sql.date(rs, "pointage"), Sql.date(rs, "valide_le"));
    }
}
