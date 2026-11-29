package org.Cry_Legende.sHIgnore;

import de.codingair.tradesystem.spigot.events.TradeRequestEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Demandes d'échange de TradeSystem, d'où qu'elles viennent (commande ou clic sur le joueur). Seule classe qui touche
 * à TradeSystem : sans lui elle n'est jamais chargée.
 */
final class LienEchange implements Listener {

    private final SHIgnore plugin;

    LienEchange(SHIgnore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void demande(TradeRequestEvent e) {
        if (!plugin.reglages().echanges || e.getSenderId() == null || e.getReceiverId() == null) {
            return;
        }
        Player p = Bukkit.getPlayer(e.getSenderId());
        if (p == null) {
            return;
        }
        if (plugin.filtre().bloquer(p, e.getReceiverId(), e.getReceiver(), Filtre.Sorte.DEMANDE)) {
            e.setCancelled(true);
        }
    }
}
