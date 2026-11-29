package org.Cry_Legende.sHIgnore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Toutes les listes en mémoire, joueur par joueur. Elles sont lues depuis le chat (asynchrone), les commandes et les
 * menus, sur plusieurs fils à la fois : chaque liste est une copie qu'on ne modifie jamais, remplacée d'un coup.
 * La table est petite (quelques lignes par joueur qui ignore) : tout est chargé au démarrage, puis la liste d'un
 * joueur est relue à chaque connexion, pour reprendre ce qu'il a changé sur un autre serveur.
 */
final class Liste {

    private static final Comparator<Ignore> PAR_NOM = Comparator.comparing(i -> i.nom().toLowerCase(java.util.Locale.ROOT));

    private final ConcurrentHashMap<UUID, Map<UUID, Ignore>> parJoueur = new ConcurrentHashMap<>();
    /** Compteur de changements faits ici : une relecture lancée avant un changement n'écrase pas ce changement. */
    private final ConcurrentHashMap<UUID, AtomicLong> versions = new ConcurrentHashMap<>();

    boolean ignore(UUID joueur, UUID cible) {
        Map<UUID, Ignore> liste = parJoueur.get(joueur);
        return liste != null && liste.containsKey(cible);
    }

    /** Les joueurs ignorés par « joueur », triés par pseudo. */
    List<Ignore> de(UUID joueur) {
        Map<UUID, Ignore> liste = parJoueur.get(joueur);
        if (liste == null || liste.isEmpty()) {
            return List.of();
        }
        List<Ignore> triee = new ArrayList<>(liste.values());
        triee.sort(PAR_NOM);
        return triee;
    }

    int nombre(UUID joueur) {
        Map<UUID, Ignore> liste = parJoueur.get(joueur);
        return liste == null ? 0 : liste.size();
    }

    /** L'entrée de « joueur » dont le pseudo est « nom » (sans tenir compte des majuscules), ou null. */
    Ignore parNom(UUID joueur, String nom) {
        Map<UUID, Ignore> liste = parJoueur.get(joueur);
        if (liste == null) {
            return null;
        }
        for (Ignore i : liste.values()) {
            if (i.nom().equalsIgnoreCase(nom)) {
                return i;
            }
        }
        return null;
    }

    void ajouter(UUID joueur, Ignore ignore) {
        version(joueur).incrementAndGet();
        parJoueur.compute(joueur, (k, ancienne) -> {
            Map<UUID, Ignore> nouvelle = ancienne == null ? new HashMap<>() : new HashMap<>(ancienne);
            nouvelle.put(ignore.cible(), ignore);
            return Collections.unmodifiableMap(nouvelle);
        });
    }

    void retirer(UUID joueur, UUID cible) {
        version(joueur).incrementAndGet();
        parJoueur.computeIfPresent(joueur, (k, ancienne) -> {
            if (!ancienne.containsKey(cible)) {
                return ancienne;
            }
            Map<UUID, Ignore> nouvelle = new HashMap<>(ancienne);
            nouvelle.remove(cible);
            return nouvelle.isEmpty() ? null : Collections.unmodifiableMap(nouvelle);
        });
    }

    long versionActuelle(UUID joueur) {
        return version(joueur).get();
    }

    /** Remplace la liste lue en base, sauf si elle a changé ici depuis le début de la lecture. */
    void remplacer(UUID joueur, Map<UUID, Ignore> lue, long versionAuDepart) {
        if (version(joueur).get() != versionAuDepart) {
            return;
        }
        if (lue.isEmpty()) {
            parJoueur.remove(joueur);
        } else {
            parJoueur.put(joueur, Collections.unmodifiableMap(new HashMap<>(lue)));
        }
    }

    /** Tout remplacer (démarrage, import). */
    void toutRemplacer(Map<UUID, Map<UUID, Ignore>> lues) {
        parJoueur.clear();
        lues.forEach((joueur, liste) -> {
            if (!liste.isEmpty()) {
                parJoueur.put(joueur, Collections.unmodifiableMap(new HashMap<>(liste)));
            }
        });
        versions.values().forEach(AtomicLong::incrementAndGet);
    }

    /** Met à jour le pseudo d'un joueur dans toutes les listes où il est ; vrai si une liste en avait un autre. */
    boolean renommer(UUID cible, String nom) {
        boolean change = false;
        for (Map.Entry<UUID, Map<UUID, Ignore>> e : parJoueur.entrySet()) {
            Ignore i = e.getValue().get(cible);
            if (i != null && !i.nom().equals(nom)) {
                change = true;
                parJoueur.computeIfPresent(e.getKey(), (k, ancienne) -> {
                    Ignore actuelle = ancienne.get(cible);
                    if (actuelle == null) {
                        return ancienne;
                    }
                    Map<UUID, Ignore> nouvelle = new HashMap<>(ancienne);
                    nouvelle.put(cible, actuelle.renomme(nom));
                    return Collections.unmodifiableMap(nouvelle);
                });
            }
        }
        return change;
    }

    private AtomicLong version(UUID joueur) {
        return versions.computeIfAbsent(joueur, k -> new AtomicLong());
    }
}
