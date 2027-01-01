# Tests et validation — VoiceTask (`feature/kako-ai`)

- **Environnement** : Windows 11, OpenJDK 17.0.2, Gradle 8.9, Node.js v26.15.1
- **Mode serveur** : simulation (`MOCK=1`), port `8787` (`127.0.0.1`)
- **Authentification** : jeton hexadécimal 64 caractères (`APP_TOKEN` dans `server/.env`, `vt.token` dans `local.properties`, tous deux exclus via `.gitignore`)

## Incidents corrigés
1. `APP_TOKEN` invalide au démarrage (`Error: APP_TOKEN : 64 caractères hexadécimaux requis.`) : suppression d'un `S` résiduel en fin de jeton dans `server/.env`.

## Résultats HTTP
| Endpoint | Auth | Résultat |
| --- | --- | --- |
| `GET /health` | Aucune | `ok=True`, `mock=True` |
| `POST /extract` | `Bearer <APP_TOKEN>` | `mock=True`, 2 tâches (`2027-01-01 14:00`, `2027-01-02 09:00`) |
| `POST /extract` | Aucune | `401 Non autorisé` |
