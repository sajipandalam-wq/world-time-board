// World Time Board — a Home Screen widget for the free Scriptable app on iPhone.
// Dubai, Kochi and New York: landmark picture by day or night, flag, live yellow clock, weather, sunrise and sunset.
// By SS Creative Studio. Weather data by Open-Meteo.com (CC BY 4.0).
//
// HOW TO ADD IT
// 1. Install "Scriptable" from the App Store (free).
// 2. Open Scriptable, tap +, paste this whole text, and name the script "World Time Board".
// 3. Tap the play button once: it shows a preview and saves the pictures.
// 4. On the Home Screen: touch and hold, tap Edit (or +), add a Scriptable widget (Small, Medium or Large).
// 5. Touch and hold that widget, tap Edit Widget, and set Script to "World Time Board".

// ---- Settings you may change ----
const TWELVE_HOUR = true;      // false for a 24-hour clock
const FAHRENHEIT = false;      // true for °F
// --------------------------------

const CDN = "https://d2ol7oe51mr4n9.cloudfront.net/user_33zqKbsTLgOVhR9u8p8cu1phQog/";
const CITIES = [
  { name: "Dubai", flag: "🇦🇪", zone: "Asia/Dubai", lat: 25.2, lon: 55.27, sky: ["#1565D8", "#0A1A4A"],
    pics: { day: "e9b46fc0-3d35-40f7-b317-1d0bcf6182e5", night: "46739810-94e8-44fb-9336-686287e15932", dayWide: "aec05ad8-aafa-43c0-9412-d54d7d98e335", nightWide: "fe087ca0-7a05-4378-b779-91545854bb8b" } },
  { name: "Kochi", flag: "🇮🇳", zone: "Asia/Kolkata", lat: 9.93, lon: 76.27, sky: ["#1E7BD8", "#0B1E52"],
    pics: { day: "ea254cf1-ed98-4f0e-9185-3ba63f2facdc", night: "040d9d58-1821-4951-a149-9a89d5fe1ed8", dayWide: "4ddaa527-52cc-4bb5-aff3-26121fd284d3", nightWide: "7ecbe563-af6c-4699-ada6-6c1228f48238" } },
  { name: "New York", flag: "🇺🇸", zone: "America/New_York", lat: 40.71, lon: -74.01, sky: ["#2A7BE0", "#0A1640"],
    pics: { day: "34eb1dc0-b074-4153-9982-d94cc158f3ab", night: "63a1c4c2-8c29-472e-9066-aade9f1f372d", dayWide: "130da4a4-bb35-4022-bdd4-0729c908be85", nightWide: "0e1b0ec7-a1d0-4e0c-bb09-caf0c56c343d" } },
];
const YELLOW = new Color("#FFD42E"), WHITE = Color.white(), SOFT = new Color("#FFFFFF", 0.85), SHADE = "#050A28";
const DAY = 86400000, HOUR = 3600000, MINUTE = 60000;
const fm = FileManager.local(), dir = fm.joinPath(fm.documentsDirectory(), "WorldTimeBoard");
if (!fm.fileExists(dir)) fm.createDirectory(dir, true);

// ---- Sun and time ----
// The sun's height over the horizon in degrees (low-precision solar position, right to about a minute).
function sunAlt(ms, lat, lon) {
  const r = Math.PI / 180, n = ms / DAY - 10957.5, L = 280.46 + 0.9856474 * n, g = (357.528 + 0.9856003 * n) * r;
  const lam = (L + 1.915 * Math.sin(g) + 0.02 * Math.sin(2 * g)) * r, eps = (23.439 - 0.0000004 * n) * r;
  const dec = Math.asin(Math.sin(eps) * Math.sin(lam)), ra = Math.atan2(Math.cos(eps) * Math.sin(lam), Math.cos(lam));
  const ha = (280.46061837 + 360.98564736629 * n + lon) * r - ra;
  return Math.asin(Math.sin(lat * r) * Math.sin(dec) + Math.cos(lat * r) * Math.cos(dec) * Math.cos(ha)) / r;
}
const isDay = (ms, c) => sunAlt(ms, c.lat, c.lon) > -0.833;
// The next sunrise or sunset after ms, or null.
function nextFlip(ms, c) {
  const now = isDay(ms, c);
  for (let t = ms + 10 * MINUTE; t < ms + 40 * HOUR; t += 10 * MINUTE) if (isDay(t, c) !== now) {
    let a = t - 10 * MINUTE, b = t;
    for (let k = 0; k < 12; k++) { const m = (a + b) / 2; if (isDay(m, c) === now) a = m; else b = m; }
    return b;
  }
  return null;
}
// The city's offset from UTC at ms.
function offsetOf(ms, zone) {
  const p = {};
  for (const { type, value } of new Intl.DateTimeFormat("en-US", { timeZone: zone, year: "numeric", month: "numeric", day: "numeric", hour: "numeric", minute: "numeric", hourCycle: "h23" }).formatToParts(new Date(ms))) p[type] = +value;
  return Date.UTC(p.year, p.month - 1, p.day, p.hour, p.minute) - Math.floor(ms / MINUTE) * MINUTE;
}
// iOS counts a timer up from a moment. A timer that starts at the city's midnight shows its time of day, live.
// On the 12-hour clock it starts 12 hours earlier from 0:00 to 0:59 (so it reads 12:xx) and 12 hours later from 13:00 (1:xx).
function clockOf(ms, c) {
  const local = ms + offsetOf(ms, c.zone), sinceMidnight = ((local % DAY) + DAY) % DAY, midnight = ms - sinceMidnight, h = Math.floor(sinceMidnight / HOUR);
  const base = !TWELVE_HOUR ? midnight : h === 0 ? midnight - 12 * HOUR : h >= 13 ? midnight + 12 * HOUR : midnight;
  // When the timer must start again: the next of 0:00, 1:00 and 13:00 in that city.
  const next = [0, 1, 13, 24, 25].map(x => midnight + x * HOUR).find(t => t > ms);
  return { base, next, half: TWELVE_HOUR ? (h < 12 ? "AM" : "PM") : "" };
}
const clockText = (ms, zone) => new Intl.DateTimeFormat("en-US", { timeZone: zone, hour: TWELVE_HOUR ? "numeric" : "2-digit", minute: "2-digit", hourCycle: TWELVE_HOUR ? "h12" : "h23" }).format(new Date(ms)).replace(/\s?[AP]M$/, "");

