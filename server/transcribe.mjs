import { HttpError, mockMode } from './ai.mjs';

const MAX_AUDIO_BASE64_LENGTH = 1_200_000; // garde-fou sous la limite JSON serveur (1.4 Mo)

function normalizeText(value) {
  if (typeof value !== 'string') return '';
  return value.trim();
}

export function validateBody(body) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    throw new HttpError(400, 'Corps JSON invalide.');
  }

  const audioBase64 = body.audioBase64;
  const mimeType = body.mimeType;
  const language = body.language;

  if (typeof audioBase64 !== 'string' || !audioBase64.trim()) {
    throw new HttpError(400, 'Segment audio manquant.');
  }
  if (audioBase64.length > MAX_AUDIO_BASE64_LENGTH) {
    throw new HttpError(413, 'Segment audio trop grand.');
  }
  // Validation base64 simple (évite d'envoyer des données manifestement invalides).
  if (!/^[A-Za-z0-9+/=\r\n]+$/.test(audioBase64)) {
    throw new HttpError(400, 'Audio base64 invalide.');
  }

  if (mimeType !== 'audio/wav') {
    throw new HttpError(400, 'Format audio invalide (audio/wav attendu).');
  }

  if (language !== 'fr' && language !== 'en') {
    throw new HttpError(400, 'Langue invalide (fr ou en).');
  }

  return { audioBase64, mimeType, language };
}

export function normalizeTranscript(result) {
  const transcript = normalizeText(result?.transcript);
  // Une transcription vide est possible (silence), mais le type doit être valide.
  if (typeof result?.transcript !== 'string') {
    throw new HttpError(502, 'Réponse de transcription invalide.');
  }
  if (transcript.length > 20000) {
    throw new HttpError(502, 'Transcription trop longue.');
  }
  return { transcript };
}

async function transcribeWithGemini({ audioBase64, mimeType, language }) {
  // Mode réel : appel direct à l'API Interactions (multimodal). La clé reste côté serveur.
  const key = process.env.GEMINI_API_KEY;
  if (!key) throw new HttpError(503, 'Clé IA absente côté serveur.');
  const model = process.env.GEMINI_MODEL || 'gemini-helium';

  const instruction = language === 'fr'
    ? 'Transcris fidèlement cet audio en français. Réponds uniquement avec le texte transcrit, sans commentaire.'
    : 'Transcribe this audio faithfully in English. Reply only with the transcript text, no commentary.';

  const body = {
    model,
    input: [
      {
        role: 'user',
        content: [
          { type: 'text', text: instruction },
          { type: 'inline_data', mime_type: mimeType, data: audioBase64 }
        ]
      }
    ],
    store: false
  };

  let reply;
  try {
    reply = await fetch('https://generativelanguage.googleapis.com/v1beta/interactions', {
      method: 'POST',
      headers: {
        'x-goog-api-key': key,
        'Content-Type': 'application/json',
        'Api-Revision': '2026-05-20'
      },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(75000)
    });
  } catch {
    throw new HttpError(503, 'Service IA inaccessible. Réessayez.');
  }

  if (!reply.ok) {
    if (reply.status === 429) {
      throw new HttpError(429, 'Quota IA atteint. Réessayez plus tard.');
    }
    throw new HttpError(502, 'Service IA : HTTP ' + reply.status);
  }

  const json = await reply.json();
  if (json.status && json.status.toLowerCase() !== 'completed') {
    throw new HttpError(502, 'Réponse IA incomplète.');
  }
  const steps = json.steps || [];
  const text = steps
    .filter(s => s.type === 'model_output')
    .flatMap(s => s.content || [])
    .filter(c => c.type === 'text')
    .map(c => c.text)
    .join('')
    .trim();

  if (typeof text !== 'string') {
    throw new HttpError(502, 'Aucune réponse IA exploitable.');
  }
  return { transcript: text };
}

export async function handle(body) {
  const data = validateBody(body);

  if (mockMode()) {
    // Simulation déterministe : permet de tester le flux Android/serveur sans clé IA.
    const fake = data.language === 'fr'
      ? 'Rappelle-moi d\'appeler le client demain à 14 heures.'
      : 'Remind me to call the client tomorrow at 2 PM.';
    return { transcript: fake };
  }

  try {
    return normalizeTranscript(await transcribeWithGemini(data));
  } catch (e) {
    if (e instanceof HttpError) throw e;
    throw new HttpError(502, 'Transcription IA non valide.');
  }
}
