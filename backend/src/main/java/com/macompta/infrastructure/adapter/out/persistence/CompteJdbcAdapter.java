package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.CompteRepository;
import com.macompta.domain.exception.CompteDejaExistantException;
import com.macompta.domain.model.CodeLettrage;
import com.macompta.domain.model.Compte;
import com.macompta.domain.model.FicheBanque;
import com.macompta.domain.model.FicheTiers;
import com.macompta.domain.model.FicheTva;
import com.macompta.domain.model.NumeroCompte;
import com.macompta.domain.model.OptionsCompte;
import com.macompta.domain.model.TypeTva;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
class CompteJdbcAdapter implements CompteRepository {

    private static final String COLONNES = """
            id, numero, libelle, saisie_autorisee, lettrable, pointable, echeance, quantite, exonere_tva,
            analytique_defaut, compte_tva_defaut, contrepartie_defaut, tiers_siret, tiers_adresse, tiers_code_postal,
            tiers_ville, tiers_telephone, tiers_email, tiers_mode_paiement, tiers_delai_jours, tiers_fin_de_mois,
            tiers_encours, tiers_tva_debits, tiers_relance, banque_iban, banque_bic, banque_domiciliation,
            banque_titulaire, banque_decouvert, banque_import, tva_type, tva_taux
            """;

    private static final String INSERTION = """
            insert into compte (id, dossier_id, numero, libelle, saisie_autorisee, lettrable, pointable, echeance, quantite,
                exonere_tva, analytique_defaut, compte_tva_defaut, contrepartie_defaut, tiers_siret, tiers_adresse,
                tiers_code_postal, tiers_ville, tiers_telephone, tiers_email, tiers_mode_paiement, tiers_delai_jours,
                tiers_fin_de_mois, tiers_encours, tiers_tva_debits, tiers_relance, banque_iban, banque_bic,
                banque_domiciliation, banque_titulaire, banque_decouvert, banque_import, tva_type, tva_taux)
            values (:id, :d, :numero, :libelle, :saisie, :lettrable, :pointable, :echeance, :quantite, :exonere,
                :analytique, :compteTva, :contrepartie, :siret, :adresse, :cp, :ville, :tel, :email, :mode, :delai,
                :finDeMois, :encours, :tvaDebits, :relance, :iban, :bic, :domiciliation, :titulaire, :decouvert,
                :import, :tvaType, :tvaTaux)
            """;

    private final JdbcClient jdbc;

    CompteJdbcAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Compte enregistrer(UUID dossierId, Compte compte) {
        try {
            jdbc.sql(INSERTION).params(parametres(dossierId, compte)).update();
            return compte;
        } catch (DuplicateKeyException e) {
            // Deux créations simultanées du même numéro : la contrainte d'unicité tranche.
            throw new CompteDejaExistantException(compte.numero());
        }
    }

    @Override
    public void enregistrerAbsents(UUID dossierId, Collection<Compte> comptes) {
        for (Compte compte : comptes) {
            jdbc.sql(INSERTION + " on conflict (dossier_id, numero) do nothing").params(parametres(dossierId, compte)).update();
        }
    }

    @Override
    public void modifier(UUID dossierId, Compte compte) {
        jdbc.sql("""
                        update compte set libelle = :libelle, saisie_autorisee = :saisie, lettrable = :lettrable,
                            pointable = :pointable, echeance = :echeance, quantite = :quantite, exonere_tva = :exonere,
                            analytique_defaut = :analytique, compte_tva_defaut = :compteTva, contrepartie_defaut = :contrepartie,
                            tiers_siret = :siret, tiers_adresse = :adresse, tiers_code_postal = :cp, tiers_ville = :ville,
                            tiers_telephone = :tel, tiers_email = :email, tiers_mode_paiement = :mode, tiers_delai_jours = :delai,
                            tiers_fin_de_mois = :finDeMois, tiers_encours = :encours, tiers_tva_debits = :tvaDebits,
                            tiers_relance = :relance, banque_iban = :iban, banque_bic = :bic,
                            banque_domiciliation = :domiciliation, banque_titulaire = :titulaire,
                            banque_decouvert = :decouvert, banque_import = :import, tva_type = :tvaType, tva_taux = :tvaTaux
                        where dossier_id = :d and numero = :numero
                        """)
                .params(parametres(dossierId, compte)).update();
    }

    private static Map<String, Object> parametres(UUID dossierId, Compte c) {
        OptionsCompte o = c.options();
        FicheTiers t = c.tiers();
        FicheBanque b = c.banque();
        FicheTva v = c.tva();
        Map<String, Object> p = new HashMap<>();
        p.put("id", c.id());
        p.put("d", dossierId);
        p.put("numero", c.numero().valeur());
        p.put("libelle", c.libelle());
        p.put("saisie", o.saisieAutorisee());
        p.put("lettrable", o.lettrable());
        p.put("pointable", o.pointable());
        p.put("echeance", o.echeance());
        p.put("quantite", o.quantite());
        p.put("exonere", o.exonereTva());
        p.put("analytique", o.analytiqueDefaut());
        p.put("compteTva", o.compteTvaDefaut() == null ? null : o.compteTvaDefaut().valeur());
        p.put("contrepartie", o.contrepartieDefaut() == null ? null : o.contrepartieDefaut().valeur());
        p.put("siret", t == null ? null : t.siret());
        p.put("adresse", t == null ? null : t.adresse());
        p.put("cp", t == null ? null : t.codePostal());
        p.put("ville", t == null ? null : t.ville());
        p.put("tel", t == null ? null : t.telephone());
        p.put("email", t == null ? null : t.email());
        p.put("mode", t == null ? null : t.modePaiement());
        p.put("delai", t == null ? null : t.delaiJours());
        p.put("finDeMois", t == null ? null : t.finDeMois());
        p.put("encours", t == null ? null : t.encoursAutorise());
        p.put("tvaDebits", t == null ? null : t.tvaSurDebits());
        p.put("relance", t == null ? null : t.relanceAutorisee());
        p.put("iban", b == null ? null : b.iban());
        p.put("bic", b == null ? null : b.bic());
        p.put("domiciliation", b == null ? null : b.domiciliation());
        p.put("titulaire", b == null ? null : b.titulaire());
        p.put("decouvert", b == null ? null : b.decouvertAutorise());
        p.put("import", b == null ? null : b.configurationImport());
        p.put("tvaType", v == null ? null : v.type().name());
        p.put("tvaTaux", v == null ? null : v.taux());
        return p;
    }

