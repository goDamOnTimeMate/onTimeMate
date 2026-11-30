import test from 'node:test';
import assert from 'node:assert/strict';
import worker, { DailyLimit } from '../src/worker.mjs';

function fixture() {
  const values = new Map();
  const storage = { transaction: async action => action({
    get: async key => values.get(key), put: async (key, value) => values.set(key, value),
  }) };
  const limit = new DailyLimit({ storage });
  const env = {
    TMAP_APP_KEY: 'test-key', TMAP_TRANSIT_APP_KEY: 'transit-key',
    DAILY_LIMIT: { idFromName: () => 'shared', get: () => ({
      fetch: (url, init) => limit.fetch(new Request(url, init)),
    }) },
  };
  return { env, values };
}

function request(mode = 'TRANSIT') {
  return new Request('https://relay.example/v1/estimate', { method: 'POST',
    body: JSON.stringify({ mode, startX: 127.02, startY: 37.6, endX: 127.03, endY: 37.61 }) });
}

test('routes each mode to the correct TMAP product and extracts seconds', async () => {
  const { env } = fixture();
  const previous = globalThis.fetch;
  const seen = [];
  globalThis.fetch = async (url, options) => {
    seen.push({ url, key: options.headers.appKey });
    const data = url.includes('/transit/')
      ? { metaData: { plan: { itineraries: [{ totalTime: 889 }] } } }
      : { features: [{ properties: { totalTime: 563 } }] };
    return Response.json(data);
  };
  try {
    for (const mode of ['TRANSIT', 'WALK', 'CAR']) {
      const result = await worker.fetch(request(mode), env);
      assert.equal(result.status, 200);
      assert.equal((await result.json()).seconds, mode === 'TRANSIT' ? 889 : 563);
    }
    assert.deepEqual(seen.map(item => item.key), ['transit-key', 'test-key', 'test-key']);
    assert.ok(seen[0].url.endsWith('/transit/routes/sub'));
  } finally { globalThis.fetch = previous; }
});

test('reserves transit daily quota before requesting provider', async () => {
  const { env } = fixture();
  const previous = globalThis.fetch;
  let calls = 0;
  globalThis.fetch = async () => { calls++; return Response.json({ metaData: { plan: { itineraries: [{ totalTime: 889 }] } } }); };
  try {
    for (let i = 0; i < 10; i++) assert.equal((await worker.fetch(request(), env)).status, 200);
    assert.equal((await worker.fetch(request(), env)).status, 429);
    assert.equal(calls, 10);
  } finally { globalThis.fetch = previous; }
});

test('rejects invalid coordinates without spending quota', async () => {
  const { env, values } = fixture();
  const invalid = new Request('https://relay.example/v1/estimate', { method: 'POST',
    body: JSON.stringify({ mode: 'TRANSIT', startX: -10, startY: 37, endX: 127, endY: 37 }) });
  assert.equal((await worker.fetch(invalid, env)).status, 400);
  assert.equal(values.size, 0);
});
