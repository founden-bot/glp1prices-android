// The Google Play pictures: node render.mjs <dir of raw screens> <out dir>
import { createRequire } from "node:module";
import { readFileSync, mkdirSync, existsSync } from "node:fs";
const require = createRequire(process.env.HOME + "/.founden-tools/node_modules/");
const { chromium } = require("playwright");
const [raw, out] = process.argv.slice(2);
mkdirSync(out, { recursive: true });
const DROP = "M31.76 10.56L32 10.55L32.24 10.56L32.47 10.6L32.7 10.65L32.92 10.73L33.13 10.83L33.33 10.95L33.52 11.09L33.7 11.25L33.86 11.43L34 11.62L45.16 29.76L45.42 30.2L45.67 30.64L45.9 31.09L46.12 31.55L46.32 32.02L46.51 32.49L46.68 32.97L46.83 33.45L46.97 33.94L47.1 34.43L47.2 34.93L47.29 35.43L47.37 35.93L47.43 36.43L47.47 36.94L47.49 37.44L47.5 37.95L47.49 38.46L47.47 38.96L47.43 39.47L47.37 39.97L47.29 40.47L47.2 40.97L47.1 41.47L46.97 41.96L46.83 42.45L46.68 42.93L46.51 43.41L46.32 43.88L46.12 44.35L45.9 44.81L45.67 45.26L45.42 45.7L45.16 46.14L44.89 46.56L44.6 46.98L44.3 47.39L43.98 47.78L43.65 48.17L43.31 48.55L42.96 48.91L42.6 49.26L42.22 49.6L41.83 49.93L41.44 50.25L41.03 50.55L40.61 50.84L40.19 51.11L39.75 51.37L39.31 51.62L38.86 51.85L38.4 52.07L37.93 52.27L37.46 52.46L36.98 52.63L36.5 52.78L36.01 52.92L35.52 53.05L35.02 53.15L34.52 53.24L34.02 53.32L33.52 53.38L33.01 53.42L32.51 53.44L32 53.45L31.49 53.44L30.99 53.42L30.48 53.38L29.98 53.32L29.48 53.24L28.98 53.15L28.48 53.05L27.99 52.92L27.5 52.78L27.02 52.63L26.54 52.46L26.07 52.27L25.6 52.07L25.14 51.85L24.69 51.62L24.25 51.37L23.81 51.11L23.39 50.84L22.97 50.55L22.56 50.25L22.17 49.93L21.78 49.6L21.4 49.26L21.04 48.91L20.69 48.55L20.35 48.17L20.02 47.78L19.7 47.39L19.4 46.98L19.11 46.56L18.84 46.14L18.58 45.7L18.33 45.26L18.1 44.81L17.88 44.35L17.68 43.88L17.49 43.41L17.32 42.93L17.17 42.45L17.03 41.96L16.9 41.47L16.8 40.97L16.71 40.47L16.63 39.97L16.57 39.47L16.53 38.96L16.51 38.46L16.5 37.95L16.51 37.44L16.53 36.94L16.57 36.43L16.63 35.93L16.71 35.43L16.8 34.93L16.9 34.43L17.03 33.94L17.17 33.45L17.32 32.97L17.49 32.49L17.68 32.02L17.88 31.55L18.1 31.09L18.33 30.64L18.58 30.2L18.84 29.76L30 11.62L30.14 11.43L30.3 11.25L30.48 11.09L30.67 10.95L30.87 10.83L31.08 10.73L31.3 10.65L31.53 10.6ZM36.39 28.74L36.4 28.45L36.39 28.16L36.36 27.88L36.32 27.59L36.25 27.31L36.17 27.04L36.07 26.77L35.95 26.5L35.81 26.25L35.66 26.01L35.49 25.77L35.31 25.55L35.11 25.34L34.9 25.14L34.68 24.96L34.44 24.79L34.2 24.64L33.95 24.5L33.68 24.38L33.41 24.28L33.14 24.2L32.86 24.13L32.57 24.09L32.29 24.06L32 24.05L31.71 24.06L31.43 24.09L31.14 24.13L30.86 24.2L30.59 24.28L30.32 24.38L30.05 24.5L29.8 24.64L29.56 24.79L29.32 24.96L29.1 25.14L28.89 25.34L28.69 25.55L28.51 25.77L28.34 26.01L28.19 26.25L28.05 26.5L27.93 26.77L27.83 27.04L27.75 27.31L27.68 27.59L27.64 27.88L27.61 28.16L27.6 28.45L27.61 28.74L27.64 29.02L27.68 29.31L27.75 29.59L27.83 29.86L27.93 30.13L28.05 30.4L28.19 30.65L28.34 30.89L28.51 31.13L28.69 31.35L28.89 31.56L29.1 31.76L29.32 31.94L29.56 32.11L29.8 32.26L30.05 32.4L30.32 32.52L30.59 32.62L30.86 32.7L31.14 32.77L31.43 32.81L31.71 32.84L32 32.85L32.29 32.84L32.57 32.81L32.86 32.77L33.14 32.7L33.41 32.62L33.68 32.52L33.95 32.4L34.2 32.26L34.44 32.11L34.68 31.94L34.9 31.76L35.11 31.56L35.31 31.35L35.49 31.13L35.66 30.89L35.81 30.65L35.95 30.4L36.07 30.13L36.17 29.86L36.25 29.59L36.32 29.31L36.36 29.02Z";
const img = (f) => `data:image/png;base64,${readFileSync(`${raw}/${f}.png`).toString("base64")}`;
const base = `*{margin:0;box-sizing:border-box}body{background:#07614D;color:#fff;font-family:Roboto,-apple-system,"SF Pro Display",sans-serif;overflow:hidden;-webkit-font-smoothing:antialiased}`;
const phone = (f, words) => `<style>${base}body{width:1080px;height:1920px;text-align:center}h1{font-size:82px;line-height:1.1;font-weight:700;letter-spacing:-.02em;padding:92px 60px 60px;white-space:pre-line}
.s{width:832px;margin:0 auto;border-radius:52px 52px 0 0;overflow:hidden;box-shadow:0 24px 80px rgba(0,0,0,.28);height:1600px;background:#f5f5f5}.s img{width:100%;display:block}</style><h1>${words}</h1><div class=s><img src="${img(f)}"></div>`;
const shots = [
  ["track-pill", "01-pill", "Took it today?\nOne tap a day"],
  ["track-refill", "02-refill", "What the next refill\ncosts at your dose"],
  ["track-shot", "03-shot", "Weekly shots,\nwith the site you used"],
  ["compare", "04-prices", "Provider by provider,\nwithout insurance"],
  ["doses", "05-doses", "The price\nat every dose"],
  ["track-reminder", "06-reminder", "Reminders that name\nno medicine"],
];
const pages = [
  ["icon-512", 512, 512, `<style>${base}svg{width:512px;height:512px;display:block}</style><svg viewBox="0 0 64 64"><g transform="translate(32 32) scale(1.0) translate(-32 -32)"><path fill="#fff" fill-rule="evenodd" d="${DROP}"/></g></svg>`],
  ["feature-1024x500", 1024, 500, `<style>${base}body{width:1024px;height:500px;display:flex;align-items:center;padding-left:72px}svg{width:92px;height:92px;margin-left:-14px}h1{font-size:62px;line-height:1.06;font-weight:700;letter-spacing:-.02em;margin:18px 0 16px}p{font-size:27px;line-height:1.35;opacity:.92}.l{width:500px}.p{position:absolute;left:648px;top:64px;width:310px;border-radius:26px 26px 0 0;overflow:hidden;box-shadow:0 18px 50px rgba(0,0,0,.3);height:440px;background:#f5f5f5}.p img{width:100%;display:block}</style>
   <div class=l><svg viewBox="8 8 48 48"><path fill="#fff" fill-rule="evenodd" d="${DROP}"/></svg><h1>GLP-1 pill and shot tracker</h1><p>And what your next refill costs, at your own dose</p></div>${existsSync(`${raw}/track-pill.png`) ? `<div class=p><img src="${img("track-pill")}"></div>` : ""}`],
  ...shots.filter(([f]) => existsSync(`${raw}/${f}.png`)).map(([f, name, words]) => [`phone-${name}`, 1080, 1920, phone(f, words)]),
];
const browser = await chromium.launch({ headless: true, channel: "chrome" }).catch(() => chromium.launch({ headless: true }));
const page = await browser.newPage();
for (const [name, width, height, html] of pages) {
  await page.setViewportSize({ width, height });
  await page.setContent(`<!doctype html><meta charset=utf-8>${html}`, { waitUntil: "load" });
  await page.screenshot({ path: `${out}/${name}.png` });
  console.log(name);
}
await browser.close();