    @Override
    public void supprimer(UUID dossierId, NumeroCompte numero) {
        jdbc.sql("delete from compte where dossier_id = :d and numero = :n")
                .param("d", dossierId).param("n", numero.valeur()).update();
    }

    @Override
    public boolean existe(UUID dossierId, NumeroCompte numero) {
        return jdbc.sql("select exists (select 1 from compte where dossier_id = :d and numero = :n)")
                .param("d", dossierId).param("n", numero.valeur()).query(Boolean.class).single();
    }

    @Override
    public Optional<Compte> parNumero(UUID dossierId, NumeroCompte numero) {
        return jdbc.sql("select " + COLONNES + " from compte where dossier_id = :d and numero = :n")
                .param("d", dossierId).param("n", numero.valeur()).query(CompteJdbcAdapter::lire).optional();
    }

    @Override
    public Set<NumeroCompte> existantsParmi(UUID dossierId, Collection<NumeroCompte> numeros) {
        if (numeros.isEmpty()) {
            return Set.of();
        }
        return jdbc.sql("select numero from compte where dossier_id = :d and numero in (:numeros)")
                .param("d", dossierId)
                .param("numeros", numeros.stream().map(NumeroCompte::valeur).toList())
                .query(String.class).list().stream()
                .map(NumeroCompte::new).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public List<Compte> tousParNumero(UUID dossierId) {
        return jdbc.sql("select " + COLONNES + " from compte where dossier_id = :d order by numero")
                .param("d", dossierId).query(CompteJdbcAdapter::lire).list();
    }

    @Override
    public boolean estMouvemente(UUID dossierId, NumeroCompte numero) {
        return jdbc.sql("select exists (select 1 from ligne_ecriture where dossier_id = :d and compte_numero = :n)")
                .param("d", dossierId).param("n", numero.valeur()).query(Boolean.class).single();
    }

    @Override
    public String prochainCodeLettrage(UUID dossierId, NumeroCompte numero) {
        Integer rang = jdbc.sql("""
                        update compte set compteur_lettrage = compteur_lettrage + 1
                        where dossier_id = :d and numero = :n returning compteur_lettrage - 1
                        """)
                .param("d", dossierId).param("n", numero.valeur()).query(Integer.class).single();
        return CodeLettrage.deRang(rang);
    }

    private static Compte lire(ResultSet rs, int ligne) throws SQLException {
        NumeroCompte numero = new NumeroCompte(rs.getString("numero"));
        OptionsCompte options = new OptionsCompte(rs.getBoolean("saisie_autorisee"), rs.getBoolean("lettrable"),
                rs.getBoolean("pointable"), rs.getBoolean("echeance"), rs.getBoolean("quantite"), rs.getBoolean("exonere_tva"),
                rs.getString("analytique_defaut"), NumeroCompte.optionnel(rs.getString("compte_tva_defaut")),
                NumeroCompte.optionnel(rs.getString("contrepartie_defaut")));
        FicheTiers tiers = null;
        if (numero.categorie().estTiers()) {
            Integer delai = Sql.entierOuNull(rs, "tiers_delai_jours");
            tiers = new FicheTiers(rs.getString("tiers_siret"), rs.getString("tiers_adresse"), rs.getString("tiers_code_postal"),
                    rs.getString("tiers_ville"), rs.getString("tiers_telephone"), rs.getString("tiers_email"),
                    rs.getString("tiers_mode_paiement"), delai == null ? 30 : delai,
                    Boolean.TRUE.equals(Sql.booleenOuNull(rs, "tiers_fin_de_mois")), rs.getBigDecimal("tiers_encours"),
                    Boolean.TRUE.equals(Sql.booleenOuNull(rs, "tiers_tva_debits")),
                    !Boolean.FALSE.equals(Sql.booleenOuNull(rs, "tiers_relance")));
        }
        FicheBanque banque = new FicheBanque(rs.getString("banque_iban"), rs.getString("banque_bic"),
                rs.getString("banque_domiciliation"), rs.getString("banque_titulaire"), rs.getBigDecimal("banque_decouvert"),
                rs.getString("banque_import"));
        String type = rs.getString("tva_type");
        FicheTva tva = type == null ? null : new FicheTva(TypeTva.valueOf(type), rs.getBigDecimal("tva_taux"));
        return new Compte(Sql.uuid(rs, "id"), numero, rs.getString("libelle"), options, tiers,
                Objects.requireNonNullElse(banque, FicheBanque.vierge()), tva);
    }
}
