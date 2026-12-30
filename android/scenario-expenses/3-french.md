Both applications are now translated into French. When their language is French:

- The content descriptions are `Libellé`, `Montant`, `Personnes`, and `Supprimer ` followed by the label.
- The texts are `Ajouter`, `Total : 20,30 €`, `Partager`, `Chacun paie 3,34 €` and `Montant ou nombre invalide` instead of `Invalid`.
- The amounts are shown with a comma, as `12,50 €`.

In any other language, they are in English, as before. In every language, an amount can be typed with a comma or with a point. The expenses recorded in a language are right in the other one.

Cover the rules with unit tests, make all tests pass, and put the debug APKs of both applications in `dist` again.