// ---- Weather ----
const kindOf = k => (k === 0 ? "clear" : k <= 2 ? "fair" : k === 3 ? "cloudy" : k <= 48 ? "fog" : k <= 57 ? "drizzle" : k <= 67 ? "rain" : k <= 77 ? "snow" : k <= 82 ? "rain" : k <= 86 ? "snow" : "storm");
const WORDS = { fair: "Fair", cloudy: "Cloudy", fog: "Fog", drizzle: "Drizzle", rain: "Rain", snow: "Snow", storm: "Storm" };
async function weather() {
  const path = fm.joinPath(dir, "weather.json");
  try {
    const url = "https://api.open-meteo.com/v1/forecast?latitude=" + CITIES.map(c => c.lat).join(",") + "&longitude=" + CITIES.map(c => c.lon).join(",") + "&hourly=temperature_2m,weather_code&timeformat=unixtime&past_hours=1&forecast_hours=36";
    const all = await new Request(url).loadJSON();
    if (!Array.isArray(all) || all.length !== CITIES.length) throw new Error("no list");
    const wx = all.map(({ hourly: h }) => ({ from: h.time[0] * 1000, hours: h.time.map((_, i) => [h.temperature_2m[i], h.weather_code[i]]) }));
    fm.writeString(path, JSON.stringify(wx));
    return wx;
  } catch (e) {
    // No network: the last forecast that came, which still holds the next 35 hours.
    return fm.fileExists(path) ? JSON.parse(fm.readString(path)) : null;
  }
}

// ---- Pictures, kept on the phone after the first load ----
async function picture(id) {
  const path = fm.joinPath(dir, id + ".jpg");
  if (fm.fileExists(path)) return fm.readImage(path);
  try { const img = await new Request(CDN + id + ".jpg").loadImage(); fm.writeImage(path, img); return img; } catch (e) { return null; }
}
// The city's picture, cut to w x h, with a dark shade where the words stand. With no picture: its sky in plain colors.
function ground(img, c, day, w, h, down) {
  const d = new DrawContext();
  d.size = new Size(w, h); d.opaque = true; d.respectScreenScale = true;
  d.setFillColor(new Color(day ? c.sky[0] : c.sky[1])); d.fillRect(new Rect(0, 0, w, h));
  if (img) {
    const s = Math.max(w / img.size.width, h / img.size.height), iw = img.size.width * s, ih = img.size.height * s;
    d.drawImageInRect(img, new Rect((w - iw) / 2, (h - ih) / 2, iw, ih));
  }
  // A shade in 24 steps, darkest at the top (columns) or at the left (bands).
  const steps = 24, reach = down ? h * 0.62 : w * 0.62;
  for (let i = 0; i < steps; i++) {
    d.setFillColor(new Color(SHADE, 0.62 * Math.pow(1 - i / steps, 1.4)));
    d.fillRect(down ? new Rect(0, reach * i / steps, w, reach / steps + 1) : new Rect(reach * i / steps, 0, reach / steps + 1, h));
  }
  return d.getImage();
}

// ---- The widget ----
function addText(stack, s, font, color, scale = 0.7) {
  const t = stack.addText(s);
  t.font = font; t.textColor = color; t.lineLimit = 1; t.minimumScaleFactor = scale;
  return t;
}
function addClock(stack, c, size) {
  const d = stack.addDate(new Date(c.clock.base));
  d.applyTimerStyle();
  d.font = Font.boldSystemFont(size); d.textColor = YELLOW; d.lineLimit = 1; d.minimumScaleFactor = 0.6;
  return d;
}
function addWeather(stack, c, size) {
  const row = stack.addStack();
  row.layoutHorizontally(); row.centerAlignContent(); row.spacing = 3;
  const icon = row.addImage(SFSymbol.named("thermometer.medium").image);
  icon.imageSize = new Size(size, size); icon.tintColor = YELLOW;
  addText(row, c.temp ? c.temp + " " + c.word : "Weather soon", Font.mediumSystemFont(size), c.temp ? WHITE : SOFT);
}
const title = c => c.name + " " + c.flag + (c.clock.half ? " · " + c.clock.half : "");

