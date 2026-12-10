package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.DossierRepository;
import com.macompta.domain.model.Dossier;
import com.macompta.domain.model.Exercice;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.ParametresComptables;
import com.macompta.domain.model.ParametresTva;
import com.macompta.domain.model.Societe;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class DossierJdbcAdapter implements DossierRepository {

    private static final String COLONNES = """
            id, raison_sociale, forme_juridique, capital, rcs, siret, code_ape, adresse, code_postal, ville,
            telephone, email, expert_nom, expert_email, expert_telephone, monnaie, decimales, compte_attente,
            analytique_obligatoire, taux_penalites, indemnite_recouvrement, tva_assujetti, tva_regime,
            tva_exigibilite, demonstration, mot_de_passe is not null as protege
            """;

    private final JdbcClient jdbc;

    DossierJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void creer(Dossier dossier) {
        jdbc.sql("""
                        insert into dossier (id, raison_sociale, forme_juridique, capital, rcs, siret, code_ape, adresse,
                            code_postal, ville, telephone, email, expert_nom, expert_email, expert_telephone, monnaie,
                            decimales, compte_attente, analytique_obligatoire, taux_penalites, indemnite_recouvrement,
                            tva_assujetti, tva_regime, tva_exigibilite, demonstration)
                        values (:id, :raison, :forme, :capital, :rcs, :siret, :ape, :adresse, :cp, :ville, :tel, :email,
                            :expertNom, :expertEmail, :expertTel, :monnaie, :decimales, :attente, :analytique, :taux,
                            :indemnite, :assujetti, :regime, :exigibilite, :demo)
                        """)
                .params(parametres(dossier))
                .param("demo", dossier.demonstration())
                .update();
    }

    @Override
    public void modifier(Dossier dossier) {
        jdbc.sql("""
                        update dossier set raison_sociale = :raison, forme_juridique = :forme, capital = :capital, rcs = :rcs,
                            siret = :siret, code_ape = :ape, adresse = :adresse, code_postal = :cp, ville = :ville,
                            telephone = :tel, email = :email, expert_nom = :expertNom, expert_email = :expertEmail,
                            expert_telephone = :expertTel, monnaie = :monnaie, decimales = :decimales,
                            compte_attente = :attente, analytique_obligatoire = :analytique, taux_penalites = :taux,
                            indemnite_recouvrement = :indemnite, tva_assujetti = :assujetti, tva_regime = :regime,
                            tva_exigibilite = :exigibilite
                        where id = :id
                        """)
                .params(parametres(dossier))
                .update();
    }

    private static java.util.Map<String, Object> parametres(Dossier d) {
        Societe s = d.societe();
        ParametresComptables c = d.comptabilite();
        ParametresTva t = d.tva();
        java.util.Map<String, Object> p = new java.util.HashMap<>();
        p.put("id", d.id());
        p.put("raison", s.raisonSociale());
        p.put("forme", s.formeJuridique());
        p.put("capital", s.capital());
        p.put("rcs", s.rcs());
        p.put("siret", s.siret());
        p.put("ape", s.codeApe());
        p.put("adresse", s.adresse());
        p.put("cp", s.codePostal());
        p.put("ville", s.ville());
        p.put("tel", s.telephone());
        p.put("email", s.email());
        p.put("expertNom", s.expertNom());
        p.put("expertEmail", s.expertEmail());
        p.put("expertTel", s.expertTelephone());
        p.put("monnaie", c.monnaie());
        p.put("decimales", c.decimales());
        p.put("attente", c.compteAttente().valeur());
        p.put("analytique", c.analytiqueObligatoire());
        p.put("taux", c.tauxPenalites());
        p.put("indemnite", c.indemniteRecouvrement());
        p.put("assujetti", t.assujetti());
        p.put("regime", t.regime().name());
        p.put("exigibilite", t.exigibilite().name());
        return p;
    }

    @Override
    public void supprimer(UUID dossierId) {
        // Les lignes et écritures référencent les comptes et journaux : on les retire d'abord.
        jdbc.sql("delete from ligne_ecriture where dossier_id = :id").param("id", dossierId).update();
        jdbc.sql("delete from ecriture where dossier_id = :id").param("id", dossierId).update();
        jdbc.sql("delete from dossier where id = :id").param("id", dossierId).update();
    }

    @Override
    public Optional<Dossier> parId(UUID dossierId) {
        return jdbc.sql("select " + COLONNES + " from dossier where id = :id")
                .param("id", dossierId).query(DossierJdbcAdapter::lire).optional();
    }

    @Override
    public List<Dossier> tous() {
        return jdbc.sql("select " + COLONNES + " from dossier order by raison_sociale").query(DossierJdbcAdapter::lire).list();
    }

    @Override
    public Optional<String> motDePasse(UUID dossierId) {
        return jdbc.sql("select mot_de_passe from dossier where id = :id and mot_de_passe is not null")
                .param("id", dossierId).query(String.class).optional();
    }

    @Override
    public void definirMotDePasse(UUID dossierId, String empreinte) {
        jdbc.sql("update dossier set mot_de_passe = :mdp where id = :id")
                .param("mdp", empreinte).param("id", dossierId).update();
    }

    @Override
    public List<Exercice> exercices(UUID dossierId) {
        return jdbc.sql("select id, debut, fin, cloture from exercice where dossier_id = :d order by debut")
                .param("d", dossierId)
                .query((rs, n) -> new Exercice(Sql.uuid(rs, "id"), Sql.date(rs, "debut"), Sql.date(rs, "fin"), rs.getBoolean("cloture")))
                .list();
    }

    @Override
    public void enregistrerExercice(UUID dossierId, Exercice exercice) {
        jdbc.sql("""
                        insert into exercice (id, dossier_id, debut, fin, cloture, cloture_le)
                        values (:id, :d, :debut, :fin, :cloture, case when :cloture then now() end)
                        on conflict (id) do update set cloture = excluded.cloture,
                            cloture_le = case when excluded.cloture then coalesce(exercice.cloture_le, now()) end
                        """)
                .param("id", exercice.id()).param("d", dossierId)
                .param("debut", exercice.debut()).param("fin", exercice.fin()).param("cloture", exercice.cloture())
                .update();
    }

    private static Dossier lire(ResultSet rs, int ligne) throws SQLException {
        Societe societe = new Societe(rs.getString("raison_sociale"), rs.getString("forme_juridique"),
                rs.getBigDecimal("capital"), rs.getString("rcs"), rs.getString("siret"), rs.getString("code_ape"),
                rs.getString("adresse"), rs.getString("code_postal"), rs.getString("ville"), rs.getString("telephone"),
                rs.getString("email"), rs.getString("expert_nom"), rs.getString("expert_email"), rs.getString("expert_telephone"));
        ParametresComptables comptabilite = new ParametresComptables(rs.getString("monnaie"), rs.getInt("decimales"),
                new NumeroCompte(rs.getString("compte_attente")), rs.getBoolean("analytique_obligatoire"),
                rs.getBigDecimal("taux_penalites"), rs.getBigDecimal("indemnite_recouvrement"));
        ParametresTva tva = new ParametresTva(rs.getBoolean("tva_assujetti"),
                ParametresTva.Regime.valueOf(rs.getString("tva_regime")),
                ParametresTva.Exigibilite.valueOf(rs.getString("tva_exigibilite")));
        return new Dossier(Sql.uuid(rs, "id"), societe, comptabilite, tva, rs.getBoolean("demonstration"), rs.getBoolean("protege"));
    }
}
