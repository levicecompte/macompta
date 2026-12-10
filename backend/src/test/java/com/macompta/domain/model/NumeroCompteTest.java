package com.macompta.domain.model;

import com.macompta.domain.exception.RegleMetierException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NumeroCompteTest {

    @ParameterizedTest
    @CsvSource({"512, 5", "401000, 4", "60640000, 6", "' 706 ', 7"})
    void accepte_un_numero_du_PCG_et_en_deduit_la_classe(String saisi, int classeAttendue) {
        NumeroCompte numero = new NumeroCompte(saisi);

        assertThat(numero.valeur()).isEqualTo(saisi.strip());
        assertThat(numero.classe()).isEqualTo(classeAttendue);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "51", "123456789", "012", "912", "51A", "5 12"})
    void refuse_un_numero_mal_forme(String saisi) {
        assertThatThrownBy(() -> new NumeroCompte(saisi))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("Numéro de compte invalide");
    }
}
