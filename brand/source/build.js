// Draws brand/banner.png and brand/banner.gif from a fresh run of this service. See README.md here.
const fs = require('fs');
const http = require('http');
const path = require('path');
const { execFileSync, spawn } = require('child_process');
const puppeteer = require('puppeteer-core');

const HERE = __dirname;
const ROOT = path.join(HERE, '../..');
const OUT = path.join(HERE, 'out');
const W = 1600;
const H = 800;
const KEY = 'made-up-key';
const CHAT_MODEL = 'gpt-5.6-terra';
const CHAT = '/v1/chat/completions';
const IMAGES = '/v1/images/generations';

const json = value => ({ type: 'application/json', body: value });
const text = value => ({ type: 'text/plain', body: value });
const messages = list => '[\n' + list.map(([role, content]) => `  ${JSON.stringify({ role, content })}`).join(',\n') + '\n]';

// `calls` is the OpenAI path the service must call for the request to count as taken.
const ITEMS = [
  { label: 'Send a message', caption: 'Plain text, or a completion request as JSON', requests: [
    { path: 'sendMessage', calls: CHAT, ...text('Explain recursion in one sentence.') },
    { path: 'sendChatRequest', calls: CHAT,
      ...json('{\n  "prompt": "Name a sorting algorithm.",\n  "max_tokens": 50\n}') },
  ] },
  { label: 'Continue a chat', caption: 'Every request carries the conversation so far', requests: [
    { path: 'multiChat', calls: CHAT, ...json(messages([
      ['user', 'What is a stack?'], ['assistant', 'A last in, first out list.'], ['user', 'And a queue?']])) },
    { path: 'multiChatRequest', calls: CHAT,
      ...json(`{\n  "model": "${CHAT_MODEL}",\n  "messages": [{ "role": "user", "content": "Hi" }]\n}`) },
  ] },
  { label: 'Make an image', caption: 'A prompt alone, or with a count, size and format', requests: [
    { path: 'generateImage', calls: IMAGES, ...text('A lighthouse at dusk, in watercolor') },
    { path: 'generateImages?prompt=A%20lighthouse&n=2&size=LARGE&format=BASE64', calls: IMAGES },
  ] },
];

// Answers just enough for the service to finish a request. Nothing it says reaches the banner.
function standIn(seen) {
  const answers = {
    [CHAT]: { choices: [{ message: { role: 'assistant', content: '-' } }] },
    [IMAGES]: { data: [{ b64_json: '-' }] },
  };
  return http.createServer((req, res) => {
    let body = '';
    req.on('data', chunk => { body += chunk; }).on('end', () => {
      seen.push({ path: req.url, authorization: req.headers.authorization, model: JSON.parse(body).model });
      res.writeHead(answers[req.url] ? 200 : 404, { 'content-type': 'application/json' });
      res.end(JSON.stringify(answers[req.url] || {}));
    });
  });
}

function startService(openai) {
  // Only these variables reach the service, so a real key in the builder's shell cannot.
  const env = { PATH: process.env.PATH, HOME: process.env.HOME, CHATGPT_API_KEY: KEY };
  const java = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin/java') : 'java';
  const child = spawn(java, ['-jar', path.join(ROOT, 'target/ChatGPTService.jar'),
    '--server.address=127.0.0.1', '--server.port=0',
    `--chatgpt.multi.url=${openai}${CHAT}`,
    `--chatgpt.image.url=${openai}${IMAGES}`], { cwd: OUT, env, stdio: ['ignore', 'pipe', 'inherit'] });
  const port = new Promise((resolve, reject) => {
    let log = '';
    const timer = setTimeout(() => reject(new Error('The service did not start:\n' + log)), 60000);
    child.stdout.on('data', chunk => {
      log += chunk;
      const started = log.match(/Tomcat started on port (\d+)/);
      if (started) { clearTimeout(timer); resolve(Number(started[1])); }
    });
    child.on('exit', code => { clearTimeout(timer); reject(new Error(`The service exited with ${code}:\n${log}`)); });
  });
  return { child, port };
}

