// World Time Board for iPhone: Dubai, Kochi and New York, each with its landmark by day or by night, its flag, a live yellow clock and the weather.
const CDN = "https://d2ol7oe51mr4n9.cloudfront.net/user_33zqKbsTLgOVhR9u8p8cu1phQog/";
const CITIES = [
  { name: "Dubai", short: "DXB", flag: "\u{1F1E6}\u{1F1EA}", zone: "Asia/Dubai", lat: 25.2, lon: 55.27,
    pics: { day: "e9b46fc0-3d35-40f7-b317-1d0bcf6182e5", night: "46739810-94e8-44fb-9336-686287e15932", dayWide: "aec05ad8-aafa-43c0-9412-d54d7d98e335", nightWide: "fe087ca0-7a05-4378-b779-91545854bb8b" } },
  { name: "Kochi", short: "COK", flag: "\u{1F1EE}\u{1F1F3}", zone: "Asia/Kolkata", lat: 9.93, lon: 76.27,
    pics: { day: "ea254cf1-ed98-4f0e-9185-3ba63f2facdc", night: "040d9d58-1821-4951-a149-9a89d5fe1ed8", dayWide: "4ddaa527-52cc-4bb5-aff3-26121fd284d3", nightWide: "7ecbe563-af6c-4699-ada6-6c1228f48238" } },
  { name: "New York", short: "NYC", flag: "\u{1F1FA}\u{1F1F8}", zone: "America/New_York", lat: 40.71, lon: -74.01,
    pics: { day: "34eb1dc0-b074-4153-9982-d94cc158f3ab", night: "63a1c4c2-8c29-472e-9066-aade9f1f372d", dayWide: "130da4a4-bb35-4022-bdd4-0729c908be85", nightWide: "0e1b0ec7-a1d0-4e0c-bb09-caf0c56c343d" } },
];
const WEATHER = "https://api.open-meteo.com/v1/forecast?latitude=" + CITIES.map(c => c.lat).join(",") + "&longitude=" + CITIES.map(c => c.lon).join(",") + "&hourly=temperature_2m,weather_code&timeformat=unixtime&past_hours=1&forecast_hours=36";
const YELLOW = "#FFD42E", WHITE = "#FFFFFF", SOFT = "#FFFFFFD9", NAVY = "#0A1A4A", SHADE = "#050A28";
const DAY = 86400000, HOUR = 3600000, FULL = { maxWidth: "infinity", maxHeight: "infinity" };
const FORMATS = new Map(), formatOf = (locale, options) => { const key = locale + JSON.stringify(options); if (!FORMATS.has(key)) FORMATS.set(key, new Intl.DateTimeFormat(locale, options)); return FORMATS.get(key); };

