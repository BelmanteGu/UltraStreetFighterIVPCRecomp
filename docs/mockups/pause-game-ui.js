/* pause-game.html, part 2: drawing the pause screens, moving around (keys, gamepad, mouse / touch) and the
   transitions, timed like the launcher's (launcher-game-ui.js; 60 fps frames):
   - game -> pause: the fight blurs and darkens (12 frames) while the list comes in from the left one item a frame,
     the brush word scales in on its red stroke, the ULTRA badge slides in from the right; the pad fades;
   - pause -> game: everything fades out and the fight sharpens again in 10 frames;
   - pause -> settings -> a page: as the launcher's options (the list fades in 12 frames, the rows come from the left);
   - the controls page shows the pad under the dimmed fight, so opacity / size / letters show as they change. */
"use strict";
const st = { screen: "game", z: 0, o: 0, page: "gfx", r: 0, back: "opts", busy: false, ask: null };

/* ---------------- drawing ---------------- */
const BRUSH = { arcade: [0, 4], versus: [0, 5], training: [1, 0], trial: [0, 3], opts: [0, 6] };   /* cells of the 2x7 sheet */
const MODE = BRUSH[Q.get("mode")] ? Q.get("mode") : "versus";
const BRUSH_ALT = { arcade: "ARCADE", versus: "VERSUS", training: ["TREINO", "TRAINING"], trial: ["DESAFIO", "CHALLENGE"], opts: ["OPÇÕES", "OPTIONS"] };
function brush(which) {
  const el = $("o-title"), sheet = lang() === "pt" ? "04_ae2__main_menu__page_title__title_bra/title_bra_0.png" : "04_ae2__main_menu__title/title_0.png";
  const [c, r] = BRUSH[which], a = BRUSH_ALT[which];
  el.style.backgroundImage = `url(${X}${sheet})`;
  el.style.backgroundPosition = `${c * 100}% ${r * 100 / 6}%`;
  el.dataset.alt = Array.isArray(a) ? a[lang() === "pt" ? 0 : 1] : a;
}
const ICON = { ok: '<span class="b ba">A</span>', back: '<span class="b bb">B</span>', def: '<span class="b bx">X</span>',
               start: '<span class="b bs">START</span>', change: '<span class="b bd">✥</span>', page: '<span class="b bs">LB</span><span class="b bs">RB</span>' };
function hints(el, list) { el.innerHTML = list.map(([k, txt]) => `<span data-k="${k}">${ICON[k]}${esc(t(txt))}</span>`).join(""); }
const listHTML = (items, sel, cls) => items.map((s, i) => `<div class="it${i === sel ? " sel" : ""}${cls ? cls(i) : ""}" data-i="${i}"><span>${esc(s)}</span></div>`).join("");
function select(id, i) { for (const el of $(id).children) el.classList.toggle("sel", +el.dataset.i === i); }
const items = id => Array.from($(id).children);

