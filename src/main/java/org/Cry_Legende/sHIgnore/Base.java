package org.Cry_Legende.sHIgnore;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.ConfigurationSection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * La table MariaDB des listes : une ligne par joueur ignoré (joueur, cible, pseudo de la cible, date d'ajout).
 * Toutes les requêtes du jeu passent par un seul fil, dans l'ordre où elles sont demandées : un ajout suivi d'un
 * retrait arrive en base dans le même ordre.
 */
final class Base {

    private static final Pattern NOM_TABLE = Pattern.compile("[A-Za-z0-9_]{1,64}");

    /** Une ligne à reprendre d'un autre plugin. */
    record Ligne(UUID joueur, UUID cible, String nom, long depuis) {
    }

    private final HikariDataSource source;
    private final String table;
    private final Logger journal;
    private final ExecutorService fil = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "SHIgnore-base");
        t.setDaemon(true);
        return t;
    });

    Base(ConfigurationSection c, Logger journal) {
        this.journal = journal;
        String nom = c.getString("table", "shignore");
        if (!NOM_TABLE.matcher(nom).matches()) {
            throw new IllegalArgumentException("base-de-donnees.table : lettres, chiffres et _ seulement (" + nom + ")");
        }
        this.table = nom;
        HikariConfig h = new HikariConfig();
        h.setDriverClassName("org.mariadb.jdbc.Driver");
        h.setJdbcUrl("jdbc:mariadb://" + c.getString("hote", "localhost") + ":" + c.getInt("port", 3306) + "/"
                + c.getString("base", "Global"));
        h.setUsername(c.getString("utilisateur", "Serveur"));
        h.setPassword(c.getString("mot-de-passe", ""));
        h.setMaximumPoolSize(Math.max(1, c.getInt("connexions", 3)));
        h.setMinimumIdle(1);
        h.setPoolName("SHIgnore");
        h.setConnectionTimeout(5000);
        h.setMaxLifetime(1_800_000);
        h.setKeepaliveTime(60_000);
        this.source = new HikariDataSource(h);
    }

    void creerTable() throws SQLException {
        try (Connection c = source.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS `" + table + "` ("
                    + "`joueur` CHAR(36) NOT NULL, "
                    + "`cible` CHAR(36) NOT NULL, "
                    + "`nom` VARCHAR(32) NOT NULL, "
                    + "`depuis` BIGINT NOT NULL, "
                    + "PRIMARY KEY (`joueur`, `cible`), "
                    + "KEY `cible` (`cible`)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        }
    }

    /** Toute la table, regroupée par joueur. Appelé hors du fil de la base (démarrage, import). */
    Map<UUID, Map<UUID, Ignore>> toutLire() throws SQLException {
        Map<UUID, Map<UUID, Ignore>> tout = new HashMap<>();
        try (Connection c = source.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT `joueur`, `cible`, `nom`, `depuis` FROM `" + table + "`");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UUID joueur = uuid(rs.getString(1));
                UUID cible = uuid(rs.getString(2));
                if (joueur != null && cible != null) {
                    tout.computeIfAbsent(joueur, k -> new HashMap<>()).put(cible, new Ignore(cible, rs.getString(3), rs.getLong(4)));
                }
            }
        }
        return tout;
    }

    /** Relit la liste d'un joueur, puis passe le résultat à « suite » (sur le fil de la base). */
    void lire(UUID joueur, Consumer<Map<UUID, Ignore>> suite) {
        executer("lecture de la liste de " + joueur, () -> {
            Map<UUID, Ignore> liste = new HashMap<>();
            try (Connection c = source.getConnection();
                 PreparedStatement ps = c.prepareStatement("SELECT `cible`, `nom`, `depuis` FROM `" + table + "` WHERE `joueur` = ?")) {
                ps.setString(1, joueur.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID cible = uuid(rs.getString(1));
                        if (cible != null) {
                            liste.put(cible, new Ignore(cible, rs.getString(2), rs.getLong(3)));
                        }
                    }
                }
            }
            suite.accept(liste);
        });
    }

    void ajouter(UUID joueur, Ignore i) {
        executer("ajout dans la liste de " + joueur, () -> {
            try (Connection c = source.getConnection();
                 PreparedStatement ps = c.prepareStatement("INSERT INTO `" + table + "` (`joueur`, `cible`, `nom`, `depuis`) VALUES (?, ?, ?, ?) "
                         + "ON DUPLICATE KEY UPDATE `nom` = VALUES(`nom`)")) {
                ps.setString(1, joueur.toString());
                ps.setString(2, i.cible().toString());
                ps.setString(3, i.nom());
                ps.setLong(4, i.depuis());
                ps.executeUpdate();
            }
        });
    }

    void retirer(UUID joueur, UUID cible) {
        executer("retrait de la liste de " + joueur, () -> {
            try (Connection c = source.getConnection();
                 PreparedStatement ps = c.prepareStatement("DELETE FROM `" + table + "` WHERE `joueur` = ? AND `cible` = ?")) {
                ps.setString(1, joueur.toString());
                ps.setString(2, cible.toString());
                ps.executeUpdate();
            }
        });
    }

    /** Nouveau pseudo d'un joueur dans toutes les listes où il est. */
    void renommer(UUID cible, String nom) {
        executer("pseudo de " + cible, () -> {
            try (Connection c = source.getConnection();
                 PreparedStatement ps = c.prepareStatement("UPDATE `" + table + "` SET `nom` = ? WHERE `cible` = ? AND `nom` <> ?")) {
                ps.setString(1, nom);
                ps.setString(2, cible.toString());
                ps.setString(3, nom);
                ps.executeUpdate();
            }
        });
    }

    /** Ajoute les lignes absentes ; rend le nombre de lignes ajoutées. Appelé hors du fil de la base. */
    int importer(List<Ligne> lignes) throws SQLException {
        int ajoutees = 0;
        try (Connection c = source.getConnection();
             PreparedStatement ps = c.prepareStatement("INSERT IGNORE INTO `" + table + "` (`joueur`, `cible`, `nom`, `depuis`) VALUES (?, ?, ?, ?)")) {
            for (Ligne l : lignes) {
                ps.setString(1, l.joueur().toString());
                ps.setString(2, l.cible().toString());
                ps.setString(3, l.nom());
                ps.setLong(4, l.depuis());
                ajoutees += ps.executeUpdate();
            }
        }
        return ajoutees;
    }

    /** Attend les écritures en cours puis ferme les connexions. */
    void fermer() {
        fil.shutdown();
        try {
            if (!fil.awaitTermination(10, TimeUnit.SECONDS)) {
                journal.warning("Écritures encore en attente après 10 s, abandonnées.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        source.close();
    }

    private interface Requete {
        void lancer() throws SQLException;
    }

    private void executer(String quoi, Requete requete) {
        try {
            fil.execute(() -> {
                try {
                    requete.lancer();
                } catch (SQLException | RuntimeException e) {
                    journal.log(Level.WARNING, "Base de données en échec (" + quoi + ").", e);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            journal.warning("Base de données fermée (" + quoi + " perdue).");
        }
    }

    private static UUID uuid(String texte) {
        try {
            return UUID.fromString(texte);
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }
}
