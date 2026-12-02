# A1 - Grille Où / Quoi / Comment

| # | Obj. | Où (classe exacte, pourquoi là) | Quoi | Comment | Déjà fourni par l'agent | Risque -> traitement |
|---|---|---|---|---|---|---|
| 1 | Q1 | `parc.service.ServiceParc.indiceRotation` : endroit où le code annonce une attente fixe (`attendre(consolidationMs)`) ; plus haut (contrôleur) on ne voit que la durée totale, plus bas (JPA) l'attente n'existe pas. À vérifier par la durée du span en C2 | span `consolidation-indice-rotation`, attributs `station.code`, `velos.nombre` | span explicite (`Tracer`) autour de `attendre(...)` | spans HTTP serveur `parc`, JDBC de `velosDe` ; le sleep n'est pas instrumenté : il apparaît comme un trou dans le span serveur | aucun (code de station) |
| 2 | Q1 | `locations.service.ServiceLocations.rapport` : orchestre `location()`, l'appel au parc et `comptePourDepart` ; c'est le parent naturel | span `rapport-exploitation`, attribut `station.depart` | annotation `@WithSpan` | HTTP serveur `locations`, HTTP client vers `parc`, JDBC : **déjà fourni par l'agent (ne pas réémettre)** | aucun |
| 3 | Q2 | `locations.api.GestionErreurs` (un seul point par lequel passent 401/404/409/503 côté locations) | événement `location.refusee` : `etape` (abonne, parc, restitution), `cause` (code stable déduit du type d'exception), `statut` | journal **WARN** pour 401/404/409 (refus attendu, le service continue) ; **ERROR** pour 503 `ParcIndisponible` (dépendance en panne) | HTTP serveur avec le code ; HTTP client vers `parc` : **déjà fourni par l'agent (ne pas réémettre)** | `getMessage()` brut dans un journal -> n'émettre que `cause`, jamais le message ni le corps de la requête |
| 4 | Q2 | `parc.api.GestionErreurs` (même raison, côté parc) ; `parc.service.MouvementImpossible` reçoit un champ `cause` (énumération : AUCUN_VELO, VELO_INCONNU, VELO_PAS_EN_COURSE, BORNES_PLEINES) car la classe seule ne distingue pas les motifs | événement `mouvement.refuse` : `station`, `cause`, `statut` | journal WARN (refus métier attendu) | HTTP serveur `parc` avec le code | aucun (identifiants de station et de vélo) ; modification non fonctionnelle de l'exception, comportement HTTP inchangé |
| 5 | Q2 | `locations.service.ServiceLocations.ouvrir` | span `ouverture-location`, attributs `station.depart`, `abonne.domaine` ; statut **ERROR** + `recordException` si échec. Distinct de la ligne 6 : le span porte le statut en erreur et le rattachement au parent, le journal répond à Q3 | span explicite | span HTTP serveur : en erreur seulement pour les 5xx | l'attribut ne reçoit jamais l'adresse ni le mot de passe |
| 6 | Q3 | `ServiceLocations.ouvrir` puis `restituer`, après le retour du dépôt (donc seulement en cas de succès, une seule fois) | `location.ouverte` : `reference`, `station.depart`, `velo`, `abonne.domaine` ; `location.restituee` : `reference`, `station.arrivee`, `duree.minutes`, `montant.centimes` (entier, le montant n'est connu qu'à la restitution) | journal **INFO** structuré, champs typés | **rien** : l'agent ne connaît pas le mot « location » | e-mail -> domaine seul ; `reference` OK en journal/span, **jamais en dimension de métrique** |
| 7 | Q1-Q3 | `frontend/src/app/parc/parc-store.ts`, méthode privée `geste(...)` : enveloppe commune des 4 gestes, donc un seul point pour un span par geste. Elle reçoit un nouveau paramètre : `geste('louer-velo', async () => ...)` | spans `rafraichir-stations`, `louer-velo`, `rendre-velo`, `consulter-rapport` ; journal métier portant le TraceId | span explicite ; journal | rien côté navigateur (pas d'agent Java) | références de location dans le nom du span -> noms constants ; modification non fonctionnelle de la signature |

## Ce que l'agent fournit déjà
Un span HTTP serveur par requête (locations et parc), un span HTTP client pour `ClientParcHttp`, les spans de la couche de données et du pilote JDBC. Donc aucun journal « requête reçue », « appel au parc » ou « durée ».

## Niveaux de journal
- `parc` : tous les refus sont WARN (règles métier, le service fonctionne normalement).
- `locations` : 401/404/409 en WARN ; 503 en ERROR, car le service ne peut pas aboutir à cause de l'autre service (scénario 4).

## Ce que nous décidons de ne pas observer
- Mot de passe, empreinte SHA-256, en-tête Authorization : secrets (§ 5.3).
- Adresse e-mail complète : le domaine suffit.
- Corps des requêtes et réponses : inutile pour Q1-Q3, risque de fuite.
- Une ligne par lecture de stations ou de locations (GET) : bruit, l'agent donne déjà span et durée.
- Un span par méthode des dépôts ou des entités : illisible, JDBC déjà couvert.
- Référence de location en métrique : cardinalité non bornée.
