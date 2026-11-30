package org.Cry_Legende.sHIgnore;

import org.Cry_Legende.sHChatControl.api.ChatAvantEnvoiEvent;
import org.Cry_Legende.sHChatControl.api.MentionEvent;
import org.Cry_Legende.sHChatControl.api.MessagePriveEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Chat, messages privés et mentions de SHChatControl, par les évènements de son API. Seule classe qui touche à
 * SHChatControl : sans lui elle n'est jamais chargée. Ses évènements arrivent hors du fil principal, la liste se lit
 * de partout.
 */
final class LienChat implements Listener {

    private final SHIgnore plugin;

    LienChat(SHIgnore plugin) {
        this.plugin = plugin;
    }

    /** Retire des destinataires d'un message du chat ceux qui ignorent son auteur. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void chat(ChatAvantEnvoiEvent e) {
        Player auteur = e.getAuteur();
        if (!plugin.reglages().chat || auteur.hasPermission(Filtre.BYPASS)) {
            return;
        }
        Liste liste = plugin.liste();
        e.getDestinataires().removeIf(lecteur -> liste.ignore(lecteur.getUniqueId(), auteur.getUniqueId()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void prive(MessagePriveEvent e) {
        if (!plugin.reglages().prives || !(e.getEmetteur() instanceof Player p)) {
            return;
        }
        Player cible = e.getDestinataire();
        Filtre.Blocage b = plugin.filtre().verifier(p, cible.getUniqueId(), cible);
        if (b != Filtre.Blocage.AUCUN) {
            e.setCancelled(true);
            plugin.filtre().prevenir(p, b, cible.getName(), Filtre.Sorte.PRIVE);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void mention(MentionEvent e) {
        if (plugin.reglages().mentions && plugin.filtre().cacher(e.getMentionne().getUniqueId(), e.getAuteur())) {
            e.setCancelled(true);
        }
    }
}