// The sun's height over the horizon in degrees (low-precision solar position, right to about a minute).
const sunAlt = (ms, lat, lon) => {
  const r = Math.PI / 180, n = ms / DAY - 10957.5, L = 280.46 + 0.9856474 * n, g = (357.528 + 0.9856003 * n) * r;
  const lam = (L + 1.915 * Math.sin(g) + 0.02 * Math.sin(2 * g)) * r, eps = (23.439 - 0.0000004 * n) * r;
  const dec = Math.asin(Math.sin(eps) * Math.sin(lam)), ra = Math.atan2(Math.cos(eps) * Math.sin(lam), Math.cos(lam));
  const ha = (280.46061837 + 360.98564736629 * n + lon) * r - ra;
  return Math.asin(Math.sin(lat * r) * Math.sin(dec) + Math.cos(lat * r) * Math.cos(dec) * Math.cos(ha)) / r;
};
const isDay = (ms, c) => sunAlt(ms, c.lat, c.lon) > -0.833;
// The next sunrise or sunset after ms, to the second, or null.
const nextFlip = (ms, c) => {
  const now = isDay(ms, c);
  for (let t = ms + 600000; t < ms + 40 * HOUR; t += 600000) if (isDay(t, c) !== now) {
    let a = t - 600000, b = t;
    for (let k = 0; k < 12; k++) { const m = (a + b) / 2; if (isDay(m, c) === now) a = m; else b = m; }
    return Math.round(b / 1000) * 1000;
  }
  return null;
};
// The city's offset from UTC at ms, in ms.
const offsetOf = (ms, zone) => { const p = {}; for (const { type, value } of formatOf("en-US", { timeZone: zone, year: "numeric", month: "numeric", day: "numeric", hour: "numeric", minute: "numeric", hourCycle: "h23" }).formatToParts(new Date(ms))) p[type] = +value; return Date.UTC(p.year, p.month - 1, p.day, p.hour, p.minute) - Math.floor(ms / 60000) * 60000; };
// A live clock: iOS counts a timer up from `base`, so a timer that starts at the city's midnight shows its time of day.
// On the 12 hour clock it starts 12 hours earlier from 0:00 to 0:59 (12:xx) and 12 hours later from 13:00 (1:xx).
const clockOf = (ms, c, twelve) => {
  const local = ms + offsetOf(ms, c.zone), midnight = ms - (((local % DAY) + DAY) % DAY), h = Math.floor((((local % DAY) + DAY) % DAY) / HOUR);
  const base = !twelve ? midnight : h === 0 ? midnight - 12 * HOUR : h >= 13 ? midnight + 12 * HOUR : midnight;
  return { base, half: twelve ? (h < 12 ? "AM" : "PM") : "", hour: h };
};
const say = (ms, c, twelve) => formatOf("en-US", { timeZone: c.zone, hour: twelve ? "numeric" : "2-digit", minute: "2-digit", hourCycle: twelve ? "h12" : "h23" }).format(new Date(ms));
const kindOf = k => (k === 0 ? "clear" : k <= 2 ? "fair" : k === 3 ? "cloudy" : k <= 48 ? "fog" : k <= 57 ? "drizzle" : k <= 67 ? "rain" : k <= 77 ? "snow" : k <= 82 ? "rain" : k <= 86 ? "snow" : "storm");
const WORDS = { fair: "Fair", cloudy: "Cloudy", fog: "Fog", drizzle: "Drizzle", rain: "Rain", snow: "Snow", storm: "Storm" };

// Everything about 1 city at this moment.
const cityAt = (ctx, c, i) => {
  const now = ctx.now, twelve = ctx.units.hours === 12, day = isDay(now, c), clock = clockOf(now, c, twelve), wx = ctx.state.wx?.[i];
  const k = wx ? Math.round((now - wx.from) / HOUR) : -1, hour = k >= 0 && wx && k < wx.hours.length ? wx.hours[k] : null;
  const f = ctx.units.temperature === "fahrenheit", t = hour ? Math.round(f ? hour[0] * 1.8 + 32 : hour[0]) : null, kind = hour ? kindOf(hour[1]) : null;
  const temp = hour ? (t < 0 ? "\u2212" + -t : t) + (f ? "°F" : "°C") : "";
  const word = kind ? (kind === "clear" ? (day ? "Sunny" : "Clear") : WORDS[kind]) : "";
  const a = nextFlip(now, c), b = a ? nextFlip(a + 1000, c) : null, sun = [a, b].filter(Boolean).map(ms => ({ ms, rise: !isDay(ms - 2000, c) })).sort((x, y) => (x.rise ? 0 : 1) - (y.rise ? 0 : 1));
  const sunLine = sun.map(s => (s.rise ? "Sunrise " : "Sunset ") + say(s.ms, c, twelve).replace(/\s?[AP]M$/, "")).join(" · ");
  const parts = Object.fromEntries(formatOf("en-US", { timeZone: c.zone, weekday: "short", day: "numeric" }).formatToParts(new Date(now)).map(p => [p.type, p.value])), date = parts.weekday + " " + parts.day;
  return { ...c, day, clock, temp, word, sunLine, date, pic: day ? c.pics.day : c.pics.night, wide: day ? c.pics.dayWide : c.pics.nightWide };
};

// Parts. Each city's words stand on a dark shade over its picture.
const name = (c, size) => Text(c.name + " " + c.flag, { font: size, weight: "bold", color: WHITE, lineLimit: 1 });
const time = (c, size, halfSize) => HStack({ spacing: 3, align: "baseline" },
  Text({ date: c.clock.base, style: "timer" }, { font: size, weight: "bold", color: YELLOW, monospacedDigit: true, fixedSize: true, lineLimit: 1, accentable: true }),
  c.clock.half ? Text(c.clock.half, { font: halfSize, weight: "bold", color: WHITE, fixedSize: true }) : null);