function drawPause() {
  const it = pauseItems();
  if (st.z >= it.length) st.z = 0;
  brush(MODE);
  $("z-list").innerHTML = listHTML(it.map(t), st.z, i => (it[i] === "prestart" ? " new" : ""));
  $("o-desc").innerHTML = nl(t("d_" + it[st.z]));
  $("o-ver").textContent = "";
  hints($("o-hints"), [["ok", "h_ok"], ["back", "h_resume"]]);
}
function drawOpts() {
  brush("opts");
  $("o-list").innerHTML = listHTML(OPT_PAGES.map(p => t(PAGES[p].t)), st.o);
  $("o-desc").innerHTML = nl(t("od_" + OPT_PAGES[st.o]));
  hints($("o-hints"), [["ok", "h_ok"], ["back", "h_back"]]);
}
function shown(row) {
  const v = get(row.key);
  if (row.type === "toggle") return t(v ? "on" : "off");
  if (row.type === "choice") return row.key === "scale" ? SCALES[v] : t(v);
  if (row.type === "range") return v + "%";
  if (row.type === "text") return v ? v : row.x ? t(row.x) : DEVNAME;
  if (row.type === "info") return row.x === "ip" ? MYIP : row.x;
  return t(row.x);
}
function bounds(row) {
  const v = get(row.key);
  if (row.type === "toggle") return [v, !v];
  if (row.type === "range") return [v > row.x.min, v < row.x.max];
  if (row.type === "choice") { const i = row.x.indexOf(v); return [i > 0, i < row.x.length - 1]; }
  return [false, false];
}
const r0 = () => PAGES[st.page].rows[st.r];
function drawPage() {
  const p = PAGES[st.page], L = lang();
  $("p-tabs").innerHTML = '<span class="b bs" data-k="prev">LB</span>' + OPT_PAGES.map(k =>
    `<span data-p="${k}" class="${k === st.page ? "on" : ""}">${esc(t(PAGES[k].t))}</span>`).join("") + '<span class="b bs" data-k="next">RB</span>';
  $("p-rows").innerHTML = p.rows.map((r, i) => {
    const [l, g] = bounds(r), font = shown(r).length > 13 ? ' style="font-size:30px"' : "";
    return `<div class="it${i === st.r ? " sel" : ""}${r.type === "action" || r.type === "text" ? " act" : ""}${r.rs ? " rso" : ""}" data-i="${i}"><span>${esc(L === "pt" ? r.pt : r.en)}</span>` +
      (l ? '<i class="ar lft" data-d="-1"></i>' : "") + `<span class="val"${font}>${esc(shown(r))}</span>` + (g ? '<i class="ar rgt" data-d="1"></i>' : "") +
      (changed(r) ? `<span class="rs">${esc(t("restart"))}</span>` : "") + "</div>";
  }).join("");
  const widest = Math.max(0, ...Array.from($("p-rows").children, el => el.firstChild.offsetWidth));
  const c = Math.max(330, widest + 70);
  $("p-rows").style.setProperty("--c", c + "px");
  for (const b of $("p-rows").querySelectorAll(".rs")) { b.style.position = "absolute"; b.style.left = (c + 400) + "px"; b.style.top = "7px"; }
  pageDesc();
  const act = r0().type === "action" || r0().type === "text" || r0().type === "info";
  hints($("o-hints"), [[act ? "ok" : "change", act ? "h_ok" : "h_change"], ["back", "h_back"], ["def", "h_def"]]);
}
function pageDesc() {
  const r = r0();
  $("o-desc").innerHTML = nl(lang() === "pt" ? r.dpt : r.den) + (r.rs ? `<br><span class="note">↻ ${esc(t("rnote"))}</span>` : "");
}
function drawEdit() {
  $("e-banner").textContent = t("drag");
  hints($("e-hints"), [["ok", "h_save"], ["back", "h_cancel"], ["def", "h_reset"], ["page", "h_pick"], ["change", "h_move"]]);
}
function drawAll() {
  document.documentElement.lang = lang() === "pt" ? "pt-BR" : "en";
  for (const el of document.querySelectorAll("[data-t]")) el.textContent = t(el.dataset.t);
  $("ld-word").style.backgroundImage = `url(${X}now_loading__now_loading/now_loading_${lang() === "pt" ? 0 : 9}.png)`;
  drawPad(); drawFps(); drawEdit();
  if (st.screen === "opts") drawOpts(); else if (st.screen === "page") drawPage(); else drawPause();
}

/* ---------------- animation helpers (as launcher-game-ui.js; ?still=1 jumps to the end) ---------------- */
const F = 1000 / 60;
function anim(el, kf, ms, delay = 0, easing = "ease-out") {
  if (!el) return Promise.resolve();
  el.getAnimations().forEach(a => a.cancel());
  if (STILL) return Promise.resolve();
  el.animate(kf, { duration: ms, delay, easing, fill: "both" })._t0 = performance.now();
  return wait(ms + delay);
}
function wait(ms) { return new Promise(ok => setTimeout(ok, STILL ? 0 : ms)); }
const fade = (to, ms) => anim($("fade"), [{ opacity: 1 - to }, { opacity: to }], ms, 0, "linear");
const BLUR = "blur(9px) brightness(.6) saturate(.85)", SOFT = "blur(3px) brightness(.8)";
function frameTo(f, ms) {                                    /* the fight's look: sharp, blurred under the pause, soft in the editor */
  const el = $("g-frame"), from = el.style.filter || "none";
  el.style.filter = f;
  return anim(el, [{ filter: from }, { filter: f }], ms, 0, "ease-out");
}
function padFor(screen) { pad.visible = screen === "game" || screen === "edit" || (screen === "page" && st.page === "ctl"); padShown(); }

