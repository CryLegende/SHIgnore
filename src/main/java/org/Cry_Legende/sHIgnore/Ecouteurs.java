package org.Cry_Legende.sHIgnore;

import java.util.function.Function;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Ce que Paper apporte sans autre plugin : le chat de Paper (pour un chat que SHChatControl ne gère pas), les demandes
 * par commande de la section « commandes », et la relecture de la liste à la connexion.
 */
final class Ecouteurs implements Listener {

    private final SHIgnore plugin;

    Ecouteurs(SHIgnore plugin) {
        this.plugin = plugin;
    }

    /**
     * Chat de Paper. Quand SHChatControl envoie lui-même le message, il a déjà repris ses destinataires et rien ne se
     * passe ici ; un chat qui laisse Paper l'envoyer (un autre plugin) perd les lecteurs qui ignorent l'auteur.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void chat(AsyncChatEvent e) {
        if (!plugin.reglages().chat) {
            return;
        }
        Player auteur = e.getPlayer();
        if (auteur.hasPermission(Filtre.BYPASS)) {
            return;
        }
        Liste liste = plugin.liste();
        UUID id = auteur.getUniqueId();
        e.viewers().removeIf(v -> v instanceof Player lecteur && liste.ignore(lecteur.getUniqueId(), id));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void commande(PlayerCommandPreprocessEvent e) {
        String message = e.getMessage();
        if (message.length() < 2) {
            return;
        }
        String[] mots = message.substring(1).trim().split("\\s+");
        if (mots.length < 2) {
            return;
        }
        String etiquette = mots[0].toLowerCase(Locale.ROOT);
        int deuxPoints = etiquette.indexOf(':');
        if (deuxPoints >= 0) {
            etiquette = etiquette.substring(deuxPoints + 1);
        }
        List<Reglages.Demande> demandes = plugin.reglages().demandes.get(etiquette);
        if (demandes == null) {
            Command c = Bukkit.getCommandMap().getCommand(etiquette);
            if (c == null) {
                return;
            }
            demandes = plugin.reglages().demandes.get(c.getName().toLowerCase(Locale.ROOT));
            if (demandes == null) {
                return;
            }
        }
        Player p = e.getPlayer();
        for (Reglages.Demande d : demandes) {
            if (mots.length <= d.position() || !sousCommande(mots, d.sousCommande())) {
                continue;
            }
            String nom = mots[d.position()];
            UUID cible = cible(nom);
            if (cible == null) {
                continue;
            }
            if (plugin.filtre().bloquer(p, cible, nomAffiche(cible, nom), Filtre.Sorte.DEMANDE)) {
                e.setCancelled(true);
            }
            return;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void connexion(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.relire(p.getUniqueId());
        if (plugin.liste().renommer(p.getUniqueId(), p.getName())) {
            plugin.base().renommer(p.getUniqueId(), p.getName());
        }
    }

    private static boolean sousCommande(String[] mots, List<String> sous) {
        for (int i = 0; i < sous.size(); i++) {
            if (!mots[i + 1].equalsIgnoreCase(sous.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * UUID du joueur visé : connecté à ce nom, sinon déjà venu sur ce serveur, sinon connecté dont le pseudo commence par
     * le mot (les commandes de demande acceptent un début de pseudo) ; null pour un mot qui n'est pas un joueur.
     */
    private static UUID cible(String nom) {
        OfflinePlayer vise = viser(nom, Bukkit.getPlayerExact(nom), Bukkit.getOfflinePlayerIfCached(nom),
                Bukkit.getOnlinePlayers(), OfflinePlayer::getName);
        return vise == null ? null : vise.getUniqueId();
    }

    /** La règle de {@link #cible} : entre plusieurs débuts de pseudo, le plus court, comme Bukkit.getPlayer. */
    static <J> J viser(String nom, J connecte, J dejaVenu, Iterable<? extends J> connectes, Function<J, String> pseudo) {
        if (connecte != null) {
            return connecte;
        }
        if (dejaVenu != null) {
            return dejaVenu;
        }
        String debut = nom.toLowerCase(Locale.ROOT);
        J choisi = null;
        int longueur = Integer.MAX_VALUE;
        for (J joueur : connectes) {
            String nomJoueur = pseudo.apply(joueur);
            if (nomJoueur.length() < longueur && nomJoueur.toLowerCase(Locale.ROOT).startsWith(debut)) {
                choisi = joueur;
                longueur = nomJoueur.length();
            }
        }
        return choisi;
    }

    private static String nomAffiche(UUID cible, String tape) {
        Player enLigne = Bukkit.getPlayer(cible);
        return enLigne != null ? enLigne.getName() : tape;
    }
}
