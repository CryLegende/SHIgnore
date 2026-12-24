package org.Cry_Legende.sHIgnore;

import net.kyori.adventure.sound.Sound;
import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.Socle;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class SHIgnore extends JavaPlugin {

    /** Tant que la base ne répond pas au démarrage, elle est rappelée à cet intervalle (ticks). */
    private static final long NOUVEL_ESSAI = 600L;

    private static volatile SHIgnore instance;

    private volatile Reglages reglages;
    private volatile Textes textes;
    private YamlConfiguration configBrute;
    private final Liste liste = new Liste();
    /** Null tant que la base n'a pas répondu et que les listes ne sont pas lues. */
    private volatile Base base;
    private Filtre filtre;
    private Menus menus;

    @Override
    public void onEnable() {
        Socle.demarrer(this);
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
            base = ouvrirBase();
        } catch (IllegalArgumentException | NullPointerException e) {
            getLogger().severe("Configuration invalide, plugin désactivé. " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        } catch (SQLException | RuntimeException e) {
            getLogger().severe("Base de données injoignable (" + premiereLigne(e) + ") : personne n'est ignoré et les listes ne changent pas"
                    + " en attendant. Nouvel essai toutes les 30 secondes.");
            rappelerLaBase();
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
        getLogger().info((base == null ? "" : "Listes chargées. ")
                + (liens.isEmpty() ? "Aucun plugin relié." : "Relié à " + String.join(", ", liens) + "."));
    }

    /** Ouvre la base et lit toutes les listes ; les connexions sont refermées si une étape échoue. */
    private Base ouvrirBase() throws SQLException {
        Base b = new Base(Objects.requireNonNull(configBrute.getConfigurationSection("base-de-donnees"), "section base-de-donnees absente"), getLogger());
        try {
            b.creerTable();
            liste.toutRemplacer(b.toutLire());
            return b;
        } catch (SQLException | RuntimeException e) {
            b.fermer();
            throw e;
        }
    }

    private void rappelerLaBase() {
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, (java.util.function.Consumer<BukkitTask>) tache -> {
            try {
                base = ouvrirBase();
            } catch (SQLException | RuntimeException e) {
                return;
            }
            tache.cancel();
            getLogger().info("Base de données jointe, listes chargées.");
        }, NOUVEL_ESSAI, NOUVEL_ESSAI);
    }

    private static String premiereLigne(Exception e) {
        return String.valueOf(e.getMessage()).lines().findFirst().orElse("");
    }

    /** Les listes sont lues ; sinon le joueur est prié d'attendre : un changement fait maintenant serait perdu. */
    boolean pret(Player joueur) {
        if (base != null) {
            return true;
        }
        textes.envoyer(joueur, "ignore.pas-charge");
        jouer(joueur, reglages.sonErreur);
        return false;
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
        Base b = base;
        if (b == null) {
            return pret(joueur);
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
        b.ajouter(joueur.getUniqueId(), i);
        textes.envoyer(joueur, "ignore.ajoute", "joueur", nom);
        jouer(joueur, r.sonIgnorer);
        return true;
    }

    void retirer(UUID joueur, UUID cible) {
        Base b = base;
        if (b != null) {
            liste.retirer(joueur, cible);
            b.retirer(joueur, cible);
        }
    }

    /** Un joueur arrive : sa liste est relue sans perdre un changement fait ici pendant la lecture, son pseudo mis à jour chez les autres. */
    void arrivee(Player joueur) {
        Base b = base;
        if (b == null) {
            return;
        }
        UUID id = joueur.getUniqueId();
        long version = liste.versionActuelle(id);
        b.lire(id, lue -> liste.remplacer(id, lue, version));
        if (liste.renommer(id, joueur.getName())) {
            b.renommer(id, joueur.getName());
        }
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
