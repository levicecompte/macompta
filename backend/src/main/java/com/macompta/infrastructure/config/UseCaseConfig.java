package com.macompta.infrastructure.config;

import com.macompta.application.port.out.AnalytiqueRepository;
import com.macompta.application.port.out.CompteRepository;
import com.macompta.application.port.out.DossierRepository;
import com.macompta.application.port.out.EcritureRepository;
import com.macompta.application.port.out.HacheurMotDePasse;
import com.macompta.application.port.out.JournalRepository;
import com.macompta.application.port.out.SauvegardeDossier;
import com.macompta.application.port.out.Transactions;
import com.macompta.application.service.BanqueService;
import com.macompta.application.service.DossierService;
import com.macompta.application.service.JournalService;
import com.macompta.application.service.LettrageService;
import com.macompta.application.service.PlanComptableService;
import com.macompta.application.service.SaisieService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Point de câblage de l'hexagone : les services applicatifs restent des classes Java
 * pures (aucune annotation Spring), instanciées ici avec les adaptateurs sortants.
 */
@Configuration(proxyBeanMethods = false)
class UseCaseConfig {

    @Bean
    Clock horloge() {
        return Clock.systemDefaultZone();
    }

    @Bean
    DossierService dossierService(DossierRepository dossiers, CompteRepository comptes, JournalRepository journaux,
                                  AnalytiqueRepository analytique, HacheurMotDePasse hacheur,
                                  SauvegardeDossier sauvegarde, Transactions transactions) {
        return new DossierService(dossiers, comptes, journaux, analytique, hacheur, sauvegarde, transactions);
    }

    @Bean
    PlanComptableService planComptableService(CompteRepository comptes, JournalRepository journaux,
                                              AnalytiqueRepository analytique, EcritureRepository ecritures,
                                              DossierRepository dossiers, Clock horloge) {
        return new PlanComptableService(comptes, journaux, analytique, ecritures, dossiers, horloge);
    }

    @Bean
    JournalService journalService(JournalRepository journaux, CompteRepository comptes, DossierRepository dossiers) {
        return new JournalService(journaux, comptes, dossiers);
    }

    @Bean
    SaisieService saisieService(EcritureRepository ecritures, CompteRepository comptes, JournalRepository journaux,
                                AnalytiqueRepository analytique, DossierRepository dossiers, Transactions transactions,
                                Clock horloge) {
        return new SaisieService(ecritures, comptes, journaux, analytique, dossiers, transactions, horloge);
    }

    @Bean
    LettrageService lettrageService(EcritureRepository ecritures, CompteRepository comptes, DossierRepository dossiers,
                                    Transactions transactions, Clock horloge) {
        return new LettrageService(ecritures, comptes, dossiers, transactions, horloge);
    }

    @Bean
    BanqueService banqueService(EcritureRepository ecritures, CompteRepository comptes, JournalRepository journaux,
                                DossierRepository dossiers, Transactions transactions) {
        return new BanqueService(ecritures, comptes, journaux, dossiers, transactions);
    }

    @Bean
    com.macompta.application.service.AnalytiqueService analytiqueService(AnalytiqueRepository analytique,
            EcritureRepository ecritures, DossierRepository dossiers) {
        return new com.macompta.application.service.AnalytiqueService(analytique, ecritures, dossiers);
    }

    @Bean
    com.macompta.application.service.TresorerieService tresorerieService(
            com.macompta.application.port.out.TresorerieRepository previsions, EcritureRepository ecritures,
            DossierRepository dossiers, Clock horloge) {
        return new com.macompta.application.service.TresorerieService(previsions, ecritures, dossiers, horloge);
    }

    @Bean
    com.macompta.application.service.EtatsService etatsService(EcritureRepository ecritures,
            com.macompta.application.port.out.BalanceReader balances, CompteRepository comptes,
            JournalRepository journaux, DossierRepository dossiers, Clock horloge) {
        return new com.macompta.application.service.EtatsService(ecritures, balances, comptes, journaux, dossiers, horloge);
    }

    @Bean
    com.macompta.application.service.TvaService tvaService(EcritureRepository ecritures, CompteRepository comptes,
            JournalRepository journaux, com.macompta.application.port.out.DeclarationTvaRepository declarations,
            SaisieService saisie, DossierRepository dossiers, Transactions transactions, Clock horloge) {
        return new com.macompta.application.service.TvaService(ecritures, comptes, journaux, declarations, saisie,
                dossiers, transactions, horloge);
    }

    @Bean
    com.macompta.application.service.ClotureService clotureService(EcritureRepository ecritures, CompteRepository comptes,
            JournalRepository journaux, DossierRepository dossiers, com.macompta.application.port.out.ArchiveRepository archives,
            SaisieService saisie, Transactions transactions, Clock horloge) {
        return new com.macompta.application.service.ClotureService(ecritures, comptes, journaux, dossiers, archives,
                saisie, transactions, horloge);
    }

    @Bean
    com.macompta.application.service.EchangesService echangesService(EcritureRepository ecritures, CompteRepository comptes,
            JournalRepository journaux, com.macompta.application.port.out.BalanceReader balances, SaisieService saisie,
            DossierRepository dossiers, Transactions transactions, Clock horloge) {
        return new com.macompta.application.service.EchangesService(ecritures, comptes, journaux, balances, saisie,
                dossiers, transactions, horloge);
    }

    @Bean
    com.macompta.application.service.AccueilService accueilService(EcritureRepository ecritures, CompteRepository comptes,
            DossierRepository dossiers, Clock horloge) {
        return new com.macompta.application.service.AccueilService(ecritures, comptes, dossiers, horloge);
    }

    @Bean
    com.macompta.application.service.DemonstrationService demonstrationService(DossierService dossiers,
            PlanComptableService plan, com.macompta.application.service.AnalytiqueService analytique, SaisieService saisie,
            LettrageService lettrage, BanqueService banque, Transactions transactions, Clock horloge) {
        return new com.macompta.application.service.DemonstrationService(dossiers, plan, analytique, saisie, lettrage,
                banque, transactions, horloge);
    }
}
