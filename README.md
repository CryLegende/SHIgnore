<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHIgnore

*Ignorer un joueur partout sur le réseau, avec le menu de ses joueurs ignorés.*

<img src="https://img.shields.io/badge/Paper-26.3-f2a900?style=for-the-badge" alt="Paper 26.3"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale%20%C2%B7%20Lobby-3aa655?style=for-the-badge" alt="SkyHand Opale · Lobby">

</div>

---

## Présentation

`/ignore` ouvre le menu de ses joueurs ignorés : une tête par joueur, un clic pour ne plus l'ignorer, et un bouton pour
choisir un joueur connecté à ignorer. `/ignore <joueur>` ignore un joueur (connecté ou non) ou le retire de la liste.

Un joueur ignoré :

- ne s'affiche plus dans le chat de celui qui l'ignore, et ne peut plus le mentionner (ChatControl) ;
- ne peut plus lui écrire en privé (`/msg`, `/r`...) ;
- ne peut plus lui envoyer de demande : invitation d'île (SuperiorSkyblock2), échange (TradeSystem), et toute demande
  par commande listée dans `commandes` (`/tpa`, `/tpahere`, `/duel`, `/mail` par défaut).

Avec `sens-inverse`, celui qui ignore ne peut pas non plus écrire ni envoyer de demande au joueur ignoré. Le staff
(`shignore.bypass`) ne peut pas être ignoré.

Les listes sont dans une table MariaDB partagée par tous les serveurs qui ont le plugin : la même liste partout, gardée
pour toujours, relue à chaque connexion. Tout est gardé en mémoire, le chat ne fait aucune requête.

Utilisé sur : **Opale · Lobby**.

## Installation

1. Mettre le jar dans `plugins/`, démarrer une fois, puis remplir `base-de-donnees` dans `config.yml` (la table est
   créée au démarrage).
2. Dans ChatControl, couper la section `Ignore` (`Enabled: false`) : SHIgnore répond à `/ignore` et ChatControl ne
   rend pas la commande sans redémarrage.
3. Donner `shignore.bypass` au staff.

## Pour un autre plugin

`SHIgnoreAPI.ignore(joueur, cible)` dit si un joueur en ignore un autre, et `SHIgnoreAPI.liste(joueur)` rend sa liste.
Les réponses viennent de la mémoire : immédiates, utilisables depuis n'importe quel fil.

## Dépendances

- Optionnelles : `ChatControl`, `SuperiorSkyblock2`, `TradeSystem`, `SHSkins`

Chacune est lue par une seule classe : ChatControl (`LienChatControl`), SuperiorSkyblock2 (`LienIle`), TradeSystem
(`LienEchange`), SHSkins pour le skin des têtes (`LienSkins`).

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/ignore` | `/ig`, `/ignorer` | Menu des joueurs ignorés (aussi avec `/ignore liste`). | — |
| `/ignore <joueur>` | `/ig`, `/ignorer` | Ignorer un joueur, ou ne plus l'ignorer. | — |
| `/shignore list <joueur>` | — | Menu des joueurs ignorés d'un joueur (la liste dans le chat depuis la console). | `shignore.admin.list` |
| `/shignore reload` | — | Recharge `config.yml` et `messages.yml`. | `shignore.admin.reload` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shignore.use` | `/ignore` et son menu. | `true` |
| `shignore.bypass` | Ne peut pas être ignoré, ses messages et demandes passent toujours. | `op` |
| `shignore.admin` | Toutes les sous-commandes de `/shignore`. | `op` |
| `shignore.admin.list` | Ouvrir et modifier la liste des joueurs ignorés d'un joueur. | `op` |
| `shignore.admin.reload` | Recharger `config.yml` et `messages.yml`. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple (mot de passe de la base remplacé par `CHANGE_ME`). Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHIgnore/
├── <a href="src/main/resources/config.yml">config.yml</a>     base de données, limite, ce qui est bloqué, sons, menus
└── <a href="src/main/resources/messages.yml">messages.yml</a>   messages et textes des menus
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le jar est généré dans `target/`. ChatControl et TradeSystem n'ont pas de dépôt Maven : installer leurs jars dans le
dépôt local avec `mvn install:install-file -Dfile=<jar> -DpomFile=<pom minimal>` (`org.mineacademy:ChatControl:12.2.20`,
`de.codingair:TradeSystem:2.6.3-p26`). SHSkins vient de `mvn install` dans SHSkins-Velocity.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