// The widget's size in points on this iPhone.
function sizes() {
  const s = Device.screenSize(), wide = Math.max(s.width, s.height) > 900 ? Math.min(s.width, s.height) : s.width;
  if (wide >= 428) return { small: 170, medium: [364, 170], large: [364, 382] };
  if (wide >= 414) return { small: 169, medium: [360, 169], large: [360, 379] };
  if (wide >= 390) return { small: 158, medium: [338, 158], large: [338, 354] };
  return { small: 155, medium: [329, 155], large: [329, 345] };
}

async function build(family) {
  const now = Date.now(), wx = await weather();
  const cities = await Promise.all(CITIES.map(async (c, i) => {
    const day = isDay(now, c), w = wx?.[i], k = w ? Math.round((now - w.from) / HOUR) : -1, hr = w && k >= 0 && k < w.hours.length ? w.hours[k] : null;
    const t = hr && Number.isFinite(hr[0]) ? Math.round(FAHRENHEIT ? hr[0] * 1.8 + 32 : hr[0]) : null, kind = hr ? kindOf(hr[1]) : null;
    const a = nextFlip(now, c), b = a ? nextFlip(a + 1000, c) : null;
    const sun = [a, b].filter(Boolean).map(ms => ({ ms, rise: !isDay(ms - 2000, c) })).sort((x, y) => (x.rise ? 0 : 1) - (y.rise ? 0 : 1)).map(s => (s.rise ? "Sunrise " : "Sunset ") + clockText(s.ms, c.zone)).join(" · ");
    const square = family === "medium";
    return { ...c, day, sun, flips: [a, b], clock: clockOf(now, c),
      temp: t === null ? "" : (t < 0 ? "−" + -t : t) + (FAHRENHEIT ? "°F" : "°C"), word: kind ? (kind === "clear" ? (day ? "Sunny" : "Clear") : WORDS[kind]) : "",
      img: await picture(square ? (day ? c.pics.day : c.pics.night) : (day ? c.pics.dayWide : c.pics.nightWide)) };
  }));

  const widget = new ListWidget(), size = sizes();
  widget.setPadding(0, 0, 0, 0);
  widget.backgroundColor = new Color("#0A1A4A");
  // Draw again where a clock starts over, at sunrise or sunset, and at least every 30 minutes for the weather.
  widget.refreshAfterDate = new Date(Math.min(now + 30 * MINUTE, ...cities.flatMap(c => [c.clock.next, ...c.flips.filter(Boolean)])));

  if (family === "medium") {
    const [W, H] = size.medium, w = Math.floor(W / 3);
    const row = widget.addStack(); row.layoutHorizontally(); row.spacing = 0;
    cities.forEach((c, i) => {
      const col = row.addStack();
      col.layoutVertically(); col.size = new Size(i === 2 ? W - 2 * w : w, H);
      col.backgroundImage = ground(c.img, c, c.day, i === 2 ? W - 2 * w : w, H, true);
      col.setPadding(14, i === 0 ? 14 : 10, 8, 6); col.spacing = 1;
      addText(col, title(c), Font.boldSystemFont(12), WHITE, 0.6);
      addClock(col, c, 20);
      addWeather(col, c, 11);
      col.addSpacer();
    });
    return widget;
  }
  const [W, H] = family === "small" ? [size.small, size.small] : size.large, h = Math.floor(H / 3);
  const all = widget.addStack(); all.layoutVertically(); all.spacing = 0;
  cities.forEach((c, i) => {
    const bh = i === 2 ? H - 2 * h : h, band = all.addStack();
    band.layoutVertically(); band.size = new Size(W, bh);
    band.backgroundImage = ground(c.img, c, c.day, W, bh, false);
    if (family === "small") {
      band.setPadding(4, 12, 4, 8); band.spacing = 0;
      band.addSpacer();
      addText(band, title(c), Font.semiboldSystemFont(11), SOFT, 0.6);
      addClock(band, c, 18);
      band.addSpacer();
    } else {
      band.setPadding(8, 16, 8, 12); band.spacing = 2;
      band.addSpacer();
      const top = band.addStack(); top.layoutHorizontally(); top.centerAlignContent(); top.spacing = 8;
      addText(top, title(c), Font.boldSystemFont(16), WHITE, 0.6);
      addWeather(top, c, 13);
      addClock(band, c, 30);
      addText(band, c.sun, Font.systemFont(11), SOFT);
      band.addSpacer();
    }
  });
  return widget;
}

const family = config.widgetFamily ?? "large";
const widget = await build(["small", "medium", "large"].includes(family) ? family : "large");
if (config.runsInWidget) Script.setWidget(widget);
else if (family === "small") await widget.presentSmall();
else if (family === "medium") await widget.presentMedium();
else await widget.presentLarge();
Script.complete();
