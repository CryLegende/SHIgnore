package org.Cry_Legende.sHIgnore;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Textes de messages.yml. Le fichier du jar sert de valeurs par défaut : une clé absente du fichier du serveur garde le
 * texte du jar, une valeur vide posée exprès reste muette. Codes &amp; et &amp;#rrggbb, [/commande] cliquable.
 */
final class Textes {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&').hexCharacter('#').hexColors().build();
    private static final Pattern COMMANDE = Pattern.compile("\\[(/[^\\[\\]]+)]");

    private final YamlConfiguration fichier;

    Textes(YamlConfiguration fichier) {
        this.fichier = fichier;
    }

    /** Le texte de « cle » avec ses remplacements {nom}, vide si absent. */
    String texte(String cle, String... remplacements) {
        String texte = fichier.getString(cle);
        return texte == null ? "" : remplacer(texte, remplacements);
    }

    List<String> lignes(String cle, String... remplacements) {
        List<String> out = new ArrayList<>();
        for (String l : fichier.getStringList(cle)) {
            out.add(remplacer(l, remplacements));
        }
        return out;
    }

    /** « 1 joueur », « 4 joueurs ». */
    String joueurs(int n) {
        return n + " " + texte(n > 1 ? "mots.joueurs" : "mots.joueur");
    }

    /** Envoie « cle » dans le chat ; un message vide n'est pas envoyé. */
    void envoyer(CommandSender a, String cle, String... remplacements) {
        String texte = texte(cle, remplacements);
        if (!texte.isEmpty()) {
            a.sendMessage(chat(texte));
        }
    }

    /** Un message de chat : couleurs, et chaque [/commande] devient la commande cliquable (sans les crochets). */
    Component chat(String texte) {
        Component c = LEGACY.deserialize(texte);
        return c.replaceText(TextReplacementConfig.builder().match(COMMANDE).replacement((resultat, bloc) -> {
            String commande = resultat.group(1);
            return bloc.content(commande)
                    .clickEvent(ClickEvent.runCommand(commande))
                    .hoverEvent(HoverEvent.showText(LEGACY.deserialize(texte("survol-commande", "commande", commande))));
        }).build());
    }

    /** Un nom ou une ligne d'objet de menu : sans l'italique que le jeu met par défaut. */
    Component objet(String texte) {
        return LEGACY.deserialize(texte).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    List<Component> lore(List<String> lignes) {
        List<Component> out = new ArrayList<>(lignes.size());
        for (String l : lignes) {
            out.add(objet(l));
        }
        return out;
    }

    static String remplacer(String texte, String... remplacements) {
        for (int i = 0; i + 1 < remplacements.length; i += 2) {
            texte = texte.replace("{" + remplacements[i] + "}", remplacements[i + 1]);
        }
        return texte;
    }
}
