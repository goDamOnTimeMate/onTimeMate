const modes = {
  TRANSIT: { path: '/transit/routes/sub', key: 'TMAP_TRANSIT_APP_KEY', daily: 10 },
  WALK: { path: '/tmap/routes/pedestrian?version=1', key: 'TMAP_APP_KEY', daily: 100 },
  CAR: { path: '/tmap/routes?version=1', key: 'TMAP_APP_KEY', daily: 100 },
};

const json = (data, status = 200) => new Response(JSON.stringify(data), {
  status, headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store' },
});

function coordinates(body) {
  for (const [name, min, max] of [['startX', 124, 132], ['endX', 124, 132],
    ['startY', 33, 39.5], ['endY', 33, 39.5]]) {
    if (typeof body[name] !== 'number' || !Number.isFinite(body[name]) || body[name] < min || body[name] > max) return false;
  }
  return true;
}

function duration(mode, data) {
  if (mode === 'TRANSIT') return data?.metaData?.plan?.itineraries?.[0]?.totalTime;
  return data?.features?.find(item => Number(item?.properties?.totalTime) > 0)?.properties?.totalTime;
}

export class DailyLimit {
  constructor(state) { this.state = state; }

  async fetch(request) {
    const { mode, day } = await request.json();
    const key = `${day}:${mode}`;
    const count = await this.state.storage.transaction(async transaction => {
      const used = (await transaction.get(key)) ?? 0;
      if (used >= modes[mode].daily) return null;
      await transaction.put(key, used + 1);
      return used + 1;
    });
    return count === null ? json({ error: 'QUOTA' }, 429) : json({ count });
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname === '/health' && request.method === 'GET') return json({ ok: true });
    if (url.pathname !== '/v1/estimate' || request.method !== 'POST') return json({ error: 'NOT_FOUND' }, 404);
    let body;
    try { body = await request.json(); } catch { return json({ error: 'INVALID_JSON' }, 400); }
    const mode = modes[body?.mode];
    if (!mode || !coordinates(body)) return json({ error: 'INVALID_ROUTE' }, 400);
    const key = env[mode.key];
    if (!key) return json({ error: 'NOT_CONFIGURED' }, 503);

    // Reserve before calling TMAP: even unsuccessful provider requests can consume its quota.
    const day = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul', year: 'numeric',
      month: '2-digit', day: '2-digit' }).format(new Date());
    const limit = env.DAILY_LIMIT.get(env.DAILY_LIMIT.idFromName('shared'));
    const reservation = await limit.fetch('https://limit.internal/', {
      method: 'POST', body: JSON.stringify({ mode: body.mode, day }),
    });
    if (!reservation.ok) return json({ error: 'QUOTA' }, 429);

    const payload = { startX: String(body.startX), startY: String(body.startY),
      endX: String(body.endX), endY: String(body.endY) };
    if (body.mode === 'TRANSIT') Object.assign(payload, { count: 1, format: 'json' });
    if (body.mode === 'WALK') Object.assign(payload, { startName: '출발', endName: '도착',
      reqCoordType: 'WGS84GEO', resCoordType: 'WGS84GEO' });
    if (body.mode === 'CAR') Object.assign(payload, { reqCoordType: 'WGS84GEO',
      resCoordType: 'WGS84GEO', totalValue: 2 });
    try {
      const response = await fetch(`https://apis.openapi.sk.com${mode.path}`, {
        method: 'POST', headers: { appKey: key, accept: 'application/json',
          'content-type': 'application/json' }, body: JSON.stringify(payload),
        signal: AbortSignal.timeout(7000),
      });
      if (response.status === 429) return json({ error: 'QUOTA' }, 429);
      if (response.status === 401 || response.status === 403) return json({ error: 'MAP_ACCESS' }, 403);
      if (!response.ok) return json({ error: 'PROVIDER_FAILURE' }, 502);
      const seconds = Number(duration(body.mode, await response.json()));
      return Number.isFinite(seconds) && seconds > 0 ? json({ seconds }) : json({ error: 'NO_RESULT' }, 404);
    } catch { return json({ error: 'PROVIDER_FAILURE' }, 502); }
  },
};
