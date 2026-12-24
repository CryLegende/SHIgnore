package org.Cry_Legende.sHIgnore;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * /ignore (le menu, ou ignorer un joueur) et /shignore (administration).
 */
final class Commandes implements TabExecutor {

    private static final List<String> SOUS_COMMANDES = List.of("list", "reload");

    private final SHIgnore plugin;

    Commandes(SHIgnore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("shignore")) {
            admin(sender, args);
        } else {
            ignore(sender, args);
        }
        return true;
    }

    private void ignore(CommandSender sender, String[] args) {
        Textes t = plugin.textes();
        if (!(sender instanceof Player p)) {
            t.envoyer(sender, "ignore.console");
            return;
        }
        if (!p.hasPermission("shignore.use")) {
            t.envoyer(p, "admin.sans-droit");
            return;
        }
        if (!plugin.pret(p)) {
            return;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("liste") || args[0].equalsIgnoreCase("list")) {
            plugin.menus().ouvrirListe(p, p.getUniqueId(), p.getName(), 0);
            return;
        }
        String nom = args[0];
        if (nom.equalsIgnoreCase(p.getName())) {
            t.envoyer(p, "ignore.soi-meme");
            plugin.jouer(p, plugin.reglages().sonErreur);
            return;
        }
        Ignore deja = plugin.liste().parNom(p.getUniqueId(), nom);
        Player enLigne = Bukkit.getPlayerExact(nom);
        if (enLigne != null && !p.canSee(enLigne)) {
            // un membre du staff invisible reçoit la réponse d'un absent : « fait partie du staff » dirait qu'il est là
            enLigne = null;
        }
        UUID cible;
        String nomExact;
        if (enLigne != null) {
            cible = enLigne.getUniqueId();
            nomExact = enLigne.getName();
        } else if (deja != null) {
            cible = deja.cible();
            nomExact = deja.nom();
        } else {
            OfflinePlayer connu = Bukkit.getOfflinePlayerIfCached(nom);
            if (connu == null) {
                t.envoyer(p, "ignore.introuvable", "joueur", nom);
                plugin.jouer(p, plugin.reglages().sonErreur);
                return;
            }
            cible = connu.getUniqueId();
            nomExact = connu.getName() == null ? nom : connu.getName();
        }
        if (cible.equals(p.getUniqueId())) {
            t.envoyer(p, "ignore.soi-meme");
            return;
        }
        if (plugin.liste().ignore(p.getUniqueId(), cible)) {
            plugin.retirer(p.getUniqueId(), cible);
            t.envoyer(p, "ignore.retire", "joueur", nomExact);
            plugin.jouer(p, plugin.reglages().sonRetirer);
        } else {
            plugin.ignorer(p, cible, nomExact, enLigne);
        }
    }

    private void admin(CommandSender sender, String[] args) {
        Textes t = plugin.textes();
        List<String> permises = permises(sender);
        if (permises.isEmpty()) {
            t.envoyer(sender, "admin.sans-droit");
            return;
        }
        String sous = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!permises.contains(sous)) {
            t.envoyer(sender, "admin.usage", "sous-commandes", "<" + String.join("|", permises) + ">");
            return;
        }
        switch (sous) {
            case "reload" -> plugin.recharger(sender);
            case "list" -> liste(sender, args);
            default -> t.envoyer(sender, "admin.usage", "sous-commandes", "<" + String.join("|", permises) + ">");
        }
    }

    private void liste(CommandSender sender, String[] args) {
        Textes t = plugin.textes();
        if (args.length < 2) {
            t.envoyer(sender, "admin.list-usage");
            return;
        }
        Player enLigne = Bukkit.getPlayerExact(args[1]);
        UUID uuid;
        String nom;
        if (enLigne != null) {
            uuid = enLigne.getUniqueId();
            nom = enLigne.getName();
        } else {
            OfflinePlayer connu = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (connu == null) {
                t.envoyer(sender, "ignore.introuvable", "joueur", args[1]);
                return;
            }
            uuid = connu.getUniqueId();
            nom = connu.getName() == null ? args[1] : connu.getName();
        }
        if (sender instanceof Player p) {
            plugin.menus().ouvrirListe(p, uuid, nom, 0);
            return;
        }
        List<Ignore> liste = plugin.liste().de(uuid);
        if (liste.isEmpty()) {
            t.envoyer(sender, "admin.list-vide", "joueur", nom);
            return;
        }
        List<String> noms = new ArrayList<>(liste.size());
        for (Ignore i : liste) {
            noms.add(i.nom());
        }
        t.envoyer(sender, "admin.list-console", "joueur", nom, "nombre", t.joueurs(liste.size()), "liste", String.join(", ", noms));
    }

    private static List<String> permises(CommandSender sender) {
        List<String> out = new ArrayList<>();
        for (String s : SOUS_COMMANDES) {
            if (sender.hasPermission("shignore.admin." + s)) {
                out.add(s);
            }
        }
        return out;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (command.getName().equalsIgnoreCase("shignore")) {
            if (args.length == 1) {
                filtrer(out, permises(sender), args[0]);
            } else if (args.length == 2 && args[0].equalsIgnoreCase("list") && sender.hasPermission("shignore.admin.list")) {
                filtrer(out, visibles(sender), args[1]);
            }
            return out;
        }
        if (args.length != 1 || !(sender instanceof Player p) || !p.hasPermission("shignore.use")) {
            return out;
        }
        List<String> noms = visibles(sender);
        noms.remove(p.getName());
        for (Ignore i : plugin.liste().de(p.getUniqueId())) {
            if (!noms.contains(i.nom())) {
                noms.add(i.nom());
            }
        }
        filtrer(out, noms, args[0]);
        return out;
    }

    private static List<String> visibles(CommandSender sender) {
        List<String> noms = new ArrayList<>();
        for (Player autre : Bukkit.getOnlinePlayers()) {
            if (!(sender instanceof Player p) || p.canSee(autre)) {
                noms.add(autre.getName());
            }
        }
        return noms;
    }

    private static void filtrer(List<String> out, List<String> candidats, String debut) {
        String d = debut.toLowerCase(Locale.ROOT);
        for (String c : candidats) {
            if (c.toLowerCase(Locale.ROOT).startsWith(d)) {
                out.add(c);
            }
        }
    }
}
