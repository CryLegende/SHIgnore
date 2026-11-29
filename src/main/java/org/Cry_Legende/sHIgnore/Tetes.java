package org.Cry_Legende.sHIgnore;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.UUID;

/**
 * Têtes de joueurs du menu. Le réseau est en mode hors ligne : ni l'UUID ni le pseudo ne permettent de retrouver le
 * skin chez Mojang, il vient donc de SHSkins, qui le garde en mémoire sur chaque serveur (réponse immédiate, aucune
 * requête réseau). Sans SHSkins, la tête reçoit un profil sans textures et garde le skin par défaut.
 */
final class Tetes {

    private Tetes() {
    }

    static ItemStack creer(UUID uuid, String nom) {
        if (Bukkit.getPluginManager().isPluginEnabled("SHSkins")) {
            try {
                return LienSkins.tete(uuid, nom);
            } catch (LinkageError e) {
                // SHSkins d'une autre version : tête sans skin
            }
        }
        ItemStack tete = new ItemStack(Material.PLAYER_HEAD);
        tete.editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(Bukkit.createProfile(uuid, nom)));
        return tete;
    }
}
