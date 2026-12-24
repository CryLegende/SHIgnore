package org.Cry_Legende.sHIgnore;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les deux menus : la liste des joueurs ignorés (la sienne, ou celle d'un autre pour le staff) et le choix d'un joueur
 * connecté à ignorer. Chaque menu garde ce qu'il affiche : un clic agit sur le joueur de la case, même si la liste a
 * changé entre-temps.
 */
final class Menus implements Listener {

    private static final Comparator<Player> PAR_NOM = Comparator.comparing(p -> p.getName().toLowerCase(java.util.Locale.ROOT));

    private final SHIgnore plugin;

    Menus(SHIgnore plugin) {
        this.plugin = plugin;
    }

    /** Ce qu'une case fait quand on clique dessus. */
    private interface Action {
        void lancer(Player qui);
    }

    /** Un menu ouvert : ses actions par case. */
    private static final class Ecran implements InventoryHolder {

        private final Map<Integer, Action> actions = new HashMap<>();
        private Inventory inventaire;

        @Override
        public Inventory getInventory() {
            return inventaire;
        }
    }

    /** Le menu de la liste de « proprietaire », ouvert par « lecteur » (lui-même, ou un membre du staff). */
    void ouvrirListe(Player lecteur, UUID proprietaire, String nomProprietaire, int page) {
        Reglages r = plugin.reglages();
        Textes t = plugin.textes();
        boolean sienne = lecteur.getUniqueId().equals(proprietaire);
        if (!sienne && !lecteur.hasPermission("shignore.admin.list")) {
            // droit retiré pendant que le menu était ouvert
            lecteur.closeInventory();
            return;
        }
        List<Ignore> liste = plugin.liste().de(proprietaire);
        int parPage = r.cases.size();
        int pages = Math.max(1, (liste.size() + parPage - 1) / parPage);
        int p = Math.max(0, Math.min(page, pages - 1));

        Ecran ecran = new Ecran();
        String titre = sienne ? t.texte("menu.titre") : t.texte("menu.titre-autre", "joueur", nomProprietaire);
        Inventory inv = Bukkit.createInventory(ecran, r.lignes * 9, t.objet(titre));
        ecran.inventaire = inv;
        fond(inv, r);

        String nombre = t.joueurs(liste.size());
        if (sienne) {
            poser(inv, r.info, t, "menu.info", "nombre", nombre);
        } else {
            poser(inv, r.info, t, "menu.info-autre", "nombre", nombre, "joueur", nomProprietaire);
        }
        if (liste.isEmpty()) {
            poser(inv, r.vide, t, sienne ? "menu.vide" : "menu.vide-autre", "joueur", nomProprietaire);
        }
        int debut = p * parPage;
        for (int i = 0; i < parPage && debut + i < liste.size(); i++) {
            Ignore ig = liste.get(debut + i);
            int caseMenu = r.cases.get(i);
            ItemStack tete = Tetes.creer(ig.cible(), ig.nom());
            decorer(tete, t, "menu.tete", "joueur", ig.nom(), "date", date(ig.depuis()));
            inv.setItem(caseMenu, tete);
            ecran.actions.put(caseMenu, qui -> {
                retirer(qui, proprietaire, ig);
                ouvrirListe(qui, proprietaire, nomProprietaire, p);
            });
        }
        fleches(inv, ecran, r, t, p, pages, nouvelle -> qui -> {
            plugin.jouer(qui, r.sonPage);
            ouvrirListe(qui, proprietaire, nomProprietaire, nouvelle);
        });
        if (sienne) {
            if (poser(inv, r.ajouter, t, "menu.ajouter")) {
                ecran.actions.put(r.ajouter.caseMenu(), qui -> {
                    plugin.jouer(qui, r.sonPage);
                    ouvrirChoix(qui, 0);
                });
            }
            if (!r.commandeQuitter.isEmpty() && poser(inv, r.quitter, t, "menu.quitter")) {
                String commande = r.commandeQuitter;
                ecran.actions.put(r.quitter.caseMenu(), qui -> {
                    plugin.jouer(qui, r.sonPage);
                    qui.closeInventory();
                    qui.performCommand(commande);
                });
            }
        }
        lecteur.openInventory(inv);
    }

    /** Le menu des joueurs connectés qu'on peut ignorer. */
    void ouvrirChoix(Player lecteur, int page) {
        Reglages r = plugin.reglages();
        Textes t = plugin.textes();
        Liste liste = plugin.liste();
        UUID id = lecteur.getUniqueId();
        List<Player> candidats = new ArrayList<>();
        for (Player autre : Bukkit.getOnlinePlayers()) {
            if (!autre.getUniqueId().equals(id) && lecteur.canSee(autre) && !liste.ignore(id, autre.getUniqueId())
                    && !autre.hasPermission(Filtre.BYPASS)) {
                candidats.add(autre);
            }
        }
        candidats.sort(PAR_NOM);
        int parPage = r.cases.size();
        int pages = Math.max(1, (candidats.size() + parPage - 1) / parPage);
        int p = Math.max(0, Math.min(page, pages - 1));

        Ecran ecran = new Ecran();
        Inventory inv = Bukkit.createInventory(ecran, r.lignes * 9, t.objet(t.texte("menu.titre-choix")));
        ecran.inventaire = inv;
        fond(inv, r);
        poser(inv, r.info, t, "menu.info-choix");
        if (candidats.isEmpty()) {
            poser(inv, r.vide, t, "menu.vide-choix");
        }
        int debut = p * parPage;
        for (int i = 0; i < parPage && debut + i < candidats.size(); i++) {
            Player cible = candidats.get(debut + i);
            UUID uuid = cible.getUniqueId();
            String nom = cible.getName();
            int caseMenu = r.cases.get(i);
            ItemStack tete = Tetes.creer(uuid, nom);
            decorer(tete, t, "menu.tete-choix", "joueur", nom);
            inv.setItem(caseMenu, tete);
            ecran.actions.put(caseMenu, qui -> {
                if (plugin.ignorer(qui, uuid, nom, Bukkit.getPlayer(uuid))) {
                    ouvrirListe(qui, qui.getUniqueId(), qui.getName(), 0);
                } else {
                    ouvrirChoix(qui, p);
                }
            });
        }
        fleches(inv, ecran, r, t, p, pages, nouvelle -> qui -> {
            plugin.jouer(qui, r.sonPage);
            ouvrirChoix(qui, nouvelle);
        });
        if (poser(inv, r.retour, t, "menu.retour")) {
            ecran.actions.put(r.retour.caseMenu(), qui -> {
                plugin.jouer(qui, r.sonPage);
                ouvrirListe(qui, qui.getUniqueId(), qui.getName(), 0);
            });
        }
        lecteur.openInventory(inv);
    }

    private void retirer(Player qui, UUID proprietaire, Ignore ig) {
        boolean sienne = qui.getUniqueId().equals(proprietaire);
        if (!plugin.liste().ignore(proprietaire, ig.cible()) || !sienne && !qui.hasPermission("shignore.admin.list")) {
            return;
        }
        plugin.retirer(proprietaire, ig.cible());
        if (sienne) {
            plugin.textes().envoyer(qui, "ignore.retire", "joueur", ig.nom());
        }
        plugin.jouer(qui, plugin.reglages().sonRetirer);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void clic(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Ecran ecran)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player qui) || e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }
        Action action = ecran.actions.get(e.getRawSlot());
        if (action != null) {
            action.lancer(qui);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void glisser(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof Ecran) {
            e.setCancelled(true);
        }
    }

    private interface Page {
        Action vers(int page);
    }

    private static void fleches(Inventory inv, Ecran ecran, Reglages r, Textes t, int p, int pages, Page page) {
        String numero = String.valueOf(p + 1);
        String total = String.valueOf(pages);
        if (p > 0 && poser(inv, r.precedent, t, "menu.precedent", "page", numero, "pages", total)) {
            ecran.actions.put(r.precedent.caseMenu(), page.vers(p - 1));
        }
        if (p + 1 < pages && poser(inv, r.suivant, t, "menu.suivant", "page", numero, "pages", total)) {
            ecran.actions.put(r.suivant.caseMenu(), page.vers(p + 1));
        }
    }

    private static void fond(Inventory inv, Reglages r) {
        ItemStack verre = new ItemStack(r.fond);
        verre.editMeta(m -> {
            m.displayName(net.kyori.adventure.text.Component.empty());
            m.setHideTooltip(true);
        });
        for (int c : r.casesFond) {
            inv.setItem(c, verre);
        }
    }

    /** Pose un bouton s'il a une case ; vrai s'il est posé. */
    private static boolean poser(Inventory inv, Reglages.Bouton b, Textes t, String cle, String... remplacements) {
        if (b.caseMenu() < 0) {
            return false;
        }
        ItemStack objet = new ItemStack(b.matiere());
        decorer(objet, t, cle, remplacements);
        inv.setItem(b.caseMenu(), objet);
        return true;
    }

    private static void decorer(ItemStack objet, Textes t, String cle, String... remplacements) {
        if (objet.getType() == Material.AIR) {
            return;
        }
        objet.editMeta(m -> {
            m.displayName(t.objet(t.texte(cle + ".nom", remplacements)));
            m.lore(t.lore(t.lignes(cle + ".lore", remplacements)));
        });
    }

    private String date(long millis) {
        return plugin.reglages().formatDate.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()));
    }
}
