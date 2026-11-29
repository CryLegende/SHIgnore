package org.Cry_Legende.sHIgnore;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.mineacademy.chatcontrol.api.ChannelPreChatEvent;
import org.mineacademy.chatcontrol.api.PlayerMentionEvent;
import org.mineacademy.chatcontrol.api.PrePrivateMessageEvent;
import org.mineacademy.chatcontrol.model.WrappedSender;

/**
 * Chat, messages privés et mentions de ChatControl, par les évènements de son API. Seule classe qui touche à
 * ChatControl : sans lui elle n'est jamais chargée. Le chat arrive hors du fil principal, la liste se lit de partout.
 */
final class LienChatControl implements Listener {

    private final SHIgnore plugin;

    LienChatControl(SHIgnore plugin) {
        this.plugin = plugin;
    }

    /** Retire des destinataires d'un message de salon ceux qui ignorent son auteur. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void salon(ChannelPreChatEvent e) {
        if (!plugin.reglages().chat || !(e.getSender() instanceof Player auteur)) {
            return;
        }
        if (auteur.hasPermission(Filtre.BYPASS)) {
            return;
        }
        Liste liste = plugin.liste();
        e.getRecipients().removeIf(lecteur -> liste.ignore(lecteur.getUniqueId(), auteur.getUniqueId()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void prive(PrePrivateMessageEvent e) {
        if (!plugin.reglages().prives) {
            return;
        }
        WrappedSender emetteur = e.getSender();
        if (!emetteur.isPlayer() || emetteur.getPlayer() == null) {
            return;
        }
        Player p = emetteur.getPlayer();
        Filtre.Blocage b = plugin.filtre().verifier(p, e.getReceiverCache().getUniqueId(), e.getReceiver());
        if (b != Filtre.Blocage.AUCUN) {
            e.setCancelled(true);
            plugin.filtre().prevenir(p, b, e.getReceiverCache().getPlayerName(), Filtre.Sorte.PRIVE);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void mention(PlayerMentionEvent e) {
        if (plugin.reglages().mentions && e.getMentioner() instanceof Player auteur
                && plugin.filtre().cacher(e.getMentioned().getUniqueId(), auteur)) {
            e.setCancelled(true);
        }
    }
}
