package com.macompta.infrastructure.adapter.out.persistence;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Petits utilitaires de lecture JDBC et construction de clauses WHERE dynamiques. */
final class Sql {

    private Sql() {
    }

    static UUID uuid(ResultSet rs, String colonne) throws SQLException {
        return rs.getObject(colonne, UUID.class);
    }

    static LocalDate date(ResultSet rs, String colonne) throws SQLException {
        return rs.getObject(colonne, LocalDate.class);
    }

    static Instant instant(ResultSet rs, String colonne) throws SQLException {
        OffsetDateTime valeur = rs.getObject(colonne, OffsetDateTime.class);
        return valeur == null ? null : valeur.toInstant();
    }

    static Long longOuNull(ResultSet rs, String colonne) throws SQLException {
        long valeur = rs.getLong(colonne);
        return rs.wasNull() ? null : valeur;
    }

    static Integer entierOuNull(ResultSet rs, String colonne) throws SQLException {
        int valeur = rs.getInt(colonne);
        return rs.wasNull() ? null : valeur;
    }

    static Boolean booleenOuNull(ResultSet rs, String colonne) throws SQLException {
        boolean valeur = rs.getBoolean(colonne);
        return rs.wasNull() ? null : valeur;
    }

    static BigDecimal montant(ResultSet rs, String colonne) throws SQLException {
        return rs.getBigDecimal(colonne);
    }

    /**
     * Clause WHERE construite au fil des critères : on n'écrit jamais « :p is null or ... »,
     * dont PostgreSQL ne sait pas typer le paramètre.
     */
    static final class Conditions {

        private final List<String> clauses = new ArrayList<>();
        private final Map<String, Object> parametres = new LinkedHashMap<>();

        Conditions et(String clause) {
            clauses.add(clause);
            return this;
        }

        Conditions et(String clause, String nom, Object valeur) {
            if (valeur != null) {
                clauses.add(clause);
                parametres.put(nom, valeur);
            }
            return this;
        }

        Conditions parametre(String nom, Object valeur) {
            parametres.put(nom, valeur);
            return this;
        }

        String where() {
            return clauses.isEmpty() ? "" : " where " + String.join(" and ", clauses);
        }

        Map<String, Object> parametres() {
            return parametres;
        }
    }
}