const weather = (c, size, icon = true) => HStack({ spacing: 4 }, icon ? Icon("thermometer", { font: 17, style: "fill", color: YELLOW, label: "Temperature" }) : null, Text(c.temp ? c.temp + " " + c.word : "Weather soon", { font: size, color: c.temp ? WHITE : SOFT, lineLimit: 1 }));
const quiet = (s, size = 13) => Text(s, { font: size, color: SOFT, lineLimit: 1 });
const picture = (c, w, h, wide) => Image(CDN + (wide ? c.wide : c.pic) + ".jpg", { mode: "fill", width: w, height: h, label: c.name + (c.day ? " by day" : " at night") });
const shade = (w, h, down) => Rectangle({ width: w, height: h, fill: { linear: [SHADE + "B3", SHADE + "00"], from: down ? "top" : "leading", to: down ? "bottom" : "trailing" } });

// A band for each city: the picture across it, the words at its start. The words of the first band keep the top margin, those of the last the bottom one,
// and the 3 blocks of words stand evenly apart: so the outer bands are a little taller. th: the height of 1 block of words.
const band = (c, w, h, i, edge, words) => ZStack({ align: i === 0 ? "topLeading" : i === 2 ? "bottomLeading" : "leading", width: w, height: h },
  picture(c, w, h, true), shade(w, h, false),
  HStack({ padding: { leading: edge, trailing: edge, top: i === 0 ? edge : 0, bottom: i === 2 ? edge : 0 } }, words(c)));
const bands = (cities, w, h, edge, th, words) => { const g = Math.max(0, (h - 2 * edge - 3 * th) / 2), hs = [edge + th + g * 0.75, th + g * 0.5, edge + th + g * 0.75];
  return VStack({ spacing: 0, width: w, height: h }, cities.map((c, i) => band(c, w, hs[i], i, edge, words))); };
const line = (w) => Rectangle({ width: w, height: 1, fill: "#FFFFFF40" });

// How far each city is from this iPhone's own time: a block that only extra large has.
const ahead = (ctx, c) => { const d = Math.round((offsetOf(ctx.now, c.zone) - offsetOf(ctx.now, ctx.timeZone)) / 60000), a = Math.abs(d), hm = Math.floor(a / 60) + "h" + (a % 60 ? " " + (a % 60) + "m" : "");
  return d === 0 ? "Same time as here" : hm + (d > 0 ? " ahead of you" : " behind you"); };
const table = (ctx, cities, w) => VStack({ align: "leading", spacing: 8, width: w, padding: 20, frameAlign: "topLeading" },
  Text("Your time, " + say(ctx.now, { zone: ctx.timeZone }, ctx.units.hours === 12), { font: 17, weight: "semibold", color: WHITE, lineLimit: 1 }),
  cities.map(c => HStack({ spacing: 8, height: 42, maxWidth: "infinity" }, Text(c.name + " " + c.flag, { font: 15, weight: "semibold", color: WHITE, width: 120, frameAlign: "leading", lineLimit: 1 }),
    VStack({ align: "leading", spacing: 6, maxWidth: "infinity", frameAlign: "leading" }, Text(ahead(ctx, c), { font: 15, color: WHITE, lineLimit: 1 }), quiet(c.sunLine)))));

