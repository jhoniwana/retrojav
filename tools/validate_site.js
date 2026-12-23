#!/usr/bin/env node
/* Validate the data-driven catalog and referenced static files.
 * Usage: node tools/validate_site.js
 */
'use strict';
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const appPath = path.join(root, 'assets', 'app.js');
const src = fs.readFileSync(appPath, 'utf8');
const start = src.indexOf('const GAMES = [');
const end = src.indexOf('\n];', start);
if (start < 0 || end < 0) {
  console.error('GAMES array not found in assets/app.js');
  process.exit(1);
}
const SITE = '';
const GAMES = eval(src.slice(start, end + 3) + '\nGAMES;');

function pngSize(file) {
  const b = fs.readFileSync(file);
  if (b.length < 24 || b.toString('ascii', 1, 4) !== 'PNG') return null;
  return { w: b.readUInt32BE(16), h: b.readUInt32BE(20) };
}

const errors = [];
const seenUrls = new Set();
const seenNames = new Set();
const required = ['name', 'url', 'desc', 'genre', 'res', 'aspect', 'cover', 'icon', 'controls'];

GAMES.forEach((g, i) => {
  const label = `GAMES[${i}] ${g.name || '(unnamed)'}`;
  for (const k of required) {
    if (!g[k] || typeof g[k] !== 'string') errors.push(`${label}: missing ${k}`);
  }
  if (g.url) {
    if (!/^games\/[a-z0-9-]+\.html$/.test(g.url)) errors.push(`${label}: unexpected url ${g.url}`);
    if (seenUrls.has(g.url)) errors.push(`${label}: duplicate url ${g.url}`);
    seenUrls.add(g.url);
    if (!fs.existsSync(path.join(root, g.url))) errors.push(`${label}: missing file ${g.url}`);
  }
  if (g.name) {
    if (seenNames.has(g.name)) errors.push(`${label}: duplicate name`);
    seenNames.add(g.name);
  }
  if (g.cover) {
    const coverPath = path.join(root, g.cover);
    if (!fs.existsSync(coverPath)) errors.push(`${label}: missing cover ${g.cover}`);
    else {
      const size = pngSize(coverPath);
      if (!size) errors.push(`${label}: cover is not a PNG: ${g.cover}`);
      else if (size.w * 4 !== size.h * 3) errors.push(`${label}: cover should be 3:4 (got ${size.w}x${size.h}): ${g.cover}`);
    }
  }
  if (g.aspect && !['3 / 4', '4 / 3'].includes(g.aspect)) {
    errors.push(`${label}: aspect should be "3 / 4" or "4 / 3"`);
  }
  if (g.source && !/^https?:\/\//.test(g.source)) {
    errors.push(`${label}: source should be an http(s) URL`);
  }
});

for (const f of ['index.html', 'star.html', '404.html', 'LEGAL.md', 'LICENSE', 'DEVLOG.md', 'site.webmanifest', 'sitemap.xml', 'robots.txt', 'assets/og-image.png', 'docs/screenshots/hero.png']) {
  if (!fs.existsSync(path.join(root, f))) errors.push(`missing root file ${f}`);
}

if (errors.length) {
  console.error(`validate_site: ${errors.length} error(s)`);
  for (const e of errors) console.error(' - ' + e);
  process.exit(1);
}
console.log(`validate_site: OK — ${GAMES.length} games, all URLs/covers/root files present`);
