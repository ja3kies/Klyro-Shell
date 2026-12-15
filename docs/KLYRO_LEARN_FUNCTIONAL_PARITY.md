# Apprendre à auditer la parité fonctionnelle

Deux chemins, une méthode :

- **Apprendre → Coder à la main** : quatre mini-leçons et huit exercices.
- **Apprendre → Coder avec une IA** : les mêmes leçons et exercices, puis un
  prompt réutilisable en clair avec un bouton **Copier le prompt** dans la
  dernière leçon. Aucun assistant ni terminal n’est lancé. Le parcours Manuel
  ne reçoit pas le prompt, y compris dans ses données pédagogiques.

Le parcours apprend à décrire un objectif et des gestes concrets, à épingler
les versions et canaux des deux apps, à inclure refus ou annulation et reprise,
puis à séparer ce que prouvent code, tests, appareil et livraison. Les
priorités s’appuient sur les blocages et le risque pour les données. Un test
d’acceptation décrit le vrai point d’entrée et le résultat observable.

L’atelier utilise un exemple historique, pas une affirmation de compatibilité
actuelle : [Klyro Preview 2213.1 au commit de référence](https://github.com/ja3kies/Klyro-Shell/blob/9f032888b5626424fad43f01dba1091c1717e210/app/src/main/AndroidManifest.xml)
et [le récepteur de fichiers de Termux](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/app/src/main/java/com/termux/app/api/file/FileReceiverActivity.java#L162-L197).
Une candidate testée sur émulateur ne change pas rétroactivement ce que la
Preview installée sait faire. Aucun code de Termux n’est repris ; voir sa
[licence applicative](https://github.com/termux/termux-app/blob/8629e632fcb95da272221be327db653fb24befe9/LICENSE.md).

Chaque parcours a ses propres clés de progression, sans toucher aux IDs déjà
livrés. Les exercices s’évaluent localement et seul un appui explicite sur le
bouton de copie peut placer le prompt dans le presse-papiers Android.
