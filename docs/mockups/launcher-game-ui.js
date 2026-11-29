/* launcher-game.html, part 2: drawing the screens, moving around (keys, gamepad, mouse / touch) and the game's
   transitions, timed on frame captures of the game (60 fps):
   - title -> main menu: the title fades to black (25 frames), black, the city fades in, Ryu slides in from the right,
     a flash on his fist, the red strokes sweep in, then the menu (the list from the left, the brush title, the hints);
   - main menu <-> options: a fade through black (20 frames each way); going back replays the main menu's intro;
   - options -> a page: the list and title fade (12 frames) while the wall pans, the page's title slides in from the
     right with its dark red bar, the rows come in from the left. */
"use strict";
/* ?ref=1: the game's own main menu texts, to lay this page over a capture of the game */
const REF = Q.has("ref") && [["ARCADE", "VERSUS", "MULTIPLAYER BATTLE", "CHALLENGE", "TRAINING", "PLAYER DATA", "OPTIONS", "GAME MANUAL",
  "STEAM STORE", "BENCHMARK", "QUIT"], "Fight against the CPU in this single player mode.\nA second player may join in, or a Steam\nopponent can join via Fight Request."];
const st = { screen: "title", m: 0, o: 0, page: "gfx", r: 0, busy: false };

/* ---------------- drawing ---------------- */
const BRUSH = { menu: [0, 0], opts: [0, 6], data: [0, 2] };   /* cells of the 2x7 brush-word sheet */
function brush(el, which) {
  const sheet = lang() === "pt" ? "04_ae2__main_menu__page_title__title_bra/title_bra_0.png" : "04_ae2__main_menu__title/title_0.png";
  const [c, r] = BRUSH[which];
  el.style.backgroundImage = `url(${X}${sheet})`;
  el.style.backgroundPosition = `${c * 100}% ${r * 100 / 6}%`;
  el.dataset.alt = { menu: t("m_menu"), opts: t("m_opts"), data: t("m_stats") }[which];
}
const nl = s => esc(s).replace(/\n/g, "<br>");
function hints(el, list) {
  const icon = { ok: '<span class="b ba">A</span>', back: '<span class="b bb">B</span>', def: '<span class="b bx">X</span>',
                 start: '<span class="b bs">START</span>', change: '<span class="b bd">✥</span>', page: '<span class="b bs">LB</span><span class="b bs">RB</span>' };
  el.innerHTML = list.map(([k, txt]) => `<span data-k="${k}">${icon[k]}${esc(t(txt))}</span>`).join("");
}
function listHTML(items, sel) {
  return items.map((s, i) => `<div class="it${i === sel ? " sel" : ""}" data-i="${i}"><span>${esc(s)}</span></div>`).join("");
}
function drawTitle() {
  $("t-press").style.backgroundImage = `url(${X}04_ae2__advertise__title__title/title_${lang() === "pt" ? 12 : 11}.png)`;
  $("t-press").classList.toggle("blink", !STILL);
  $("t-press").dataset.alt = t("press");
  titleState();
}
function drawMenu() {
  brush($("m-title"), "menu");
  $("m-list").innerHTML = listHTML(REF ? REF[0] : MENU.map(m => t(m[0])), st.m);
  $("m-desc").innerHTML = nl(REF ? REF[1] : t(MENU[st.m][1]));
  hints($("m-hints"), [["ok", "h_ok"], ["back", "h_back"]]);
}
function drawOpts() {
  brush($("o-title"), "opts");
  $("o-list").innerHTML = listHTML(OPT_PAGES.map(p => t(PAGES[p].t)), st.o);
  $("o-desc").innerHTML = nl(t("od_" + OPT_PAGES[st.o]));
  $("o-ver").textContent = t("ver");
  hints($("o-hints"), [["ok", "h_ok"], ["back", "h_back"]]);
}
function shown(row) {
  const v = get(row.key);
  switch (row.type) {
    case "toggle": return t(v ? "on" : "off");
    case "choice": return row.key === "scale" ? SCALES[v] : t(v);
    case "range": return v + "%";
    case "action": return t(row.x);
    case "text": return v ? v : row.x ? t(row.x) : DEVNAME;
    default:
      if (row.x === "ip") return MYIP;
      if (row.x === "dir") return game ? game.name : t("none");
      if (row.x === "exe" || row.x === "res" || row.x === "ultra") return t(game && game[row.x] ? "yes" : "no");
      return row.x;
  }
}
function bounds(row) {                                    /* where the value can still move: the game's < > arrows */
  const v = get(row.key);
  if (row.type === "toggle") return [v, !v];
  if (row.type === "range") return [v > row.x.min, v < row.x.max];
  if (row.type === "choice") { const i = row.x.indexOf(v); return [i > 0, i < row.x.length - 1]; }
  return [false, false];
}
function drawPage() {
  const p = PAGES[st.page], L = lang();
  $("p-title").textContent = t(p.t);
  const tabs = OPT_PAGES.includes(st.page);
  $("p-tabs").innerHTML = tabs ? '<span class="b bs" data-k="prev">LB</span>' + OPT_PAGES.map(k =>
    `<span data-p="${k}" class="${k === st.page ? "on" : ""}">${esc(t(PAGES[k].t))}</span>`).join("") + '<span class="b bs" data-k="next">RB</span>' : "";
  $("p-rows").innerHTML = p.rows.map((r, i) => {
    const [l, g] = bounds(r), font = shown(r).length > 13 ? ' style="font-size:30px"' : "";
    return `<div class="it${i === st.r ? " sel" : ""}${r.type === "action" || r.type === "text" ? " act" : ""}" data-i="${i}"><span>${esc(L === "pt" ? r.pt : r.en)}</span>` +
      (l ? '<i class="ar lft" data-d="-1"></i>' : "") + `<span class="val"${font}>${esc(shown(r))}</span>` + (g ? '<i class="ar rgt" data-d="1"></i>' : "") + "</div>";
  }).join("");
  const widest = Math.max(0, ...Array.from($("p-rows").children, el => el.firstChild.offsetWidth));
  $("p-rows").style.setProperty("--c", Math.max(330, widest + 40) + "px");
  pageDesc();
  hints($("o-hints"), r0().type === "action" || r0().type === "text" ? [["ok", "h_ok"], ["back", "h_back"], ["def", "h_def"]]
                                              : [["change", "h_change"], ["back", "h_back"], ["def", "h_def"]]);
}
const r0 = () => PAGES[st.page].rows[st.r];
function pageDesc() { const r = r0(); $("o-desc").innerHTML = nl(lang() === "pt" ? r.dpt : r.den); }
function drawAll() { document.documentElement.lang = lang() === "pt" ? "pt-BR" : "en"; for (const el of document.querySelectorAll("[data-t]")) el.textContent = t(el.dataset.t);
  drawTitle(); drawMenu(); drawOpts(); drawPage();
  $("ld-word").style.backgroundImage = `url(${X}now_loading__now_loading/now_loading_${lang() === "pt" ? 0 : 9}.png)`; }
