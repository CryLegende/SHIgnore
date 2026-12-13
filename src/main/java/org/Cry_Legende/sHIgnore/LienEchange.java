package org.Cry_Legende.sHIgnore;

import org.Cry_Legende.sHEchange.api.DemandeEchangeEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Demandes d'échange de SHEchange (évènement lancé juste avant qu'une demande parte). Seule classe qui touche à
 * SHEchange : sans lui elle n'est jamais chargée.
 */
final class LienEchange implements Listener {

    private final SHIgnore plugin;

    LienEchange(SHIgnore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void demande(DemandeEchangeEvent e) {
        if (!plugin.reglages().echanges) {
            return;
        }
        Player cible = e.getCible();
        if (plugin.filtre().bloquer(e.getDemandeur(), cible.getUniqueId(), cible.getName(), Filtre.Sorte.DEMANDE)) {
            e.setCancelled(true);
        }
    }
}
