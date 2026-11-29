package org.Cry_Legende.sHIgnore;

import org.Cry_Legende.sHSkins.api.SHSkinsAPI;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Seule classe qui touche à l'API de SHSkins : sans lui elle n'est jamais chargée.
 */
final class LienSkins {

    private LienSkins() {
    }

    /** Tête du joueur avec le skin que SHSkins connaît pour lui ; sans skin connu, elle garde le skin par défaut. */
    static ItemStack tete(UUID uuid, String nom) {
        return SHSkinsAPI.createHead(uuid, nom);
    }
}
