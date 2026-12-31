// Accès distant centralisé : aucune clé IA dans l'APK.
export class HttpError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}
export const mockMode = () => process.env.MOCK === '1';
export async function ask(input, responseFormat) {
  const key = process.env.GEMINI_API_KEY;
  if (!key) throw new HttpError(503, 'Clé IA absente côté serveur.');
  const model = process.env.GEMINI_MODEL || 'gemini-helium';
  const body = { model, input, store: false };
  if (responseFormat) body.response_format = responseFormat;
  let reply;
  try {
    reply = await fetch(
      'https://generativelanguage.googleapis.com/v1beta/interactions', {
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
    if (reply.status === 429)
      throw new HttpError(429, 'Quota IA atteint. Réessayez plus tard.');
    throw new HttpError(502, 'Service IA : HTTP ' + reply.status);
  }
  const json = await reply.json();
  if (json.status && json.status.toLowerCase() !== 'completed')
    throw new HttpError(502, 'Réponse IA incomplète.');
  const steps = json.steps || [];
  const result = steps.filter(s => s.type === 'model_output')
    .flatMap(s => s.content || [])
    .filter(c => c.type === 'text').map(c => c.text).join('');
  if (typeof result !== 'string' || !result.trim())
    throw new HttpError(502, 'Aucune réponse IA exploitable.');
  return result.trim();
}
