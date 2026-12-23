// Uses the web player like a person would: node web/test.mjs [folder for screenshots]
import assert from "node:assert/strict";
import { mkdtempSync, cpSync, readFileSync, readdirSync, mkdirSync } from "node:fs";
import { createServer } from "node:http";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { join, dirname } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT ?? "playwright");
const here = dirname(fileURLToPath(import.meta.url)), html = join(here, "mjolnir.html"), shots = process.argv[2];
const music = join(mkdtempSync(join(tmpdir(), "mjolnir-")), "My Music");
mkdirSync(music);
cpSync(join(here, "../composeApp/src/desktopTest/resources/music"), music, { recursive: true });
cpSync(join(here, "fixtures"), join(music, "Bifrost"), { recursive: true });
if (shots) mkdirSync(shots, { recursive: true });

const browser = await chromium.launch({ channel: process.env.CHANNEL, args: ["--autoplay-policy=user-gesture-required"] });
const problems = [];
async function open(url, viewport, prepare) {
  const context = await browser.newContext({ viewport, deviceScaleFactor: 2, reducedMotion: "reduce" });
  const page = await context.newPage();
  page.setDefaultTimeout(15000);
  page.on("pageerror", e => problems.push(String(e)));
  page.on("console", m => /error|warning/.test(m.type()) && problems.push(m.text()));
  if (prepare) await prepare(page);
  await page.goto(url);
  return page;
}
const shoot = async (page, name) => { if (shots) { await page.waitForTimeout(400); await page.screenshot({ path: join(shots, name + ".png") }); } };
const button = (page, name) => page.getByRole("button", { name, exact: true }).filter({ visible: true });
const tab = (page, name) => page.getByRole("navigation").getByRole("button", { name, exact: true }).filter({ visible: true }).click();
const until = (page, what, arg) => page.waitForFunction(what, arg);
const step = async (name, run) => { await run(); assert.deepEqual(problems, [], name); console.log("ok -", name); };

const phone = await open(pathToFileURL(html).href, { width: 412, height: 860 });

await step("reads tags, length and covers of every format", async () => {
  await shoot(phone, "1-start");
  await phone.locator("#folder").setInputFiles(music);
  await phone.getByText("Recently added").waitFor();
  const tracks = await phone.evaluate(() => Object.fromEntries([...library.tracks.values()].map(t => [t.path.split("/").pop(), t])));
  const show = f => { const t = tracks[f]; return [t.title, t.artist, t.album, t.genre, t.codec, t.lossless, Math.round(t.duration)]; };
  assert.deepEqual(show("bridge.m4a"), ["Rainbow Bridge", "Heimdall", "Bifrost", "Electronic", "AAC", false, 4]);
  assert.deepEqual(show("horn.opus"), ["Horn <b>& Echo", "Heimdall", "Bifrost", "Soul", "OPUS", false, 4]);
  assert.deepEqual(show("watch.mp3"), ["Long Watch", "Heimdall", "Bifrost", "Rock", "MP3", false, 40]);
  assert.deepEqual(show("hammer.mp3").slice(0, 3), ["Hammer Song", "The Smiths of Asgard", "Forged"]);
  assert.deepEqual(show("thunder.flac").slice(0, 3), ["Ándale Thunder", "The Smiths of Asgard", "Forged"]);
  assert.deepEqual(show("rain.ogg").slice(0, 3), ["Blue Rain", "Freya", "Vanir"]);
  assert.deepEqual(show("untagged.wav").slice(0, 3), ["untagged", "Unknown artist", "Unknown album"]);
  for (const [f, length] of [["hammer.mp3", 4], ["thunder.flac", 4], ["rain.ogg", 4], ["untagged.wav", 1]]) assert.ok(Math.abs(tracks[f].duration - length) < 0.1, `${f}: ${tracks[f].duration}`);
  // The M4A's cover also serves the rest of its album.
  const color = await phone.evaluate(async () => (await art.load([...library.tracks.values()].find(t => t.title === "Long Watch"))).color);
  const [r, g, b] = color.split(" ").map(Number);
  assert.ok(b > g && g > r, color);
});

await step("searches without accents and shows odd titles as text", async () => {
  await tab(phone, "Songs");
  await phone.getByText("7 songs").waitFor();
  await phone.getByRole("searchbox").fill("andale smiths");
  await phone.getByText("1 song", { exact: true }).waitFor();
  assert.deepEqual(await phone.locator("#view .title").allTextContents(), ["Ándale Thunder"]);
  await phone.getByRole("searchbox").fill("");
  await phone.getByText("Horn <b>& Echo").waitFor();
  await shoot(phone, "2-songs");
});

