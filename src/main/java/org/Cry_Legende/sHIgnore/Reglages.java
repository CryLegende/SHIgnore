package org.Cry_Legende.sHIgnore;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Les réglages de config.yml, lus et vérifiés d'un coup : une erreur arrête la lecture avec la clé fautive, et un
 * reload raté garde les réglages d'avant.
 */
final class Reglages {

    /** Une demande par commande : les mots fixes après la commande (sous-commande) et la position du pseudo visé. */
    record Demande(String commande, List<String> sousCommande, int position) {
    }

    /** Un bouton ou un objet de menu : sa case (-1 = absent) et sa matière. */
    record Bouton(int caseMenu, Material matiere) {
    }

    final int limite;
    final boolean sensInverse;
    final boolean chat;
    final boolean prives;
    final boolean mentions;
    final boolean invitationsIle;
    final boolean echanges;
    /** Les demandes, rangées par nom de commande en minuscules. */
    final Map<String, List<Demande>> demandes;
    final DateTimeFormatter formatDate;
    final Sound sonIgnorer;
    final Sound sonRetirer;
    final Sound sonPage;
    final Sound sonErreur;

    final int lignes;
    final List<Integer> cases;
    final Material fond;
    final Set<Integer> casesFond;
    final Bouton info;
    final Bouton vide;
    final Bouton precedent;
    final Bouton suivant;
    final Bouton ajouter;
    final Bouton retour;
    final Bouton quitter;
    final String commandeQuitter;

    private Reglages(YamlConfiguration c, Logger log) {
        limite = Math.max(1, c.getInt("limite", 200));
        sensInverse = c.getBoolean("sens-inverse", true);
        chat = c.getBoolean("bloquer.chat", true);
        prives = c.getBoolean("bloquer.messages-prives", true);
        mentions = c.getBoolean("bloquer.mentions", true);
        invitationsIle = c.getBoolean("bloquer.invitations-ile", true);
        echanges = c.getBoolean("bloquer.echanges", true);
        demandes = lireDemandes(c.getConfigurationSection("commandes"));
        String format = c.getString("format-date", "dd/MM/yyyy");
        try {
            formatDate = DateTimeFormatter.ofPattern(format, Locale.FRANCE);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("format-date invalide (" + format + ")");
        }
        sonIgnorer = son(c, "sons.ignorer");
        sonRetirer = son(c, "sons.retirer");
        sonPage = son(c, "sons.page");
        sonErreur = son(c, "sons.erreur");

        lignes = c.getInt("menu.lignes", 5);
        if (lignes < 2 || lignes > 6) {
            throw new IllegalArgumentException("menu.lignes doit aller de 2 à 6");
        }
        int taille = lignes * 9;
        cases = new ArrayList<>(plages(c.getStringList("menu.cases"), taille, "menu.cases"));
        if (cases.isEmpty()) {
            throw new IllegalArgumentException("menu.cases est vide");
        }
        fond = matiere(c, log, "menu.fond.matiere", Material.BLACK_STAINED_GLASS_PANE);
        casesFond = plages(c.getStringList("menu.fond.cases"), taille, "menu.fond.cases");
        info = bouton(c, log, "menu.info", taille);
        vide = bouton(c, log, "menu.vide", taille);
        precedent = bouton(c, log, "menu.precedent", taille);
        suivant = bouton(c, log, "menu.suivant", taille);
        ajouter = bouton(c, log, "menu.ajouter", taille);
        retour = bouton(c, log, "menu.retour", taille);
        quitter = bouton(c, log, "menu.quitter", taille);
        String commande = c.getString("menu.quitter.commande", "").trim();
        commandeQuitter = commande.startsWith("/") ? commande.substring(1) : commande;
    }

    static Reglages lire(YamlConfiguration fichier, Logger log) {
        return new Reglages(fichier, log);
    }

    private static Map<String, List<Demande>> lireDemandes(ConfigurationSection s) {
        Map<String, List<Demande>> out = new HashMap<>();
        if (s == null) {
            return out;
        }
        for (String cle : s.getKeys(false)) {
            String[] mots = cle.trim().toLowerCase(Locale.ROOT).split("\\s+");
            String commande = mots[0].startsWith("/") ? mots[0].substring(1) : mots[0];
            int position = s.getInt(cle, 0);
            if (commande.isEmpty() || position < 1) {
                throw new IllegalArgumentException("commandes." + cle + " : position du pseudo attendue (1 ou plus)");
            }
            List<String> sous = Arrays.asList(mots).subList(1, mots.length);
            if (position <= sous.size()) {
                throw new IllegalArgumentException("commandes." + cle + " : le pseudo doit venir après la sous-commande");
            }
            out.computeIfAbsent(commande, k -> new ArrayList<>()).add(new Demande(commande, List.copyOf(sous), position));
        }
        return out;
    }

    private static Bouton bouton(YamlConfiguration c, Logger log, String chemin, int taille) {
        int caseMenu = c.getInt(chemin + ".case", -1);
        if (caseMenu >= taille) {
            throw new IllegalArgumentException(chemin + ".case hors du menu (" + caseMenu + ")");
        }
        return new Bouton(caseMenu, matiere(c, log, chemin + ".matiere", Material.STONE));
    }

    /**
     * Matière d'un objet de menu. Un nom inconnu (faute de frappe, objet renommé par une mise à jour du jeu) ou qui
     * n'est pas un objet est signalé en console et remplacé par {@code defaut} : le menu reste utilisable.
     */
    private static Material matiere(YamlConfiguration c, Logger log, String chemin, Material defaut) {
        String nom = c.getString(chemin);
        if (nom == null || nom.isBlank()) {
            return defaut;
        }
        Material m = NomsJeu.materiau(nom, log, "config.yml, " + chemin);
        if (m == null) {
            return defaut;
        }
        if (!m.isItem() || m.isAir()) {
            log.warning("config.yml, " + chemin + " : « " + nom + " » n'est pas un objet, " + defaut.getKey() + " utilisé.");
            return defaut;
        }
        return m;
    }

    /** « 10-16 », « 4 » : les cases d'une liste de plages, dans l'ordre et sans doublon. */
    private static Set<Integer> plages(List<String> textes, int taille, String chemin) {
        Set<Integer> out = new LinkedHashSet<>();
        for (String t : textes) {
            String[] bornes = t.trim().split("\\s*-\\s*");
            try {
                int debut = Integer.parseInt(bornes[0]);
                int fin = bornes.length > 1 ? Integer.parseInt(bornes[1]) : debut;
                if (debut < 0 || fin >= taille || fin < debut) {
                    throw new IllegalArgumentException(chemin + " : plage hors du menu (" + t + ")");
                }
                for (int i = debut; i <= fin; i++) {
                    out.add(i);
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(chemin + " : plage illisible (" + t + ")");
            }
        }
        return out;
    }

    private static Sound son(YamlConfiguration c, String chemin) {
        String texte = c.getString(chemin, "").trim();
        if (texte.isEmpty()) {
            return null;
        }
        String[] parties = texte.split("\\s+");
        try {
            float volume = parties.length > 1 ? Float.parseFloat(parties[1]) : 1f;
            float ton = parties.length > 2 ? Float.parseFloat(parties[2]) : 1f;
            return Sound.sound(Key.key(parties[0].toLowerCase(Locale.ROOT)), Sound.Source.MASTER, volume, ton);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(chemin + " illisible (" + texte + ")");
        }
    }
}
