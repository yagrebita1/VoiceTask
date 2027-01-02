import test from 'node:test';
import assert from 'node:assert/strict';
import { validateBody, normalizeTranscript, handle } from './transcribe.mjs';

const VALID_AUDIO = Buffer.from('RIFFtestwav').toString('base64');

test('validateBody accepte un segment WAV valide', () => {
  const data = validateBody({
    audioBase64: VALID_AUDIO,
    mimeType: 'audio/wav',
    language: 'fr'
  });
  assert.equal(data.language, 'fr');
  assert.equal(data.mimeType, 'audio/wav');
  assert.equal(data.audioBase64, VALID_AUDIO);
});

test('validateBody refuse les champs invalides', () => {
  assert.throws(() => validateBody(null), /Corps JSON invalide/);
  assert.throws(() => validateBody({}), /Segment audio manquant/);
  assert.throws(() => validateBody({ audioBase64: VALID_AUDIO, mimeType: 'audio/mp3', language: 'fr' }), /Format audio invalide/);
  assert.throws(() => validateBody({ audioBase64: VALID_AUDIO, mimeType: 'audio/wav', language: 'de' }), /Langue invalide/);
  assert.throws(() => validateBody({ audioBase64: '!!!', mimeType: 'audio/wav', language: 'fr' }), /Audio base64 invalide/);
});

test('validateBody refuse un audio trop grand', () => {
  const big = 'A'.repeat(1_200_001);
  assert.throws(() => validateBody({ audioBase64: big, mimeType: 'audio/wav', language: 'fr' }), /trop grand/);
});

test('normalizeTranscript accepte un texte valide ou vide', () => {
  assert.deepEqual(normalizeTranscript({ transcript: '  Bonjour  ' }), { transcript: 'Bonjour' });
  assert.deepEqual(normalizeTranscript({ transcript: '' }), { transcript: '' });
});

test('normalizeTranscript refuse une réponse invalide', () => {
  assert.throws(() => normalizeTranscript({ transcript: 123 }), /Réponse de transcription invalide/);
  assert.throws(() => normalizeTranscript({ transcript: 'x'.repeat(20001) }), /Transcription trop longue/);
});

test('handle en mode MOCK retourne une transcription FR déterministe', async () => {
  process.env.MOCK = '1';
  const r = await handle({
    audioBase64: VALID_AUDIO,
    mimeType: 'audio/wav',
    language: 'fr'
  });
  assert.equal(typeof r.transcript, 'string');
  assert.ok(r.transcript.length > 0);
  assert.match(r.transcript.toLowerCase(), /client/);
});

test('handle en mode MOCK retourne une transcription EN déterministe', async () => {
  process.env.MOCK = '1';
  const r = await handle({
    audioBase64: VALID_AUDIO,
    mimeType: 'audio/wav',
    language: 'en'
  });
  assert.equal(typeof r.transcript, 'string');
  assert.match(r.transcript.toLowerCase(), /client/);
});