function select(listId, i) {                              /* moves the red brush without redrawing the list */
  for (const el of $(listId).children) el.classList.toggle("sel", +el.dataset.i === i);
}

/* ---------------- animation helpers (Web Animations; ?still=1 jumps to the end) ---------------- */
const F = 1000 / 60;                                      /* one game frame */
function anim(el, kf, ms, delay = 0, easing = "ease-out") {
  if (!el) return Promise.resolve();
  el.getAnimations().forEach(a => a.cancel());
  if (STILL) return Promise.resolve();
  el.animate(kf, { duration: ms, delay, easing, fill: "both" })._t0 = performance.now();
  return wait(ms + delay);                                /* a timer, not .finished: it also ends in a hidden tab */
}
function wait(ms) { return new Promise(ok => setTimeout(ok, STILL ? 0 : ms)); }
const fade = (to, ms) => anim($("fade"), [{ opacity: 1 - to }, { opacity: to }], ms, 0, "linear");
function show(id) { for (const s of document.querySelectorAll(".screen")) s.classList.toggle("on", s.id === id); }
const items = id => Array.from($(id).children);

function titleIntro() {
  anim($("t-logo"), [{ opacity: 0, transform: "scale(1.04)" }, { opacity: 1, transform: "none" }], 30 * F);
  anim($("t-logoshadow"), [{ opacity: 0 }, { opacity: .8 }], 30 * F);
  return fade(0, 30 * F);
}
function menuIntro() {
  anim($("m-city"), [{ opacity: 0, transform: "scale(1.12)" }, { opacity: 1, transform: "scale(1)" }], 40 * F, 0, "ease-out");
  anim($("m-glow"), [{ opacity: 0, transform: "scale(.6)" }, { opacity: 0, offset: .5 }, { opacity: 1, transform: "scale(1.15)", offset: .7 }, { opacity: .95, transform: "scale(1)" }], 60 * F);
  anim($("m-ryu"), [{ opacity: 0, transform: "translateX(420px) scale(1.12)" }, { opacity: 1, transform: "none" }], 16 * F, 20 * F, "cubic-bezier(.2,.8,.3,1)");
  anim($("m-st1"), [{ opacity: 0, transform: "translateX(-700px) scaleX(.5)" }, { opacity: 1, transform: "none" }], 14 * F, 40 * F);
  anim($("m-st2"), [{ opacity: 0, transform: "translate(300px,-250px) rotate(20deg)" }, { opacity: 1, transform: "none" }], 14 * F, 44 * F);
  anim($("m-wire1"), [{ opacity: 0 }, { opacity: 1 }], 10 * F, 22 * F);
  anim($("m-wire2"), [{ opacity: 0 }, { opacity: 1 }], 10 * F, 22 * F);
  anim($("m-burst"), [{ opacity: 0 }, { opacity: 0, offset: .4 }, { opacity: 1, offset: .6 }, { opacity: .55 }], 50 * F, 10 * F);
  anim($("m-wire3"), [{ opacity: 0 }, { opacity: .9 }], 10 * F, 22 * F);
  anim($("m-blast"), [{ opacity: 0, transform: "scale(.3)" }, { opacity: 1, transform: "scale(1)", offset: .35 }, { opacity: 0, transform: "scale(1.5)" }], 24 * F, 30 * F);
  anim($("m-tstroke"), [{ opacity: 0, clipPath: "inset(0 100% 0 0)" }, { opacity: 1, clipPath: "inset(0 0 0 0)" }], 8 * F, 50 * F);
  anim($("m-title"), [{ opacity: 0, transform: "scale(1.5)" }, { opacity: 1, transform: "none" }], 6 * F, 52 * F);
  anim($("m-badge"), [{ transform: "translateX(400px)" }, { transform: "none" }], 8 * F, 52 * F);
  items("m-list").forEach((el, i) => anim(el, [{ opacity: 0, transform: "translateX(-90px)" }, { opacity: 1, transform: "none" }], 8 * F, (50 + i) * F));
  anim($("m-desc"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 54 * F);
  anim($("m-hints"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 50 * F);
  fade(0, 25 * F);
  return wait(62 * F);
}
function optsIntro() {
  anim($("o-wall"), [{ transform: "translate(-60px,-30px) scale(1.04)" }, { transform: "none" }], 20 * F);
  anim($("o-top"), [{ opacity: 1 }, { opacity: 1 }], 1);
  anim($("o-title"), [{ opacity: 0, filter: "brightness(.5)" }, { opacity: 1, filter: "none" }], 14 * F, 4 * F);
  anim($("o-tstroke"), [{ opacity: 0, clipPath: "inset(0 100% 0 0)" }, { opacity: 1, clipPath: "inset(0 0 0 0)" }], 10 * F, 6 * F);
  anim($("o-badge"), [{ transform: "translateX(400px)" }, { transform: "none" }], 8 * F, 4 * F);
  items("o-list").forEach((el, i) => anim(el, [{ opacity: 0, transform: "translateX(-120px)" }, { opacity: 1, transform: "none" }], 9 * F, (6 + i) * F));
  anim($("o-desc"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 10 * F);
  anim($("o-hints"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 6 * F);
  fade(0, 15 * F);
  return wait(18 * F);
}
function pageIn() {
  anim($("p-bar"), [{ transform: "translateX(1000px)" }, { transform: "none" }], 9 * F, 0, "cubic-bezier(.2,.8,.3,1)");
  anim($("p-title"), [{ transform: "translateX(1000px)" }, { transform: "none" }], 9 * F, 1 * F, "cubic-bezier(.2,.8,.3,1)");
  anim($("p-tabs"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 4 * F);
  items("p-rows").forEach((el, i) => anim(el, [{ opacity: 0, transform: "translateX(-80px)" }, { opacity: 1, transform: "none" }], 8 * F, (3 + i * .6) * F));
  anim($("o-desc"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 8 * F);
  anim($("o-hints"), [{ opacity: 0 }, { opacity: 1 }], 8 * F, 4 * F);
  return wait(14 * F);
}
const pageOut = () => Promise.all([anim($("o-page"), [{ opacity: 1 }, { opacity: 0 }], 10 * F), anim($("o-desc"), [{ opacity: 1 }, { opacity: 0 }], 8 * F),
                                   anim($("o-hints"), [{ opacity: 1 }, { opacity: 0 }], 8 * F)]);
const topOut = () => Promise.all([anim($("o-top"), [{ opacity: 1 }, { opacity: 0 }], 12 * F), anim($("o-desc"), [{ opacity: 1 }, { opacity: 0 }], 8 * F),
                                  anim($("o-hints"), [{ opacity: 1 }, { opacity: 0 }], 8 * F)]);
const pan = on => anim($("o-wall"), [{ transform: on ? "none" : "translate(-140px,-60px) scale(1.06)" }, { transform: on ? "translate(-140px,-60px) scale(1.06)" : "none" }], 24 * F, 0, "ease-in-out");

/* ---------------- moving between screens ---------------- */
async function go(to, arg) {
  if (st.busy) return;
  st.busy = true;
  const from = st.screen;
  try {
    if (from === "opts" && to === "page") {
      $("o-page").style.display = "";
      st.page = arg; st.r = 0; drawPage();
      anim($("o-page"), [{ opacity: 1 }, { opacity: 1 }], 1);
      $("o-page").style.visibility = "hidden";
      pan(true); await topOut();
      $("o-top").style.display = "none"; $("o-page").style.visibility = "";
      st.screen = "page"; await pageIn();
    } else if (from === "page" && to === "page") {
      await pageOut(); st.page = arg; st.r = 0; drawPage();
      anim($("o-page"), [{ opacity: 1 }, { opacity: 1 }], 1); await pageIn();
    } else if (from === "page" && to === "opts") {
      await pageOut(); pan(false);
      $("o-page").style.display = "none"; $("o-top").style.display = "";
      drawOpts(); st.screen = "opts";
      await Promise.all([optsIntro(), fade(0, 1)]);
    } else {
      if (from !== "boot") { await fade(1, (from === "title" ? 25 : 20) * F); await wait(from === "title" ? 14 * F : 4 * F); }
      else anim($("fade"), [{ opacity: 1 }, { opacity: 1 }], 1);
      st.screen = to;
      if (to === "title") { drawTitle(); show("s-title"); await titleIntro(); }
      if (to === "menu") { drawMenu(); show("s-menu"); await menuIntro(); }
      if (to === "opts" || to === "page") {
        show("s-opts");
        if (to === "page") { $("o-top").style.display = "none"; $("o-page").style.display = ""; st.page = arg; drawPage(); anim($("o-page"), [{ opacity: 1 }, { opacity: 1 }], 1);
                             anim($("o-wall"), [{ transform: "translate(-140px,-60px) scale(1.06)" }, { transform: "translate(-140px,-60px) scale(1.06)" }], 1); fade(0, 15 * F); await pageIn(); }
        else { drawOpts(); $("o-top").style.display = ""; $("o-page").style.display = "none"; await optsIntro(); }
      }
      if (to === "load") { show("s-load"); await fade(0, 15 * F); await wait(2400); st.busy = false; return go("menu"); }
    }
  } finally { st.busy = false; }
}
function msg(text) {
  const m = $("o-msg"); m.textContent = text; m.style.display = "block";
  anim(m, [{ opacity: 0, transform: "translateX(-50%) scale(.9)" }, { opacity: 1, transform: "translateX(-50%)" }], 6 * F);
  clearTimeout(msg.tm); msg.tm = setTimeout(() => { m.style.display = "none"; }, 1600);
}
function step(d) {
  const r = r0(); let v = get(r.key);
  if (r.type === "toggle") { if ((d > 0) === !!v) return; v = !v; }
  else if (r.type === "range") { const n = Math.max(r.x.min, Math.min(r.x.max, v + 5 * d)); if (n === v) return; v = n; }
  else if (r.type === "choice") { const i = r.x.indexOf(v) + d; if (i < 0 || i >= r.x.length) return; v = r.x[i]; }
  else return;
  set(r.key, v);
  if (r.key === "lang") drawAll(); else drawPage();
}
function action() {
  const r = r0();
  if (r.type === "toggle") { set(r.key, !get(r.key)); drawPage(); return; }
  if (r.type === "choice" || r.type === "range") { step(1); return; }
  if (r.key === "f_again") { game = null; store.set("game", null); go("title"); return; }
  if (r.type === "text") {                                /* the app: a dialog in this look (TextAsk) */
    const v = prompt(t(r.key === "netname" ? "ask_name" : "ask_peer"), get(r.key) || "");
    if (v !== null) { set(r.key, r.key === "netname" ? v.trim().slice(0, 32) : v.replace(/\s/g, "")); drawPage(); }
    return;
  }
  if (r.type === "action" && r.key.startsWith("a_t")) { msg(t("achtest")); return; }
  if (r.type === "action") msg(r.key === "edit" ? t("restart") : t("done"));
}
function defaults() {
  const keys = PAGES[st.page].rows.map(r => r.key);
  if (st.page === "gfx") { set("gmode", "performance"); set("gdriver", "auto"); }
  keys.forEach(k => { if (k in DEF && !isG(k)) S[k] = DEF[k]; });
  store.set("settings", S);
  drawAll(); msg(t("defaults"));
}
function confirmMenu() {
  const k = MENU[st.m][0];
  if (k === "m_play") go("load");
  else if (k === "m_opts") go("opts");
  else if (k === "m_quit") { msg(t("quit")); go("title"); }
  else go("page", { m_ach: "ach", m_stats: "stats", m_files: "files", m_about: "about" }[k]);
}
function input(k) {                                       /* k: up down left right ok back def prev next start */
  if (st.busy) return;
  const s = st.screen;
  if (s === "title") {
    if (k !== "ok" && k !== "start") return;
    if (gameOk()) go("menu"); else { $("t-file").click(); status(t("picker")); }
  } else if (s === "menu") {
    if (k === "up" || k === "down") { st.m = (st.m + (k === "up" ? -1 : 1) + MENU.length) % MENU.length; select("m-list", st.m); $("m-desc").innerHTML = nl(t(MENU[st.m][1])); }
    if (k === "ok" || k === "start") confirmMenu();
    if (k === "back") go("title");
  } else if (s === "opts") {
    if (k === "up" || k === "down") { st.o = (st.o + (k === "up" ? -1 : 1) + OPT_PAGES.length) % OPT_PAGES.length; select("o-list", st.o); $("o-desc").innerHTML = nl(t("od_" + OPT_PAGES[st.o])); }
    if (k === "ok") go("page", OPT_PAGES[st.o]);
    if (k === "back") go("menu");
  } else if (s === "page") {
    const n = PAGES[st.page].rows.length;
    if (k === "up" || k === "down") { st.r = (st.r + (k === "up" ? -1 : 1) + n) % n; select("p-rows", st.r); pageDesc(); drawPage(); }
    if (k === "left" || k === "right") step(k === "left" ? -1 : 1);
    if (k === "ok") action();
    if (k === "def" && OPT_PAGES.includes(st.page)) defaults();
    if ((k === "prev" || k === "next") && OPT_PAGES.includes(st.page)) {
      const i = OPT_PAGES.indexOf(st.page) + (k === "prev" ? -1 : 1);
      st.o = (i + OPT_PAGES.length) % OPT_PAGES.length; go("page", OPT_PAGES[st.o]);
    }
    if (k === "back") { if (OPT_PAGES.includes(st.page)) go("opts"); else go("menu"); }
  }
}

/* keyboard */
const KEYS = { ArrowUp: "up", w: "up", W: "up", ArrowDown: "down", s: "down", S: "down", ArrowLeft: "left", a: "left", A: "left",
               ArrowRight: "right", d: "right", D: "right", Enter: "ok", " ": "ok", Escape: "back", Backspace: "back",
               x: "def", X: "def", q: "prev", Q: "prev", PageUp: "prev", e: "next", E: "next", PageDown: "next" };
addEventListener("keydown", e => { const k = KEYS[e.key]; if (k) { e.preventDefault(); input(k); } });
/* gamepad (standard mapping): A B X . LB RB . . . Start . . up down left right */
const PAD = { 0: "ok", 1: "back", 2: "def", 4: "prev", 5: "next", 9: "start", 12: "up", 13: "down", 14: "left", 15: "right" };
const held = {};
(function poll(now) {
  for (const g of (navigator.getGamepads ? navigator.getGamepads() : [])) {
    if (!g) continue;
    const dirs = { up: g.axes[1] < -.6, down: g.axes[1] > .6, left: g.axes[0] < -.6, right: g.axes[0] > .6 };
    for (const b in PAD) dirs["b" + b] = g.buttons[b] && g.buttons[b].pressed;
    for (const k in dirs) {
      const id = g.index + k, name = k[0] === "b" ? PAD[k.slice(1)] : k;
      if (dirs[k]) { if (!held[id]) { held[id] = now + 380; input(name); } else if (now > held[id] && /up|down|left|right/.test(name)) { held[id] = now + 90; input(name); } }
      else held[id] = 0;
    }
  }
  requestAnimationFrame(poll);
})(0);
/* mouse / touch */
function bindList(id, key, onPick) {
  $(id).addEventListener("mouseover", e => { const it = e.target.closest(".it"); if (!it || st.busy) return; const i = +it.dataset.i;
    if (st[key] !== i) { st[key] = i; select(id, i); onPick(false); } });
  $(id).addEventListener("click", e => { const it = e.target.closest(".it"); if (!it || st.busy) return; st[key] = +it.dataset.i; select(id, st[key]);
    const ar = e.target.closest(".ar"); if (ar) { step(+ar.dataset.d); return; } onPick(true); });
}
bindList("m-list", "m", c => { $("m-desc").innerHTML = nl(t(MENU[st.m][1])); if (c) confirmMenu(); });
bindList("o-list", "o", c => { $("o-desc").innerHTML = nl(t("od_" + OPT_PAGES[st.o])); if (c) go("page", OPT_PAGES[st.o]); });
bindList("p-rows", "r", c => { pageDesc(); if (c) action(); else drawPage(); });
for (const h of ["m-hints", "o-hints"]) $(h).addEventListener("click", e => { const s = e.target.closest("[data-k]"); if (s) input(s.dataset.k === "change" ? "right" : s.dataset.k); });
$("p-tabs").addEventListener("click", e => { const s = e.target.closest("[data-p],[data-k]"); if (!s || st.busy) return;
  if (s.dataset.k) input(s.dataset.k); else if (s.dataset.p !== st.page) { st.o = OPT_PAGES.indexOf(s.dataset.p); go("page", s.dataset.p); } });
$("s-title").addEventListener("click", e => { if (!e.target.closest("#t-import") && gameOk()) input("start"); });

/* ---------------- start ---------------- */
/* the stage: 1080 high; wider than 16:9 it is as wide as the window (Hor+, the CSS's --ex / --k), narrower it is
   1920 wide and centred with bars */
function fit() { const g = $("stage"), r = document.documentElement.style;
  let s = innerHeight / 1080, w = innerWidth / s;
  if (w < 1920) { s = innerWidth / 1920; w = 1920; }
  g.style.width = w + "px"; g.style.transform = `scale(${s})`;
  g.style.left = (innerWidth - w * s) / 2 + "px"; g.style.top = (innerHeight - 1080 * s) / 2 + "px";
  r.setProperty("--ex", (w - 1920) + "px"); r.setProperty("--k", w / 1920);
  const k = w / 1920;                       /* backgrounds: stretched sideways from the stage's left edge */
  for (const id of BG) { const e = $(id); if (!e) continue;
    const ox = e.offsetLeft + parseFloat(getComputedStyle(e).transformOrigin);
    e.style.scale = k === 1 ? "" : `${k} 1`; e.style.translate = k === 1 ? "" : `${ox * (k - 1)}px 0`; } }
const BG = ["t-wall", "t-sm1", "t-sm2", "t-sm3", "m-city", "m-glow", "m-glow2", "m-rays", "m-burst", "m-st1", "m-st2", "m-bush",
            "m-wire1", "m-wire2", "m-wire3", "o-wall", "o-bush"];
addEventListener("resize", fit); fit();
const probe = new Image();
probe.onerror = () => document.body.classList.add("bare");
probe.src = X + "04_ae2__main_menu__vfx__main_menu/main_menu_11.png";
st.m = +Q.get("sel") || 0; st.o = st.m % OPT_PAGES.length; st.screen = "boot";
drawAll();
if (document.fonts) document.fonts.ready.then(() => { if (st.screen === "page") drawPage(); });
const first = (Q.get("screen") || "title").split(":");
if (first[0] === "page") st.r = +Q.get("row") || 0;
go(first[0] === "page" ? "page" : first[0], first[1] || "gfx");
/* ?demo=1: plays a walk through the screens by itself (and lets a headless browser capture the transitions) */
if (Q.has("demo")) [[1500, "start"], [4000, "down"], [4400, "ok"], [6000, "ok"], [7500, "down"], [8000, "right"], [9000, "next"],
                    [10500, "back"], [12000, "back"]].forEach(([ms, k]) => setTimeout(() => input(k), ms));
/* ?freeze=MS: at MS, every transition is put where it should be by then and paused (headless captures, whose virtual
   time does not move the compositor's animations) */
if (Q.has("freeze")) setTimeout(() => document.getAnimations().forEach(a => {
  if (a._t0 === undefined) return; a.pause(); a.currentTime = performance.now() - a._t0; }), +Q.get("freeze"));
