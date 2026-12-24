package org.Cry_Legende.sHIgnore;

import net.kyori.adventure.sound.Sound;
import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

public final class SHIgnore extends JavaPlugin {

    private static SHIgnore instance;

    private volatile Reglages reglages;
    private volatile Textes textes;
    private YamlConfiguration configBrute;
    private final Liste liste = new Liste();
    private Base base;
    private Filtre filtre;
    private Menus menus;

    @Override
    public void onEnable() {
        declarerPermissions();
        try {
            configBrute = lire("config.yml");
            reglages = Reglages.lire(configBrute, getLogger());
            textes = new Textes(lireTextes());
        } catch (RuntimeException e) {
            getLogger().severe("Configuration invalide, plugin désactivé. " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        try {
            base = new Base(Objects.requireNonNull(configBrute.getConfigurationSection("base-de-donnees"), "section base-de-donnees absente"), getLogger());
            base.creerTable();
            liste.toutRemplacer(base.toutLire());
        } catch (SQLException | RuntimeException e) {
            getLogger().log(Level.SEVERE, "Base de données injoignable, plugin désactivé.", e);
            if (base != null) {
                base.fermer();
                base = null;
            }
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        filtre = new Filtre(this);
        menus = new Menus(this);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new Ecouteurs(this), this);
        pm.registerEvents(menus, this);
        List<String> liens = new java.util.ArrayList<>();
        if (pm.isPluginEnabled("SHChatControl")) {
            pm.registerEvents(new LienChat(this), this);
            liens.add("SHChatControl");
        }
        if (pm.isPluginEnabled("SuperiorSkyblock2")) {
            pm.registerEvents(new LienIle(this), this);
            liens.add("SuperiorSkyblock2");
        }
        if (pm.isPluginEnabled("SHEchange")) {
            pm.registerEvents(new LienEchange(this), this);
            liens.add("SHEchange");
        }

        Commandes commandes = new Commandes(this);
        for (String nom : List.of("ignore", "shignore")) {
            PluginCommand c = Objects.requireNonNull(getCommand(nom));
            c.setExecutor(commandes);
            c.setTabCompleter(commandes);
        }
        instance = this;
        // une liste changée sur un autre serveur pendant un chargement à chaud
        for (Player p : Bukkit.getOnlinePlayers()) {
            relire(p.getUniqueId());
        }
        getLogger().info("Listes chargées. " + (liens.isEmpty() ? "Aucun plugin relié." : "Relié à " + String.join(", ", liens) + "."));
    }

    @Override
    public void onDisable() {
        instance = null;
        if (base != null) {
            base.fermer();
        }
    }

    /** API : instance active, ou null si le plugin est arrêté. */
    static SHIgnore instance() {
        return instance;
    }

    /**
     * Ajoute « cible » à la liste de « joueur » s'il peut l'être, avec le message et le son. Vrai si c'est fait.
     *
     * @param cibleEnLigne le joueur visé s'il est sur ce serveur (son staff est vérifié), sinon null
     */
    boolean ignorer(Player joueur, UUID cible, String nom, Player cibleEnLigne) {
        Reglages r = reglages;
        if (cible.equals(joueur.getUniqueId())) {
            textes.envoyer(joueur, "ignore.soi-meme");
            jouer(joueur, r.sonErreur);
            return false;
        }
        if (liste.ignore(joueur.getUniqueId(), cible)) {
            return true;
        }
        if (cibleEnLigne != null && cibleEnLigne.hasPermission(Filtre.BYPASS)) {
            textes.envoyer(joueur, "ignore.staff", "joueur", nom);
            jouer(joueur, r.sonErreur);
            return false;
        }
        if (liste.nombre(joueur.getUniqueId()) >= r.limite) {
            textes.envoyer(joueur, "ignore.limite", "limite", String.valueOf(r.limite));
            jouer(joueur, r.sonErreur);
            return false;
        }
        Ignore i = new Ignore(cible, nom, System.currentTimeMillis());
        liste.ajouter(joueur.getUniqueId(), i);
        base.ajouter(joueur.getUniqueId(), i);
        textes.envoyer(joueur, "ignore.ajoute", "joueur", nom);
        jouer(joueur, r.sonIgnorer);
        return true;
    }

    void retirer(UUID joueur, UUID cible) {
        liste.retirer(joueur, cible);
        base.retirer(joueur, cible);
    }

    /** Relit en base la liste d'un joueur (connexion) sans perdre un changement fait ici pendant la lecture. */
    void relire(UUID joueur) {
        long version = liste.versionActuelle(joueur);
        base.lire(joueur, lue -> liste.remplacer(joueur, lue, version));
    }

    void recharger(CommandSender sender) {
        YamlConfiguration brute;
        Reglages r;
        Textes t;
        String fichier = "config.yml";
        try {
            brute = lire("config.yml");
            r = Reglages.lire(brute, getLogger());
            fichier = "messages.yml";
            t = new Textes(lireTextes());
        } catch (RuntimeException e) {
            String message = String.valueOf(e.getMessage());
            int ligne = message.indexOf('\n');
            textes.envoyer(sender, "admin.reload-erreur", "fichier", fichier, "erreur", ligne < 0 ? message : message.substring(0, ligne));
            return;
        }
        boolean baseChangee = !Objects.equals(section(brute), section(configBrute));
        configBrute = brute;
        reglages = r;
        textes = t;
        t.envoyer(sender, "admin.reload");
        if (baseChangee) {
            t.envoyer(sender, "admin.reload-redemarrage");
        }
    }

    void jouer(Player p, Sound son) {
        if (son != null) {
            p.playSound(son, Sound.Emitter.self());
        }
    }

    Reglages reglages() {
        return reglages;
    }

    Textes textes() {
        return textes;
    }

    Liste liste() {
        return liste;
    }

    Base base() {
        return base;
    }

    Filtre filtre() {
        return filtre;
    }

    Menus menus() {
        return menus;
    }

    private static String section(YamlConfiguration c) {
        var s = c.getConfigurationSection("base-de-donnees");
        return s == null ? "" : s.getValues(true).toString();
    }

    /**
     * Le premier chargement à chaud d'un plugin ne déclare pas les permissions de son plugin.yml au serveur : celles
     * qui sont à « true » par défaut seraient refusées aux joueurs. Ne fait rien au démarrage normal du serveur.
     */
    private void declarerPermissions() {
        PluginManager pm = getServer().getPluginManager();
        int n = 0;
        for (org.bukkit.permissions.Permission p : getPluginMeta().getPermissions()) {
            if (pm.getPermission(p.getName()) == null) {
                pm.addPermission(p);
                n++;
            }
        }
        if (n > 0) {
            getLogger().info(n + " permission(s) déclarée(s) au serveur, absentes après un chargement à chaud.");
        }
    }

    private YamlConfiguration lireTextes() {
        return lire("messages.yml");
    }

    /**
     * Lit un fichier du dossier du plugin, complété des options nouvelles du jar, avec les valeurs du jar par défaut.
     * Les commandes de la section « commandes » sont celles du serveur : les exemples du jar n'y sont pas ajoutés.
     */
    private YamlConfiguration lire(String nom) {
        try {
            return nom.equals("config.yml") ? FichierConfig.charger(this, nom, "commandes") : FichierConfig.charger(this, nom);
        } catch (Exception e) {
            Throwable cause = e instanceof InvalidConfigurationException && e.getCause() instanceof InvalidConfigurationException
                    ? e.getCause() : e;
            throw new IllegalArgumentException(nom + " illisible, " + cause.getMessage());
        }
    }
}