widget = {
  layout: 2,
  initialState: { wx: null },
  refreshMinutes: 60,
  // 1 call for the 3 cities: each hour's temperature and weather code, for 36 hours.
  async load(ctx) {
    const r = await fetch(WEATHER);
    if (!r.ok) throw new Error("HTTP " + r.status + " for the weather: " + (await r.text()).slice(0, 200));
    const all = await r.json();
    if (!Array.isArray(all) || all.length !== CITIES.length) throw new Error("weather: no list");
    ctx.state.wx = all.map(({ hourly: h }) => ({ from: (h?.time?.[0] ?? 0) * 1000, hours: (h?.time ?? []).map((_, i) => [h.temperature_2m?.[i], h.weather_code?.[i]]).filter(([t, k]) => Number.isFinite(t) && Number.isFinite(k)) }));
  },
  actions: { async refresh(ctx) { await widget.load(ctx); } },
  leftOut: { small: ["refresh"], medium: ["refresh"], large: ["refresh"], extraLarge: ["refresh"] },
  // New pictures where a clock starts again (0:00, 1:00, 12:00, 13:00 in each city), at each sunrise and sunset, and every 3 hours for the weather.
  timeline(ctx) {
    const at = new Set(), end = ctx.now + 26 * HOUR;
    for (let t = Math.ceil(ctx.now / (3 * HOUR)) * 3 * HOUR; t < end; t += 3 * HOUR) at.add(t);
    for (const c of CITIES) {
      const local = ctx.now + offsetOf(ctx.now, c.zone), midnight = ctx.now - (((local % DAY) + DAY) % DAY);
      for (const h of [0, 1, 12, 13, 24, 25]) { const t = midnight + h * HOUR; if (t > ctx.now && t < end) at.add(t); }
      let s = ctx.now; for (let k = 0; k < 2; k++) { s = nextFlip(s, c); if (!s) break; at.add(s + 1000); s += 1000; }
    }
    return [...at].sort((a, b) => a - b).slice(0, 40).map(t => ({ at: t, state: {} }));
  },
  render(ctx) {
    const W = ctx.width, H = ctx.height, f = ctx.family, cities = CITIES.map((c, i) => cityAt(ctx, c, i));
    const root = (...kids) => ZStack({ align: "topLeading", fullBleed: true, padding: 0, containerBackground: { linear: [NAVY, NAVY] }, color: WHITE, tint: YELLOW, ...FULL }, kids);
    // Small: each city's name, AM or PM and its live time.
    if (f === "small") return root(bands(cities, W, H, 20, 40, c => VStack({ align: "leading", spacing: 0 }, Text(c.name + " " + c.flag + (c.clock.half ? " · " + c.clock.half : ""), { font: 13, color: "#FFFFFFB3", lineLimit: 1 }),
      Text({ date: c.clock.base, style: "timer" }, { font: 20, weight: "bold", color: YELLOW, monospacedDigit: true, fixedSize: true, accentable: true }))));
    // Medium: the time leads at the left, the name and the weather beside it.
    if (f === "medium") return root(bands(cities, W, H, 20, 36, c => HStack({ spacing: 12 }, time(c, 28, 15), VStack({ align: "leading", spacing: 4, maxWidth: "infinity", frameAlign: "leading" }, name(c, 13), weather(c, 13, false)))));
    const words = c => VStack({ align: "leading", spacing: 6 }, HStack({ spacing: 10 }, name(c, 17), weather(c, 15)), time(c, 28, 15), quiet(c.date + " · " + c.sunLine));
    if (f === "large") return root(bands(cities, W, H, 20, 84, words));
    if (f === "extraWide") return root(HStack({ spacing: 0 }, bands(cities, W / 2, H, 20, 84, words), table(ctx, cities, W / 2)));
    // Extra large: the 3 bands, and how far each city is from this iPhone.
    return root(VStack({ spacing: 0 }, bands(cities, W, H - 213, 20, 84, words), line(W), table(ctx, cities, W)));
  },
  extraWide: ctx => widget.render(ctx),
  lockScreen: {
    circular: ctx => { const c = cityAt(ctx, CITIES[2], 2); return VStack({ spacing: 0 }, Text(c.short + (c.clock.half ? " " + c.clock.half : ""), { font: 13, weight: "semibold", lineLimit: 1 }), Text({ date: c.clock.base, style: "timer" }, { font: 13, weight: "bold", monospacedDigit: true, fixedSize: true })); },
    rectangular: ctx => VStack({ align: "leading", spacing: 0, maxWidth: "infinity", frameAlign: "leading" }, CITIES.map((c0, i) => { const c = cityAt(ctx, c0, i);
      return HStack({ spacing: 6 }, Text(c.short, { font: 15, weight: i === 0 ? "semibold" : "regular", lineLimit: 1, width: 40, frameAlign: "leading" }), Text({ date: c.clock.base, style: "timer" }, { font: 15, monospacedDigit: true, fixedSize: true }), Text(c.clock.half, { font: 15, color: "secondary" })); })),
    inline: ctx => { const c = cityAt(ctx, CITIES[2], 2); return HStack(Text("NYC"), Text({ date: c.clock.base, style: "timer" })); },
  },
};
