# VoiceTask - groupe de cinq
Android natif (Java/XML), SQLite, serveur local Node.js, IA Gemini.
## Équipe
- Akeh : UI, navigation et personnalisation
- Habiba : enregistrement et transcription par segments
- Kako : extraction IA de plusieurs tâches
- Halima Tou : SQLite, transcriptions et préférences
- Yakawa : socle, rappels, intégration et tests

Version de TP debug : accès serveur uniquement via USB/adb reverse.
Ne jamais publier de clé Gemini, jeton de test, audio ou transcription privée.
Les codes de départ sont des supports pédagogiques assistés par IA.
Chaque membre comprend, adapte, teste et documente sa contribution.

## État du dépôt
Le dépôt historique a été réinitialisé le 26 décembre 2026. La release v1.0 et son APK sont conservés à titre d'archive ; ils ne représentent pas le projet de groupe actuel.
La branche main reste inchangée jusqu'à validation de la version de groupe. Le socle TP 00 est publié sur develop ; il ne contient pas les fonctionnalités des TP 01 à 05.

## Démarrage
- Android Studio : ouvrir le dossier racine du clone après avoir choisi develop.
- Gradle 8.9 (wrapper fourni), AGP 8.7.3, Gradle JDK 17, SDK Android 35, minSdk 26.
- Java / XML, configuration Gradle Groovy. Ne pas modifier ces versions sans accord de l'équipe.
- Node.js 22 LTS ou compatible pour le serveur local.
- Windows PowerShell : `.\gradlew.bat :app:assembleDebug`.
- Sur macOS/Linux : `./gradlew :app:assembleDebug`.

Le serveur démarre par défaut en simulation une fois son fichier .env local préparé à partir de server/.env.example. Générer un jeton local aléatoire (64 caractères hexadécimaux), puis le renseigner dans APP_TOKEN et dans local.properties sous vt.token, sans le partager.
Démarrer depuis la racine : `node --env-file=server/.env server/server.mjs`. Sur Android, établir le tunnel USB : `adb reverse tcp:8787 tcp:8787`. Tester `GET http://127.0.0.1:8787/health` depuis le PC.
Les routes de transcription et d'extraction renvoient 501 jusqu'à intégration de leurs modules. Le mode IA réel, le modèle et le quota devront être validés avec le fournisseur avant utilisation ; pas de promesse de gratuité ni de fonctionnement en ligne.
Ne jamais distribuer un APK debug contenant un jeton local.

Voir [CONTRIBUTING.md](CONTRIBUTING.md) pour le travail en groupe.