async function runService() {
  execFileSync('mvn', ['-B', '-q', '-DskipTests', 'clean', 'package'], { cwd: ROOT, stdio: 'inherit' });
  const seen = [];
  const server = standIn(seen);
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  const service = startService(`http://127.0.0.1:${server.address().port}`);
  try {
    const port = await service.port;
    console.log(`Service listening on 127.0.0.1:${port}`);
    for (const request of ITEMS.flatMap(item => item.requests)) {
      const url = `http://127.0.0.1:${port}/api/v1/chatgpt/${request.path}`;
      const before = seen.length;
      const res = await fetch(url, {
        method: 'POST', body: request.body, headers: request.type ? { 'content-type': request.type } : {} });
      const call = seen[before];
      const model = request.calls !== CHAT || call?.model === CHAT_MODEL;
      if (!res.ok || call?.path !== request.calls || call.authorization !== `Bearer ${KEY}` || !model) {
        throw new Error(`${request.path} was not taken (status ${res.status}); the banner would be wrong.`);
      }
      console.log(`Taken: POST /api/v1/chatgpt/${request.path}`);
    }
  } finally {
    service.child.kill();
    server.close();
  }
}

const esc = s => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const span = (cls, s) => `<span class="${cls}">${esc(s)}</span>`;

// The long query of generateImages is broken at each parameter so it reads in the window.
const lines = ({ path: address, type, body }) => {
  const [route, query] = address.split('?');
  return [
    span('hi', 'POST') + esc(` /api/v1/chatgpt/${route}`),
    ...(query ? query.split('&').map((p, i) => span('or', `  ${i ? '&' : '?'}${p}`)) : []),
    ...(type ? [span('dim', `Content-Type: ${type}`)] : []),
    ...(body ? body.split('\n').map(l => span('or', l)) : []),
  ];
};

const font = f => `data:font/woff2;base64,${fs.readFileSync(require.resolve(f)).toString('base64')}`;
const avatar = () => `data:image/png;base64,${fs.readFileSync(path.join(HERE, 'avatar.png')).toString('base64')}`;

const css = () => `
@font-face{font-family:LibreFranklin;src:url(data:font/ttf;base64,${fs.readFileSync(path.join(HERE, 'LibreFranklin.ttf')).toString('base64')});font-weight:100 900}
@font-face{font-family:GM;src:url(${font('@fontsource-variable/geist-mono/files/geist-mono-latin-wght-normal.woff2')});font-weight:100 900}
*{box-sizing:border-box;margin:0;padding:0;font-variant-ligatures:none}
body{width:${W}px;height:${H}px;background:#FFCDB8;color:#17121F;font-family:LibreFranklin;overflow:hidden;position:relative;-webkit-font-smoothing:antialiased}
.frame{position:absolute;inset:0;border:4px solid #17121F}
.left{position:absolute;left:56px;top:48px;width:392px;bottom:108px}
.org{display:flex;align-items:center;gap:20px;font-size:22px;font-weight:500}
.org img{width:58px;height:58px;display:block;margin:-7px}
.name{font-size:46px;font-weight:800;letter-spacing:-.035em;line-height:1.08;margin-top:22px;white-space:nowrap}
.sub{font-size:26px;line-height:1.25;color:#17121F;margin-top:12px;text-wrap:balance}
.rule{height:4px;background:#17121F;margin:22px 0 18px}
.item{height:62px;display:flex;align-items:center;font-size:31px;font-weight:500;color:#17121F;padding-left:20px;margin-left:-4px;white-space:nowrap}
.item.on{background:#5145DD;color:#fff;font-weight:700;box-shadow:inset 0 0 0 4px #17121F}
.win{position:absolute;left:484px;top:40px;width:1076px;height:644px;overflow:hidden;background:#17121F}
.bar{height:60px;display:flex;align-items:center;padding:0 28px;font:500 23px GM;border-bottom:2px solid #3B3366;color:#fff;white-space:pre}
.bar b{color:#A79FF8;font-weight:600;margin-right:14px}
.mono{padding:22px 24px;font:400 21.8px/35px GM;white-space:pre-wrap;overflow-wrap:anywhere;color:#EDEAFB}
.dim{color:#9A93BE}.hi{color:#A79FF8}.or{color:#F0A37E}
.entry{position:absolute;left:56px;bottom:48px;display:flex}
.entry i{width:46px;height:46px;margin:0 -4px 0 0;border:4px solid #17121F;background:#fff;font:800 29px/38px LibreFranklin;text-align:center}
.entry i:last-child{background:linear-gradient(#fff,#fff) 50% 78%/52% 4px no-repeat #5145DD}
.cap{position:absolute;left:484px;width:1076px;top:706px;text-align:center;font-size:31px;font-weight:500;letter-spacing:-.005em;white-space:nowrap}
`;

