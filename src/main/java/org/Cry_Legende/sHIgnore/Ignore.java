package org.Cry_Legende.sHIgnore;

import java.util.UUID;

/**
 * Un joueur ignoré : son UUID, son pseudo connu le plus récent et le moment où il a été ajouté (millisecondes).
 */
public record Ignore(UUID cible, String nom, long depuis) {

    Ignore renomme(String nouveau) {
        return new Ignore(cible, nouveau, depuis);
    }
}
