package com.macompta.application.port.out;

import java.util.function.Supplier;

/** Port sortant : exécuter un traitement de plusieurs écritures en tout ou rien. */
public interface Transactions {

    <T> T executer(Supplier<T> traitement);

    default void executer(Runnable traitement) {
        executer(() -> {
            traitement.run();
            return null;
        });
    }
}
