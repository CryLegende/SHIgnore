package org.Cry_Legende.sHIgnore;

import java.util.List;
import java.util.UUID;

/**
 * Pour un autre plugin qui veut respecter l'ignore (softdepend SHIgnore). Les réponses viennent de la mémoire :
 * immédiates, utilisables depuis n'importe quel fil.
 */
public final class SHIgnoreAPI {

    private SHIgnoreAPI() {
    }

    /** Vrai si « joueur » ignore « cible ». Faux si SHIgnore est arrêté. */
    public static boolean ignore(UUID joueur, UUID cible) {
        SHIgnore p = SHIgnore.instance();
        return p != null && p.liste().ignore(joueur, cible);
    }

    /** Les joueurs ignorés par « joueur », triés par pseudo (vide si SHIgnore est arrêté). */
    public static List<Ignore> liste(UUID joueur) {
        SHIgnore p = SHIgnore.instance();
        return p == null ? List.of() : p.liste().de(joueur);
    }
}
