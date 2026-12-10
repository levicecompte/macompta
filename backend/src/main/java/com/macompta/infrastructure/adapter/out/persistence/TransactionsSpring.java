package com.macompta.infrastructure.adapter.out.persistence;

import com.macompta.application.port.out.Transactions;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

/** Transaction JDBC autour d'un traitement applicatif ; toute exception l'annule. */
@Component
class TransactionsSpring implements Transactions {

    private final TransactionTemplate template;

    TransactionsSpring(PlatformTransactionManager transactions) {
        this.template = new TransactionTemplate(transactions);
    }

    @Override
    public <T> T executer(Supplier<T> traitement) {
        return template.execute(statut -> traitement.get());
    }
}
