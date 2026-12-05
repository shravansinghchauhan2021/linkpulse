// Plain Node.js load test (no npm install needed). Node 18+.
// Usage: node load.js [--url http://localhost:8080] [--code abc123] [--duration 15] [--concurrency 50]
// If --code is not given, a link is created first.
const http = require('http');
const https = require('https');

const arg = (name, def) => {
  const i = process.argv.indexOf('--' + name);
  return i > -1 ? process.argv[i + 1] : def;
};
const base = new URL(arg('url', 'http://localhost:8080'));
const duration = Number(arg('duration', 15)) * 1000;
const concurrency = Number(arg('concurrency', 50));
const lib = base.protocol === 'https:' ? https : http;
const agent = new lib.Agent({ keepAlive: true, maxSockets: concurrency });

function request(method, path, body) {
  return new Promise((resolve, reject) => {
    const started = process.hrtime.bigint();
    const req = lib.request(
      { host: base.hostname, port: base.port || undefined, path, method, agent,
        headers: body ? { 'Content-Type': 'application/json' } : {} },
      (res) => {
        let data = '';
        res.on('data', (c) => (data += c));
        res.on('end', () => resolve({
          status: res.statusCode, headers: res.headers, data,
          ms: Number(process.hrtime.bigint() - started) / 1e6,
        }));
      });
    req.on('error', reject);
    if (body) req.write(JSON.stringify(body));
    req.end();
  });
}

const pct = (sorted, p) => sorted[Math.min(sorted.length - 1, Math.floor((p / 100) * sorted.length))];

(async () => {
  let code = arg('code', null);
  if (!code) {
    const r = await request('POST', '/api/v1/links', { url: 'https://example.com/load-test' });
    if (r.status !== 201) { console.error('Could not create link:', r.status, r.data); process.exit(1); }
    code = JSON.parse(r.data).code;
  }
  console.log(`Target ${base.origin}/${code}  concurrency=${concurrency}  duration=${duration / 1000}s`);

  const latencies = [];
  const serverMs = [];
  const status = {};
  const cache = {};
  const end = Date.now() + duration;

  async function worker() {
    while (Date.now() < end) {
      try {
        const r = await request('GET', '/' + code);
        latencies.push(r.ms);
        status[r.status] = (status[r.status] || 0) + 1;
        const c = r.headers['x-cache'] || 'none';
        cache[c] = (cache[c] || 0) + 1;
        const st = /dur=([\d.]+)/.exec(r.headers['server-timing'] || '');
        if (st) serverMs.push(Number(st[1]));
      } catch (e) {
        status.error = (status.error || 0) + 1;
      }
    }
  }
  const t0 = Date.now();
  await Promise.all(Array.from({ length: concurrency }, worker));
  const secs = (Date.now() - t0) / 1000;

  latencies.sort((a, b) => a - b);
  serverMs.sort((a, b) => a - b);
  const avg = (a) => (a.reduce((s, x) => s + x, 0) / (a.length || 1)).toFixed(2);
  console.log('\nRequests        :', latencies.length);
  console.log('Throughput      :', (latencies.length / secs).toFixed(0), 'req/s');
  console.log('Status codes    :', JSON.stringify(status), '(302 = success, 429 = rate limited)');
  console.log('X-Cache         :', JSON.stringify(cache));
  console.log('End-to-end ms   : avg', avg(latencies), ' p50', pct(latencies, 50).toFixed(2),
    ' p95', pct(latencies, 95).toFixed(2), ' p99', pct(latencies, 99).toFixed(2));
  console.log('Server-side ms  : avg', avg(serverMs), ' p50', serverMs.length ? pct(serverMs, 50).toFixed(2) : '-',
    ' p95', serverMs.length ? pct(serverMs, 95).toFixed(2) : '-');
})();