function pauseIn() {
  const s = $("s-pause");
  s.classList.add("on"); anim(s, [{ opacity: 1 }, { opacity: 1 }], 1);
  if (st.screen !== "page") anim($("z-top"), [{ opacity: 1 }, { opacity: 1 }], 1); else anim($("o-page"), [{ opacity: 1 }, { opacity: 1 }], 1);
  frameTo(BLUR, 12 * F);
  anim($("z-dark"), [{ opacity: 0 }, { opacity: 1 }], 10 * F);
  anim($("z-wall"), [{ opacity: 0 }, { opacity: document.body.classList.contains("wallfull") ? 1 : .3 }], 14 * F);
  anim($("o-bush"), [{ opacity: 0, transform: "translateY(120px)" }, { opacity: .6, transform: "none" }], 14 * F);
  anim($("o-tstroke"), [{ opacity: 0, clipPath: "inset(0 100% 0 0)" }, { opacity: 1, clipPath: "inset(0 0 0 0)" }], 8 * F, 4 * F);
  anim($("o-title"), [{ opacity: 0, transform: "scale(1.5)" }, { opacity: 1, transform: "none" }], 6 * F, 6 * F);
  anim($("o-badge"), [{ transform: "translateX(400px)" }, { transform: "none" }], 8 * F, 4 * F);
  items("z-list").forEach((el, i) => anim(el, [{ opacity: 0, transform: "translateX(-120px)" }, { opacity: 1, transform: "none" }], 8 * F, (2 + i) * F));
  anim($("o-desc"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 8 * F);
  anim($("o-hints"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 4 * F);
  return wait(14 * F);
}
function pauseOut() {
  frameTo("none", 10 * F);
  return anim($("s-pause"), [{ opacity: 1 }, { opacity: 0 }], 10 * F, 0, "ease-in").then(() => $("s-pause").classList.remove("on"));
}
/* the top part (title + a list) going and coming, as the launcher's options <-> page */
const topOut = () => Promise.all([anim($("z-top"), [{ opacity: 1 }, { opacity: 0 }], 10 * F), anim($("o-desc"), [{ opacity: 1 }, { opacity: 0 }], 8 * F),
                                  anim($("o-hints"), [{ opacity: 1 }, { opacity: 0 }], 8 * F)]);
function topIn(listId) {
  anim($("z-top"), [{ opacity: 1 }, { opacity: 1 }], 1);
  anim($("o-title"), [{ opacity: 0, filter: "brightness(.5)" }, { opacity: 1, filter: "none" }], 12 * F, 2 * F);
  anim($("o-tstroke"), [{ opacity: 0, clipPath: "inset(0 100% 0 0)" }, { opacity: 1, clipPath: "inset(0 0 0 0)" }], 10 * F, 3 * F);
  items(listId).forEach((el, i) => anim(el, [{ opacity: 0, transform: "translateX(-120px)" }, { opacity: 1, transform: "none" }], 9 * F, (3 + i) * F));
  anim($("o-desc"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 8 * F);
  anim($("o-hints"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 4 * F);
  return wait(14 * F);
}
const pageOut = () => Promise.all([anim($("o-page"), [{ opacity: 1 }, { opacity: 0 }], 10 * F), anim($("o-desc"), [{ opacity: 1 }, { opacity: 0 }], 8 * F),
                                   anim($("o-hints"), [{ opacity: 1 }, { opacity: 0 }], 8 * F)]);
function pageIn() {
  anim($("o-page"), [{ opacity: 1 }, { opacity: 1 }], 1);
  anim($("p-tabs"), [{ opacity: 0, transform: "translateX(-60px)" }, { opacity: 1, transform: "none" }], 8 * F, 1 * F);
  items("p-rows").forEach((el, i) => anim(el, [{ opacity: 0, transform: "translateX(-80px)" }, { opacity: 1, transform: "none" }], 8 * F, (3 + i * .6) * F));
  anim($("o-desc"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 8 * F);
  anim($("o-hints"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 4 * F);
  return wait(14 * F);
}
function layout(screen) {                                    /* which parts of the pause are there */
  $("z-top").style.display = screen === "page" ? "none" : "";
  $("o-page").style.display = screen === "page" ? "" : "none";
  $("z-top").classList.toggle("opts", screen === "opts");
  $("o-badge").style.display = screen === "pause" ? "" : "none";
}

/* ---------------- moving between screens ---------------- */
async function go(to, arg) {
  if (st.busy) return;
  st.busy = true;
  const from = st.screen;
  try {
    if (to === "game") {
      st.screen = "game"; padFor("game");
      if (from === "edit") { $("s-edit").classList.remove("on"); await frameTo("none", 10 * F); }
      else await pauseOut();
    } else if (to === "pause" && (from === "game" || from === "boot")) {
      if (from === "game") st.z = 0;
      st.screen = "pause"; layout("pause"); drawPause(); padFor("pause"); await pauseIn();
    } else if (to === "edit") {
      if (from !== "boot") await pauseOut();
      st.editFrom = from === "boot" ? "pause" : from;
      st.screen = "edit"; editStart(); drawEdit(); padFor("edit"); $("s-edit").classList.add("on");
      frameTo(SOFT, 10 * F);
      await anim($("s-edit"), [{ opacity: 0 }, { opacity: 1 }], 10 * F);
    } else if (from === "edit") {                            /* back to the pause or the controls page */
      $("s-edit").classList.remove("on");
      st.screen = to; layout(to); padFor(to);
      if (to === "page") drawPage(); else drawPause();
      await Promise.all([pauseIn(), to === "page" ? pageIn() : Promise.resolve()]);
    } else if (to === "page") {
      if (from === "page") await pageOut(); else await topOut();
      st.page = arg; st.r = Q.has("row") && from === "boot" ? +Q.get("row") : 0; st.screen = "page";
      layout("page"); drawPage(); padFor("page");
      if (from === "boot") await pauseIn();
      await pageIn();
    } else {                                                  /* pause <-> opts, page -> opts / pause */
      if (from === "page") await pageOut(); else if (from !== "boot") await topOut();
      st.screen = to; layout(to);
      if (to === "opts") drawOpts(); else drawPause();
      padFor(to);
      if (from === "boot") await pauseIn(); else await topIn(to === "opts" ? "o-list" : "z-list");
    }
  } finally { st.busy = false; }
}
function msg(text) {
  const m = $("o-msg"); m.innerHTML = esc(text); m.style.display = "block";
  anim(m, [{ opacity: 0, transform: "translateX(-50%) scale(.9)" }, { opacity: 1, transform: "translateX(-50%)" }], 6 * F);
  clearTimeout(msg.tm); msg.tm = setTimeout(() => { m.style.display = "none"; }, 1600);
}
/* leaving the game asks first (the fight is lost): A yes, B no */
function ask(kind) {
  st.ask = kind; clearTimeout(msg.tm);
  const m = $("o-msg");
  m.innerHTML = `${esc(t("ask_" + kind))}<small>${esc(t("ask_sub"))}</small><div class="ask"><span data-k="ok">${ICON.ok}${esc(t("h_yes"))}</span>` +
                `<span data-k="back">${ICON.back}${esc(t("h_no"))}</span></div>`;
  m.style.display = "block";
  anim(m, [{ opacity: 0, transform: "translateX(-50%) scale(.9)" }, { opacity: 1, transform: "translateX(-50%)" }], 6 * F);
}
async function answer(yes) {
  const kind = st.ask; st.ask = null; $("o-msg").style.display = "none";
  if (!yes) return;
  st.busy = true;
  await fade(1, 20 * F);
  $("s-pause").classList.remove("on"); $("s-load").classList.add("on");
  $("ld-text").innerHTML = `${esc(t("leave_" + kind))}<small>${esc(t(kind === "home" ? "leave_sub_home" : "leave_sub"))}</small>`;
  await fade(0, 15 * F); await wait(1800);
  if (kind === "home") { location.href = `launcher-game.html?screen=menu&ready=1${Q.get("lang") ? "&lang=" + Q.get("lang") : ""}`; return; }
  await fade(1, 15 * F);
  if (kind === "restart") for (const k in STARTED) STARTED[k] = get(k);
  $("s-load").classList.remove("on"); $("g-frame").style.filter = "none"; $("g-frame").getAnimations().forEach(a => a.cancel());
  st.screen = "game"; padFor("game"); st.busy = false;
  await fade(0, 20 * F);
}
function step(d) {
  const r = r0(); let v = get(r.key);
  if (r.type === "toggle") { if ((d > 0) === !!v) return; v = !v; }
  else if (r.type === "range") { const n = Math.max(r.x.min, Math.min(r.x.max, v + 5 * d)); if (n === v) return; v = n; }
  else if (r.type === "choice") { const i = r.x.indexOf(v) + d; if (i < 0 || i >= r.x.length) return; v = r.x[i]; }
  else return;
  set(r.key, v); applied(r.key);
}
function applied(key) {                                      /* the live ones change the game under the pause at once */
  if (key === "lang") drawAll(); else drawPage();
  if (["touch", "hide", "opacity", "size", "letters"].includes(key)) drawPad();
  if (key === "fps") drawFps();
  if (key === "haptics" && get("haptics")) rumble();
}
function rumble() {
  for (const g of (navigator.getGamepads ? navigator.getGamepads() : [])) if (g && g.vibrationActuator)
    g.vibrationActuator.playEffect("dual-rumble", { duration: 60, strongMagnitude: .4, weakMagnitude: .4 }).catch(() => {});
  if (navigator.vibrate) navigator.vibrate(12);
}
function action() {
  const r = r0();
  if (r.type === "toggle") { set(r.key, !get(r.key)); applied(r.key); return; }
  if (r.type === "choice" || r.type === "range") { step(1); return; }
  if (r.type === "text") {                                /* the app: a dialog in this look (TextAsk) */
    const v = prompt(t(r.key === "netname" ? "ask_name" : "ask_peer"), get(r.key) || "");
    if (v !== null) { set(r.key, r.key === "netname" ? v.trim().slice(0, 32) : v.replace(/\s/g, "")); drawPage(); }
    return;
  }
  if (r.key === "edit") go("edit");
  if (r.key === "reset") { POS = null; store.set("padpos", null); drawPad(); msg(t("resetdone")); }
}
function defaults() {
  const rows = PAGES[st.page].rows;
  if (st.page === "gfx") { set("gmode", "performance"); set("gdriver", "auto"); }
  rows.forEach(r => { if (r.key in DEF && !isG(r.key) && r.key !== "gmode" && r.key !== "gdriver") S[r.key] = DEF[r.key]; });
  store.set("settings", S);
  drawAll(); msg(t("defaults"));
}
function confirmPause() {
  const k = pauseItems()[st.z];
  if (k === "resume") go("game");
  else if (k === "poptions") go("opts");
  else if (k === "pctl") { st.back = "pause"; st.o = 2; go("page", "ctl"); }
  else if (k === "pedit") go("edit");
  else ask({ prestart: "restart", phome: "home", pquit: "quit" }[k]);
}
function input(k) {                                          /* k: up down left right ok back def prev next start */
  if (st.busy) return;
  if (st.ask) { if (k === "ok") answer(true); else if (k === "back" || k === "start") answer(false); return; }
  const s = st.screen;
  if (s === "game") { if (k === "start" || k === "menu") go("pause"); return; }
  if (k === "start" && s !== "edit") { go("game"); return; }
  if (s === "pause") {
    const n = pauseItems().length;
    if (k === "up" || k === "down") { st.z = (st.z + (k === "up" ? -1 : 1) + n) % n; select("z-list", st.z); $("o-desc").innerHTML = nl(t("d_" + pauseItems()[st.z])); }
    if (k === "ok") confirmPause();
    if (k === "back") go("game");
  } else if (s === "opts") {
    const n = OPT_PAGES.length;
    if (k === "up" || k === "down") { st.o = (st.o + (k === "up" ? -1 : 1) + n) % n; select("o-list", st.o); $("o-desc").innerHTML = nl(t("od_" + OPT_PAGES[st.o])); }
    if (k === "ok") { st.back = "opts"; go("page", OPT_PAGES[st.o]); }
    if (k === "back") go("pause");
  } else if (s === "page") {
    const n = PAGES[st.page].rows.length;
    if (k === "up" || k === "down") { st.r = (st.r + (k === "up" ? -1 : 1) + n) % n; drawPage(); }
    if (k === "left" || k === "right") step(k === "left" ? -1 : 1);
    if (k === "ok") action();
    if (k === "def") defaults();
    if (k === "prev" || k === "next") { const i = OPT_PAGES.indexOf(st.page) + (k === "prev" ? -1 : 1); st.o = (i + OPT_PAGES.length) % OPT_PAGES.length; go("page", OPT_PAGES[st.o]); }
    if (k === "back") go(st.back);
  } else if (s === "edit") {
    if (k === "up" || k === "down" || k === "left" || k === "right") editMove(k === "left" ? -1 : k === "right" ? 1 : 0, k === "up" ? -1 : k === "down" ? 1 : 0);
    if (k === "prev" || k === "next") editPick(ed.pick + (k === "prev" ? -1 : 1));
    if (k === "def") editReset();
    if (k === "ok" || k === "start") { editEnd(true); msg(t("saved")); go(st.editFrom); }
    if (k === "back") { editEnd(false); go(st.editFrom); }
  }
}

/* keyboard */
const KEYS = { ArrowUp: "up", w: "up", W: "up", ArrowDown: "down", s: "down", S: "down", ArrowLeft: "left", a: "left", A: "left",
               ArrowRight: "right", d: "right", D: "right", Enter: "ok", " ": "ok", Escape: "back", Backspace: "back",
               x: "def", X: "def", q: "prev", Q: "prev", PageUp: "prev", e: "next", E: "next", PageDown: "next", p: "start", P: "start", F1: "start" };
addEventListener("keydown", e => {
  let k = KEYS[e.key];
  if (k === "back" && st.screen === "game") k = "start";   /* Esc / BACK open the pause while playing, as GameActivity */
  if (k) { e.preventDefault(); input(k); }
});
/* gamepad (standard mapping): A B X . LB RB . . Back Start . . up down left right Guide; the left stick too, with repeat */
const PAD = { 0: "ok", 1: "back", 2: "def", 4: "prev", 5: "next", 8: "start", 9: "start", 12: "up", 13: "down", 14: "left", 15: "right", 16: "start" };
const held = {};
(function poll(now) {
  let any = false;
  for (const g of (navigator.getGamepads ? navigator.getGamepads() : [])) {
    if (!g) continue;
    any = true;
    const dirs = { up: g.axes[1] < -.6, down: g.axes[1] > .6, left: g.axes[0] < -.6, right: g.axes[0] > .6 };
    for (const b in PAD) dirs["b" + b] = g.buttons[b] && g.buttons[b].pressed;
    for (const k in dirs) {
      const id = g.index + k, name = k[0] === "b" ? PAD[k.slice(1)] : k;
      if (dirs[k]) { if (!held[id]) { held[id] = now + 380; input(name); } else if (now > held[id] && /up|down|left|right/.test(name)) { held[id] = now + (st.screen === "edit" ? 30 : 90); input(name); } }
      else held[id] = 0;
    }
  }
  if (any !== pad.gamepad) { pad.gamepad = any; padShown(); }
  requestAnimationFrame(poll);
})(0);
/* mouse / touch */
function bindList(id, key, onPick) {
  $(id).addEventListener("mouseover", e => { const it = e.target.closest(".it"); if (!it || st.busy || st.ask) return; const i = +it.dataset.i;
    if (st[key] !== i) { st[key] = i; select(id, i); onPick(false); } });
  $(id).addEventListener("click", e => { const it = e.target.closest(".it"); if (!it || st.busy || st.ask) return; st[key] = +it.dataset.i; select(id, st[key]);
    const ar = e.target.closest(".ar"); if (ar) { step(+ar.dataset.d); return; } onPick(true); });
}
bindList("z-list", "z", c => { $("o-desc").innerHTML = nl(t("d_" + pauseItems()[st.z])); if (c) confirmPause(); });
bindList("o-list", "o", c => { $("o-desc").innerHTML = nl(t("od_" + OPT_PAGES[st.o])); if (c) { st.back = "opts"; go("page", OPT_PAGES[st.o]); } });
bindList("p-rows", "r", c => { if (c) action(); else drawPage(); });
for (const h of ["o-hints", "e-hints", "o-msg"]) $(h).addEventListener("click", e => { const s = e.target.closest("[data-k]"); if (s) input(s.dataset.k === "change" ? "right" : s.dataset.k); });
$("p-tabs").addEventListener("click", e => { const s = e.target.closest("[data-p],[data-k]"); if (!s || st.busy) return;
  if (s.dataset.k) input(s.dataset.k); else if (s.dataset.p !== st.page) { st.o = OPT_PAGES.indexOf(s.dataset.p); go("page", s.dataset.p); } });
onMenuKey = () => input("menu");
$("s-pause").addEventListener("click", e => { if (e.target.id === "z-dark" && st.screen === "pause" && !st.ask) input("back"); });

/* ---------------- start ---------------- */
/* the stage as launcher-game.html: 1080 high, Hor+ on wider screens; the fight frame and the wall stretched sideways */
const BG = ["g-frame", "z-wall", "o-bush"];
function fit() { const g = $("stage"), r = document.documentElement.style;
  let s = innerHeight / 1080, w = innerWidth / s;
  if (w < 1920) { s = innerWidth / 1920; w = 1920; }
  g.style.width = w + "px"; g.style.transform = `scale(${s})`;
  g.style.left = (innerWidth - w * s) / 2 + "px"; g.style.top = (innerHeight - 1080 * s) / 2 + "px";
  r.setProperty("--ex", (w - 1920) + "px"); r.setProperty("--k", w / 1920);
  const k = w / 1920;
  for (const id of BG) { const e = $(id); if (!e) continue;
    const ox = e.offsetLeft + parseFloat(getComputedStyle(e).transformOrigin);
    e.style.scale = k === 1 ? "" : `${k} 1`; e.style.translate = k === 1 ? "" : `${ox * (k - 1)}px 0`; }
  drawPad(); }
addEventListener("resize", fit);
if (Q.get("wall") === "full") document.body.classList.add("wallfull");
if (STILL) $("g-pad").style.transition = "none";
$("g-frame").onerror = () => $("g-frame").classList.add("missing");
if ($("g-frame").complete && !$("g-frame").naturalWidth) $("g-frame").classList.add("missing");
const probe = new Image();
probe.onerror = () => document.body.classList.add("bare");
probe.src = X + "option__option/option_8.png";
st.z = +Q.get("sel") || 0; st.o = (+Q.get("sel") || 0) % OPT_PAGES.length;
fit(); drawAll();
if (document.fonts) document.fonts.ready.then(() => { if (st.screen === "page") drawPage(); });
const first = (Q.get("screen") || "pause").split(":");
st.screen = "boot";
if (first[0] === "game") { st.screen = "game"; padFor("game"); }
else if (first[0] === "page") { st.back = "opts"; st.o = Math.max(0, OPT_PAGES.indexOf(first[1] || "gfx")); go("page", OPT_PAGES[st.o]); }
else if (first[0] === "edit") go("edit");
else go(first[0] === "opts" ? "opts" : "pause");
/* ?demo=1: a walk through the screens by itself */
if (Q.has("demo")) [[1200, "back"], [2400, "start"], [3400, "down"], [3800, "ok"], [5000, "down"], [5400, "ok"], [6600, "right"], [7400, "next"],
                    [8600, "back"], [9600, "back"], [10600, "start"]].forEach(([ms, k]) => setTimeout(() => input(k), ms));
/* ?freeze=MS: at MS every transition is put where it should be by then and paused (headless captures) */
if (Q.has("freeze")) setTimeout(() => document.getAnimations().forEach(a => {
  if (a._t0 === undefined) return; a.pause(); a.currentTime = performance.now() - a._t0; }), +Q.get("freeze"));
