import test from 'node:test';
import assert from 'node:assert/strict';
import { normalize, handle } from './extract.mjs';

test('deux tâches normalisées', () => {
  const r = normalize({
    tasks: [
      { title: ' Appeler', date: '2027-01-01', time: '14:00' },
      { title: 'Envoyer rapport', date: '2027-02-30', time: '25:00' }
    ]
  });
  assert.equal(r[0].title, 'Appeler');
  assert.equal(r[1].date, '');
  assert.equal(r[1].time, '');
});

test('refuse résultat invalide', () => {
  assert.throws(() => normalize({ tasks: [{ title: '' }] }));
});

test("simulation et changement d'année", async () => {
  process.env.MOCK = '1';
  const r = await handle({
    transcript: 'Exemple fictif',
    language: 'fr',
    zone: 'Africa/Douala',
    reference: '2026-12-31T10:00:00+01:00'
  });
  assert.equal(r.tasks[0].date, '2027-01-01');
  assert.equal(r.tasks.length, 2);
});
