# Tests et validation — VoiceTask (`feature/habiba-voice`)

- **Périmètre** : enregistrement audio par segments (WAV) + transcription par segments (Habiba uniquement).
- **Environnement cible** : Windows PowerShell, JDK 17, Gradle 8.9 (wrapper), Node.js 22 LTS, Android SDK 35 / minSdk 26.
- **Mode serveur** : simulation (`MOCK=1`) par défaut. Aucun appel IA réel requis pour les tests locaux.
- **Sécurité** : aucun jeton, clé API, `.env`, `local.properties`, audio privé ou transcription privée commis.

## Fichiers livrés (périmètre Habiba)

- `app/src/main/java/com/voicetask/app/audio/WavSegmentRecorder.java` : capture micro `AudioRecord` (PCM 16-bit mono, 16 kHz), découpe en segments WAV.
- `app/src/main/java/com/voicetask/app/audio/TranscriptionClient.java` : envoi d'un segment WAV en base64 vers `POST /transcribe` (via `Api` existant).
- `app/src/main/java/com/voicetask/app/audio/SegmentedDictation.java` : orchestration dictée continue (enregistrement + transcription par segments, file d'attente).
- `server/transcribe.mjs` : validation + transcription simulée/réelle (contrat `/transcribe`).
- `server/transcribe.test.mjs` : tests unitaires Node du module de transcription.
- `docs/tests-habiba.md` : ce document.

## Contrat `/transcribe` (côté serveur)

Requête JSON (POST, avec `Authorization: Bearer <APP_TOKEN>`) :
```json
{
  "audioBase64": "<WAV base64>",
  "mimeType": "audio/wav",
  "language": "fr"
}
```

Réponse (200) :
```json
{
  "transcript": "..."
}
```
Le serveur ajoute aussi `"mock": true|false`.

## Tests exécutés

### 1) Tests serveur (Node)
Commande :
```powershell
node --test server/transcribe.test.mjs
```
Résultat : **7/7 tests passent** (validation, refus formats invalides, garde-fou taille, normalisation, MOCK FR/EN).

### 2) Non-régression serveur existante (extract)
Commande :
```powershell
node --test server/extract.test.mjs
```
Résultat : **3/3 tests passent**.

### 3) Compilation Android (debug)
Commande :
```powershell
.\gradlew.bat :app:assembleDebug
```
Résultat : **BUILD SUCCESSFUL**.

## Test manuel recommandé (TP debug, USB)

1. Préparer `server/.env` local depuis `server/.env.example` (ne pas commiter) avec `MOCK=1` et un `APP_TOKEN` hexadécimal 64 caractères.
2. Renseigner le même jeton dans `local.properties` local : `vt.token=<64_hex>` (ne pas commiter).
3. Démarrer le serveur :
   ```powershell
   node --env-file=server/.env server/server.mjs
   ```
4. Vérifier la santé :
   ```powershell
   Invoke-RestMethod http://127.0.0.1:8787/health
   ```
5. Tester la transcription simulée (PowerShell) :
   ```powershell
   $body = @{ audioBase64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("RIFFtestwav")); mimeType = "audio/wav"; language = "fr" } | ConvertTo-Json
   Invoke-RestMethod -Method Post -Uri http://127.0.0.1:8787/transcribe -ContentType "application/json" -Headers @{ Authorization = "Bearer <APP_TOKEN_LOCAL>" } -Body $body
   ```
6. Android USB : `adb reverse tcp:8787 tcp:8787`, puis lancer l'app debug et tester le flux de dictée (branche UI à intégrer par Akeh/Yakawa).

## Limites connues

- Le mode IA réel dépend d'une clé/modèle/quota validés côté serveur (`MOCK=0`) ; le mode par défaut reste la simulation.
- La taille d'un segment est bornée (15 s par défaut) pour rester sous la limite JSON serveur (1,4 Mo).
- L'orchestrateur `SegmentedDictation` fournit la logique métier (record + transcription par segments) ; le branchement UI final revient à l'intégration (Akeh/Yakawa) sans modifier `MainActivity` dans cette PR.
- Les tests Android automatisés de micro réel nécessitent un appareil physique avec permission micro.