const html = (i, shown) => {
  const all = ITEMS[i].requests.flatMap((r, n) => [...(n ? [''] : []), ...lines(r)]);
  return `<!doctype html><meta charset="utf-8"><style>${css()}</style>
<div class="frame"></div>
<div class="left"><div class="org"><img src="${avatar()}">Daily Coding Problem</div>
<div class="name">ChatGPT Service</div><div class="sub">A Spring Boot API in front of OpenAI</div><div class="rule"></div>
${ITEMS.map((x, j) => `<div class="item${j === i ? ' on' : ''}">${x.label}</div>`).join('')}</div><div class="entry"><i>C</i><i>H</i><i>A</i><i>T</i><i>G</i><i>P</i><i></i></div>
<div class="win"><div class="bar"><b>›</b>Requests it takes</div>
<div class="mono">${all.slice(0, Math.ceil(all.length * shown)).join('\n')}</div></div>
<div class="cap">${ITEMS[i].caption}</div>`;
};

async function draw() {
  let seconds = 0;
  const browser = await puppeteer.launch({ executablePath: process.env.CHROME, headless: 'shell', args: ['--hide-scrollbars'] });
  try {
    const page = await browser.newPage();
    await page.setViewport({ width: W, height: H });
    const shot = async (i, shown, name) => {
      await page.setContent(html(i, shown), { waitUntil: 'load' });
      await page.evaluate(() => document.fonts.ready);
      const clipped = await page.evaluate(() => {
        const box = s => document.querySelector(s).getBoundingClientRect();
        const wide = [...document.querySelectorAll('.name,.item,.cap,.bar')].some(e => e.scrollWidth > e.clientWidth);
        return wide || box('.mono').bottom > box('.win').bottom;
      });
      if (clipped) throw new Error(`Banner state ${i} does not fit.`);
      await page.screenshot({ path: path.join(OUT, name) });
    };
    await shot(0, 1, 'banner.png');
    let list = '';
    let frame = 0;
    for (let i = 0; i < ITEMS.length; i++) {
      for (const [shown, duration] of [[0.15, 0.35], [0.45, 0.3], [0.75, 0.3], [1, 2.8]]) {
        const name = `${String(frame++).padStart(3, '0')}.png`;
        await shot(i, shown, name);
        list += `file '${name}'\nduration ${duration}\n`;
        seconds += duration;
      }
    }
    // The concat demuxer ignores the last duration unless the last frame is listed again.
    list += `file '${String(frame - 1).padStart(3, '0')}.png'\n`;
    fs.writeFileSync(path.join(OUT, 'list.txt'), list);
  } finally {
    await browser.close();
  }
  execFileSync('ffmpeg', ['-y', '-loglevel', 'error', '-f', 'concat', '-i', path.join(OUT, 'list.txt'), '-vf',
    'fps=10,split[a][b];[a]palettegen=max_colors=96:stats_mode=diff[p];[b][p]paletteuse=dither=none:diff_mode=rectangle',
    // Without -t the repeated last frame holds the last view longer than the others.
    '-t', String(seconds), '-loop', '0', path.join(OUT, 'banner.gif')], { stdio: 'inherit' });
}

async function main() {
  if (!process.env.CHROME) throw new Error('Set CHROME to a Chrome or chrome-headless-shell executable.');
  fs.rmSync(OUT, { recursive: true, force: true });
  fs.mkdirSync(OUT);
  await runService();
  await draw();
  // Copied last, so a run that stops early leaves the committed pictures as they were.
  for (const file of ['banner.png', 'banner.gif']) fs.copyFileSync(path.join(OUT, file), path.join(ROOT, 'brand', file));
  console.log('Wrote brand/banner.png and brand/banner.gif');
}

main().catch(e => { console.error(e.message); process.exit(1); });
