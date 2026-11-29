package org.Cry_Legende.sHIgnore;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lit les listes d'ignorés d'EssentialsX : un fichier userdata/&lt;uuid&gt;.yml par joueur, clé « ignore » (liste d'UUID),
 * pseudo dans « last-account-name ». Lecture seule, les fichiers d'EssentialsX ne sont pas modifiés.
 */
final class ImportEssentials {

    /** Résultat de la lecture : les lignes à ajouter et le nombre de joueurs qui avaient une liste. */
    record Lecture(List<Base.Ligne> lignes, int joueurs) {
    }

    private ImportEssentials() {
    }

    static Lecture lire(File dossier) {
        File[] fichiers = dossier.listFiles((d, n) -> n.endsWith(".yml"));
        if (fichiers == null) {
            return new Lecture(List.of(), 0);
        }
        Map<UUID, List<UUID>> listes = new HashMap<>();
        Map<UUID, String> noms = new HashMap<>();
        for (File f : fichiers) {
            UUID joueur = uuid(f.getName().substring(0, f.getName().length() - 4));
            if (joueur == null) {
                continue;
            }
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            String nom = y.getString("last-account-name");
            if (nom != null && !nom.isBlank()) {
                noms.put(joueur, nom);
            }
            List<UUID> cibles = new ArrayList<>();
            for (String s : y.getStringList("ignore")) {
                UUID cible = uuid(s.trim());
                if (cible != null && !cible.equals(joueur)) {
                    cibles.add(cible);
                }
            }
            if (!cibles.isEmpty()) {
                listes.put(joueur, cibles);
            }
        }
        long maintenant = System.currentTimeMillis();
        List<Base.Ligne> lignes = new ArrayList<>();
        listes.forEach((joueur, cibles) -> {
            for (UUID cible : cibles) {
                String nom = noms.getOrDefault(cible, cible.toString().substring(0, 8));
                lignes.add(new Base.Ligne(joueur, cible, nom, maintenant));
            }
        });
        return new Lecture(lignes, listes.size());
    }

    private static UUID uuid(String texte) {
        try {
            return UUID.fromString(texte);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
