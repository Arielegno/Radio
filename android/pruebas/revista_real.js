// Abre la Revista publicada (datos reales) en un teléfono y una computadora: capturas y errores.
const { chromium } = require('playwright');
const fs = require('fs');
(async () => {
  const b = await chromium.launch(); const informe = [];
  for (const [w, h, n] of [[390, 844, 'telefono'], [1366, 800, 'compu']]) {
    const ctx = await b.newContext({ viewport: { width: w, height: h }, locale: 'es-419', isMobile: w < 500 });
    const pg = await ctx.newPage(); const err = [];
    pg.on('pageerror', e => err.push('ERROR: ' + e.message));
    pg.on('console', m => { if (m.type() === 'error') err.push('consola: ' + m.text().slice(0, 200)); });
    pg.on('response', r => { if (/supabase/.test(r.url()) && r.status() >= 400) err.push(`servidor ${r.status()}: ${r.url().split('/rest/v1/')[1] || r.url()}`.slice(0, 220)); });
    await pg.goto('https://arielegno.github.io/Radio/#revista', { waitUntil: 'load' }); await pg.waitForTimeout(8000);
    await pg.screenshot({ path: `${n}-1-inicio.png` });
    for (const [i, act] of ['sec', 'sec', 'sec', 'profile'].entries()) {
      const els = await pg.$$(`[data-act="${act}"]:visible`); if (!els.length) continue;
      await els[Math.min(i + 1, els.length - 1)].click().catch(() => {}); await pg.waitForTimeout(3500);
      await pg.screenshot({ path: `${n}-${i + 2}-${act}.png` });
    }
    const texto = await pg.evaluate(() => document.body.innerText.slice(0, 400));
    informe.push(`== ${n}: ${err.length} errores`, ...[...new Set(err)], 'Texto: ' + texto.replace(/\s+/g, ' ').slice(0, 300));
    await ctx.close();
  }
  await b.close(); fs.writeFileSync('revista-real.txt', informe.join('\n')); console.log(informe.join('\n'));
})();