await step("plays every format the browser knows, through the equalizer", async () => {
  const aac = await phone.evaluate(() => new Audio().canPlayType("audio/mp4; codecs=mp4a.40.2"));
  if (!aac) console.log("   (this browser has no AAC, so the M4A is not played)");
  for (const title of ["Hammer Song", "Ándale Thunder", "Blue Rain", "untagged", "Horn <b>& Echo", ...(aac ? ["Rainbow Bridge"] : [])]) {
    await phone.locator("#view .row", { hasText: title }).locator(".hit").click();
    await until(phone, title => player.current?.title === title && player.playing && player.audio.currentTime > 0.3, title);
    const peak = await phone.waitForFunction(() => {
      const samples = new Float32Array(2048);
      player.analyser?.getFloatTimeDomainData(samples);
      return Math.max(...samples) > 0.01 && Math.max(...samples);
    });
    assert.ok(await peak.jsonValue(), title);
  }
});

await step("goes on to the next song by itself and counts plays", async () => {
  await phone.evaluate(() => { player.toggleShuffle(); player.toggleShuffle(); player.open(player.queue.findIndex(t => t.title === "Hammer Song")); });
  await until(phone, () => player.current.title !== "Hammer Song" && player.playing);
  assert.ok(await phone.evaluate(() => library.count([...library.tracks.values()].find(t => t.title === "Hammer Song"))) >= 1);
});

await step("makes a playlist from the song menu", async () => {
  await button(phone, "More options for Long Watch").click();
  await shoot(phone, "3-menu");
  await button(phone, "Add to playlist").click();
  await button(phone, "New playlist").click();
  await phone.getByRole("textbox", { name: "Name" }).fill("Night <i>drive");
  await button(phone, "Create").click();
  await tab(phone, "Playlists");
  await phone.getByText("Night <i>drive", { exact: true }).click();
  await button(phone, "Play").first().click();
  await until(phone, () => player.current.title === "Long Watch" && player.playing);
});

await step("opens the player, and Back closes it", async () => {
  await button(phone, "Open player").click();
  await phone.locator("#player.open").waitFor();
  await button(phone, "Add to favorites").click();
  await button(phone, "Remove from favorites").waitFor();
  await phone.getByRole("slider", { name: "Position" }).fill("25");
  await until(phone, () => player.audio.currentTime >= 25);
  await until(phone, () => document.querySelector("#stage img")?.naturalWidth === 600);
  await shoot(phone, "4-player");
  await button(phone, "Show queue").click();
  await phone.locator("#queue .row.playing").waitFor();
  await phone.goBack();
  await phone.locator("#player:not(.open)").waitFor({ state: "attached" });
  await phone.getByRole("heading", { name: "Night <i>drive" }).waitFor();
});

await step("equalizer: the sound matches the curve and never clips", async () => {
  await tab(phone, "Equalizer");
  await button(phone, "Hard Rock").click();
  await shoot(phone, "5-equalizer");
  assert.deepEqual(await phone.evaluate(() => settings.eq.gains), [6, 5, 3, 1, -2, -2, 1, 4, 5, 5]);
  const { errors, loudest, flat } = await phone.evaluate(async () => {
    const tone = async (eq, hz, level) => {
      const context = new OfflineAudioContext(2, 48000, 48000), chain = await buildEqualizer(context);
      chain.set(eq);
      const source = new OscillatorNode(context, { frequency: hz }), gain = new GainNode(context, { gain: level });
      source.connect(gain).connect(chain.input); chain.output.connect(context.destination); source.start();
      return Math.max(...(await context.startRendering()).getChannelData(0).slice(24000).map(Math.abs));
    };
    const eq = { ...settings.eq, preamp: -6 }, at = [40, 100, 700, 3000, 9000], curve = response(eq, Float32Array.from(at));
    const errors = [];
    for (const [i, hz] of at.entries()) errors.push(Math.abs(20 * Math.log10(await tone(eq, hz, 0.05) / 0.05) - curve[i]));
    return { errors, loudest: await tone({ ...settings.eq, preamp: 12 }, 60, 1), flat: await tone({ ...settings.eq, on: false }, 1000, 0.5) };
  });
  assert.ok(Math.max(...errors) < 0.2, `off by ${errors} dB`);
  assert.ok(loudest <= 1, `peak ${loudest}`);
  assert.ok(Math.abs(flat - 0.5) < 0.002, `switched off: ${flat}`);
  await button(phone, "Save as preset").click();
  await phone.getByRole("textbox", { name: "Name" }).fill("constructor");
  await button(phone, "Save").click();
  await button(phone, "Delete preset").waitFor();
});

await step("shuffle keeps the song and can be undone", async () => {
  const [kept, restored] = await phone.evaluate(() => {
    const all = library.list({ kind: "songs", key: "title" }), mixed = shuffled(all, 3);
    const [back, at] = restoreOrder(mixed, 0, all);
    return [mixed[0] === all[3] && new Set(mixed).size === all.length, at === 3 && back.every((t, i) => t === all[i])];
  });
  assert.ok(kept && restored);
});

