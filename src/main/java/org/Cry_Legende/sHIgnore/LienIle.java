package org.Cry_Legende.sHIgnore;

import com.bgsoftware.superiorskyblock.api.events.IslandInviteEvent;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Invitations d'île de SuperiorSkyblock2, d'où qu'elles viennent (commande ou menu). Seule classe qui touche à
 * SuperiorSkyblock2 : sans lui elle n'est jamais chargée.
 */
final class LienIle implements Listener {

    private final SHIgnore plugin;

    LienIle(SHIgnore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void invitation(IslandInviteEvent e) {
        if (!plugin.reglages().invitationsIle) {
            return;
        }
        SuperiorPlayer hote = e.getPlayer();
        SuperiorPlayer invite = e.getTarget();
        Player p = hote == null ? null : hote.asPlayer();
        if (p == null || invite == null) {
            return;
        }
        if (plugin.filtre().bloquer(p, invite.getUniqueId(), invite.getName(), Filtre.Sorte.DEMANDE)) {
            e.setCancelled(true);
        }
    }
}
