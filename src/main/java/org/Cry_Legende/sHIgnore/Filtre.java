package org.Cry_Legende.sHIgnore;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * La règle de l'ignore, au même endroit pour le chat, les messages privés, les mentions et les demandes.
 */
final class Filtre {

    static final String BYPASS = "shignore.bypass";

    enum Blocage {
        /** Rien n'empêche l'échange. */
        AUCUN,
        /** Le destinataire ignore l'émetteur. */
        IGNORE_PAR_CIBLE,
        /** L'émetteur ignore le destinataire (sens-inverse). */
        IGNORE_PAR_EMETTEUR
    }

    enum Sorte {
        PRIVE("bloque.prive"),
        DEMANDE("bloque.demande");

        final String cle;

        Sorte(String cle) {
            this.cle = cle;
        }
    }

    private final SHIgnore plugin;

    Filtre(SHIgnore plugin) {
        this.plugin = plugin;
    }

    /** Vrai si le message de « emetteur » doit être caché à « lecteur » (chat, mention). */
    boolean cacher(UUID lecteur, Player emetteur) {
        return plugin.liste().ignore(lecteur, emetteur.getUniqueId()) && !emetteur.hasPermission(BYPASS);
    }

    /**
     * Ce qui empêche « emetteur » d'écrire en privé ou d'envoyer une demande à « cible ».
     *
     * @param cibleEnLigne le joueur visé s'il est sur ce serveur, sinon null (son staff n'est alors pas vérifié)
     */
    Blocage verifier(Player emetteur, UUID cible, Player cibleEnLigne) {
        if (cible.equals(emetteur.getUniqueId()) || emetteur.hasPermission(BYPASS)) {
            return Blocage.AUCUN;
        }
        Liste liste = plugin.liste();
        if (liste.ignore(cible, emetteur.getUniqueId())) {
            return Blocage.IGNORE_PAR_CIBLE;
        }
        if (plugin.reglages().sensInverse && liste.ignore(emetteur.getUniqueId(), cible)
                && (cibleEnLigne == null || !cibleEnLigne.hasPermission(BYPASS))) {
            return Blocage.IGNORE_PAR_EMETTEUR;
        }
        return Blocage.AUCUN;
    }

    /** Dit à l'émetteur pourquoi rien n'est parti. */
    void prevenir(Player emetteur, Blocage blocage, String nomCible, Sorte sorte) {
        String cle = blocage == Blocage.IGNORE_PAR_EMETTEUR ? "bloque.vous-ignorez" : sorte.cle;
        plugin.textes().envoyer(emetteur, cle, "joueur", nomCible);
        plugin.jouer(emetteur, plugin.reglages().sonErreur);
    }

    /** Vérifie et prévient : vrai si l'envoi doit être annulé. */
    boolean bloquer(Player emetteur, UUID cible, String nomCible, Sorte sorte) {
        Blocage b = verifier(emetteur, cible, Bukkit.getPlayer(cible));
        if (b == Blocage.AUCUN) {
            return false;
        }
        prevenir(emetteur, b, nomCible, sorte);
        return true;
    }
}