await step("a restart brings back settings, playlists and the queue", async () => {
  await button(phone, "Settings").click();
  await button(phone, "Lightning").click();
  await shoot(phone, "6-settings");
  await phone.evaluate(() => { player.audio.pause(); });
  await phone.waitForTimeout(300);
  await phone.reload();
  await phone.getByText("Pick the folder").waitFor();
  await phone.locator("#folder").setInputFiles(music);
  await until(phone, () => player.current?.title === "Long Watch" && !player.playing && player.position >= 25);
  assert.deepEqual(await phone.evaluate(() => [settings.accent, settings.eq.preset, library.playlists[0].name, library.favorites.size]), ["Lightning", "constructor", "Night <i>drive", 1]);
  await button(phone, "Play").click();
  await until(phone, () => player.playing && player.audio.currentTime > 25);
  await shoot(phone, "7-home");
});
await phone.context().close();

// The rest needs the folder picker, which only a person can operate, so a
// folder in the browser's private storage stands in for the chosen one.
const server = createServer((_, res) => res.setHeader("content-type", "text/html").end(readFileSync(html))).listen(0);
const files = readdirSync(music, { recursive: true }).filter(f => /\.\w+$/.test(f)).map(f => [f.replaceAll("\\", "/"), readFileSync(join(music, f)).toString("base64")]);
const pc = await open(`http://localhost:${server.address().port}/`, { width: 1280, height: 800 }, async page => {
  await page.exposeFunction("testFiles", () => files);
  await page.addInitScript(() => window.showDirectoryPicker = async () => {
    const root = await (await navigator.storage.getDirectory()).getDirectoryHandle("Music", { create: true });
    for (const [path, data] of await testFiles()) {
      const parts = path.split("/"), name = parts.pop();
      let folder = root;
      for (const p of parts) folder = await folder.getDirectoryHandle(p, { create: true });
      const out = await (await folder.getFileHandle(name, { create: true })).createWritable();
      await out.write(Uint8Array.from(atob(data), c => c.charCodeAt(0))); await out.close();
    }
    return root;
  });
});

await step("remembers a chosen folder, on a wide window", async () => {
  await button(pc, "Choose music folder").click();
  await pc.getByText("Recently added").waitFor();
  await pc.locator("#view .card", { hasText: "Rainbow Bridge" }).waitFor();
  await pc.locator("#view .card", { hasText: "Long Watch" }).first().click();
  await until(pc, () => player.playing && player.audio.currentTime > 0.5);
  await until(pc, () => document.querySelector("#stage img")?.naturalWidth === 600);
  await shoot(pc, "8-wide");
  await tab(pc, "Albums");
  await pc.locator("#view .card", { hasText: "Bifrost" }).click();
  await until(pc, () => document.querySelectorAll(".list .row").length === 3);
  assert.deepEqual(await pc.locator("#view .title").allTextContents(), ["Horn <b>& Echo", "Rainbow Bridge", "Long Watch"]);
  await shoot(pc, "9-album");
  await pc.locator("body").press("Space");
  await until(pc, () => !player.playing);
  await pc.reload();
  await pc.getByText("Recently added").waitFor(); // without choosing again
  await until(pc, () => player.current?.title === "Long Watch");
});

await step("stays fast with 100,000 songs", async () => {
  const times = await pc.evaluate(async () => {
    const timed = async run => { const from = performance.now(); await run(); return Math.round(performance.now() - from); };
    const file = library.files.values().next().value, tracks = new Map();
    for (let i = 0; i < 100000; i++) {
      const t = { path: `big/${i}.mp3`, title: `Song ${i * 7919 % 100000}`, artist: `Artist ${i % 2000}`, albumArtist: `Artist ${i % 2000}`, album: `Album ${i % 8000}`, genre: BUCKETS[i % 15], duration: 200, added: i, modified: i, disc: 0, track: i % 12, codec: "MP3" };
      t.folded = fold(`${t.title} ${t.artist} ${t.album}`);
      tracks.set(t.path, t);
    }
    library.files = new Map([...tracks.keys()].map(p => [p, file]));
    library.tracks = tracks; library.cache.clear();
    const frame = () => new Promise(done => requestAnimationFrame(() => setTimeout(done)));
    return {
      "first song list": await timed(async () => { go({ tab: "songs" }); await frame(); }),
      "scroll to the end": await timed(async () => { $("view").scrollTop = 1e9; await frame(); await frame(); }),
      "search": await timed(() => library.list({ kind: "search", key: "song 4242" })),
      "albums": await timed(async () => { go({ tab: "albums" }); await frame(); }),
      "rows": (go({ tab: "songs" }), await frame(), document.querySelectorAll("#view .row").length),
    };
  });
  console.log("   TIMING ms:", JSON.stringify(times));
  assert.ok(times.rows > 5 && times.rows < 60, `${times.rows} rows`);
  assert.ok(times["search"] < 500 && times["scroll to the end"] < 500);
});

await browser.close();
server.close();
console.log("All good");
