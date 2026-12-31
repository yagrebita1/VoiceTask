# Contribution au projet VoiceTask

Le socle commun est le TP 00. Chaque membre travaille dans Android Studio, sur sa branche et avec son compte GitHub. Les PDF du 30 décembre restent les références pédagogiques.

| Membre | Branche | Périmètre |
|---|---|---|
| Akeh | feature/akeh-ui | UI, navigation, personnalisation |
| Habiba | feature/habiba-voice | WAV, dictée continue, transcription |
| Kako | feature/kako-ai | Extraction IA multi-tâches |
| Halima Tou | feature/halima-storage | SQLite et préférences |
| Yakawa | develop (socle), feature/yakawa-integration (après fusion des quatre PR) | Rappels, sécurité, intégration et tests |

Première récupération (dans un nouveau dossier) :
```powershell
git clone --branch develop https://github.com/yagrebita1/VoiceTask.git
cd VoiceTask
git status
git branch --show-current
```

Se placer sur sa branche (exemple Akeh) :
```powershell
git fetch origin
git switch feature/akeh-ui
```
Si la branche distante n'existe pas encore, partir de develop à jour et utiliser `git switch -c feature/akeh-ui`.

Ouvrir la racine dans Android Studio, synchroniser Gradle et tester avec `.\gradlew.bat :app:assembleDebug`. Les membres créent uniquement les fichiers de leur TP, selon les contrats communs. Les MainActivity temporaires de test ne doivent pas être fusionnées par erreur.

Avant chaque commit : git status, git diff, tests, puis git add avec les chemins des fichiers modifiés, git commit et git push -u origin NOM_DE_BRANCHE.
Créer une Pull Request vers develop, pas main. Indiquer les tests passés, les limites et préparer une démonstration. Faire relire les modifications de contrats communs. Le responsable valide les merges après test. Aucune réécriture de l'historique ; aucune clé, jeton, audio ou transcription privée dans Git.

Yakawa créera sa branche feature/yakawa-integration depuis develop actualisée après fusion des quatre PR.

Une fois toutes les fonctionnalités intégrées et testées, une PR develop -> main publiera la version de groupe.
