/* pause-game.html, part 1: texts, the in-game settings, the touch pad over the fight and its positions editor.
   The settings mirror the Android app's in-game Options (Settings.tabs(inGame = true): game, graphics, controls; the
   rows marked restart = true only apply when the game starts again) and share launcher-game.html's storage, so a
   change here shows in the launcher mock-up and back. The pad mirrors TouchPad.java / TouchLayout.java.
   URL options: ?lang=en|pt, ?screen=game|pause|opts|page:<gfx|game|ctl>|edit, ?sel=N (the selected item), ?row=N,
   ?mode=arcade|versus|training|trial (the brush word over the pause list: the mode being played), ?wall=full (the
   launcher's whole wall instead of the dimmed fight), ?pad=0 (no touch controls), ?changed=1 (pretend a restart-only
   setting was changed: REINICIAR PARA APLICAR shows), ?still=1 (no animations), ?freeze=MS, ?demo=1.
   The screens, navigation and transitions are in pause-game-ui.js. */
"use strict";
const X = "../../private/ui_extract/";
const Q = new URLSearchParams(location.search);
const STILL = Q.has("still");
const $ = id => document.getElementById(id);
const store = { get(k, d) { try { const v = localStorage.getItem("usf4l." + k); return v === null ? d : JSON.parse(v); } catch (e) { return d; } },
                set(k, v) { try { localStorage.setItem("usf4l." + k, JSON.stringify(v)); } catch (e) { /* private mode */ } } };
const esc = s => String(s).replace(/[&<>"]/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
const nl = s => esc(s).replace(/\n/g, "<br>");

/* ---------------- texts ---------------- */
const T = {
  pt: {
    noassets: "Gráficos do jogo não encontrados: extraia com tools/ui_extract.py e tools/font_extract.py (veja docs/BUILDING.md)",
    resume: "CONTINUAR", poptions: "CONFIGURAÇÕES", pctl: "CONTROLES", pedit: "POSIÇÃO DOS BOTÕES", prestart: "REINICIAR PARA APLICAR",
    phome: "TELA INICIAL", pquit: "SAIR DO JOGO",
    d_resume: "Volta para a luta.", d_poptions: "As configurações que valem durante o jogo:\ngráficos, jogo, controles na tela e online.",
    d_pctl: "Os controles na tela: opacidade, tamanho,\nvibração e as letras do Xbox.",
    d_pedit: "Arraste a alavanca e os botões para onde\nficam os seus dedos.",
    d_prestart: "Reinicia o jogo com as configurações alteradas\n(resolução, vídeos, gráficos).",
    d_phome: "Fecha o jogo e volta para a tela inicial do app.", d_pquit: "Fecha o jogo e o app.",
    o_gfx: "GRÁFICOS", o_game: "JOGO", o_ctl: "CONTROLES", o_net: "ONLINE", nonet: "SEM REDE",
    od_net: "O seu nome, o endereço do outro jogador e o IP deste aparelho.\nValem quando o jogo reinicia.",
    ask_name: "Nome no online (até 32 letras; vazio: o nome do aparelho):", ask_peer: "Endereço do outro jogador (host ou host:porta; vazio: procurar na rede):",
    od_gfx: "Modo, driver da GPU, resolução e as opções gráficas\ndo jogo. Valem quando o jogo reinicia.",
    od_game: "Idioma, vídeos em anime e contador de FPS.", od_ctl: "Os controles na tela: tamanho, opacidade,\nposições, vibração.",
    h_ok: "CONFIRMAR", h_back: "VOLTAR", h_resume: "CONTINUAR", h_change: "MUDAR", h_def: "PADRÃO", h_save: "SALVAR", h_cancel: "CANCELAR",
    h_reset: "RESTAURAR", h_pick: "ESCOLHER", h_move: "MOVER", h_yes: "SIM", h_no: "NÃO",
    on: "LIGADO", off: "DESLIGADO", simple: "SIMPLES", full: "COMPLETO", auto: "AUTOMÁTICO", en: "ENGLISH", pt: "PORTUGUÊS",
    quality: "QUALIDADE", balanced: "EQUILIBRADO", performance: "DESEMPENHO", custom: "PERSONALIZADO", system: "DO CELULAR", turnip: "TURNIP",
    low: "BAIXO", middle: "MÉDIO", high: "ALTO", edit: "EDITAR", reset: "RESTAURAR",
    restart: "REINICIAR", rnote: "Vale quando o jogo reinicia (REINICIAR PARA APLICAR, na pausa).",
    defaults: "Valores padrão restaurados.", resetdone: "Botões de volta à posição inicial.", saved: "Posições salvas.",
    drag: "ARRASTE A ALAVANCA E OS BOTÕES",
    ask_home: "VOLTAR PARA A TELA INICIAL?", ask_restart: "REINICIAR O JOGO AGORA?", ask_quit: "SAIR DO JOGO?",
    ask_sub: "A luta em andamento se perde.",
    leave_home: "TELA INICIAL", leave_restart: "REINICIANDO", leave_quit: "ATÉ A PRÓXIMA LUTA!",
    leave_sub_home: "(no app: o launcher abre; aqui: o mock-up do launcher)", leave_sub: "(no mock-up: a luta volta em seguida)",
  },
  en: {
    noassets: "The game's pictures were not found: extract them with tools/ui_extract.py and tools/font_extract.py (see docs/BUILDING.md)",
    resume: "RESUME", poptions: "SETTINGS", pctl: "CONTROLS", pedit: "BUTTON POSITIONS", prestart: "RESTART TO APPLY",
    phome: "HOME SCREEN", pquit: "QUIT GAME",
    d_resume: "Back to the fight.", d_poptions: "The settings that apply while playing:\ngraphics, game, touch controls and online.",
    d_pctl: "The touch controls: opacity, size,\nvibration and the Xbox letters.",
    d_pedit: "Drag the lever and the buttons where\nyour thumbs are.",
    d_prestart: "Restarts the game with the changed settings\n(resolution, movies, graphics).",
    d_phome: "Closes the game and goes back to the app's home screen.", d_pquit: "Closes the game and the app.",
    o_gfx: "GRAPHICS", o_game: "GAME", o_ctl: "CONTROLS", o_net: "ONLINE", nonet: "NO NETWORK",
    od_net: "Your name, the other player's address and this device's IP.\nThey apply when the game restarts.",
    ask_name: "Online name (up to 32 letters; empty: the device's name):", ask_peer: "Other player's address (host or host:port; empty: search the network):",
    od_gfx: "Mode, GPU driver, resolution and the game's graphics\noptions. They apply when the game restarts.",
    od_game: "Language, anime movies and FPS counter.", od_ctl: "The touch controls: size, opacity,\npositions, vibration.",
    h_ok: "CONFIRM", h_back: "BACK", h_resume: "RESUME", h_change: "CHANGE", h_def: "DEFAULT", h_save: "SAVE", h_cancel: "CANCEL",
    h_reset: "RESET", h_pick: "CHOOSE", h_move: "MOVE", h_yes: "YES", h_no: "NO",
    on: "ON", off: "OFF", simple: "SIMPLE", full: "FULL", auto: "AUTOMATIC", en: "ENGLISH", pt: "PORTUGUÊS",
    quality: "QUALITY", balanced: "BALANCED", performance: "PERFORMANCE", custom: "CUSTOM", system: "PHONE'S", turnip: "TURNIP",
    low: "LOW", middle: "MEDIUM", high: "HIGH", edit: "EDIT", reset: "RESET",
    restart: "RESTART", rnote: "Applies when the game restarts (RESTART TO APPLY, in the pause).",
    defaults: "Default values restored.", resetdone: "Buttons back where they start.", saved: "Positions saved.",
    drag: "DRAG THE LEVER AND THE BUTTONS",
    ask_home: "BACK TO THE HOME SCREEN?", ask_restart: "RESTART THE GAME NOW?", ask_quit: "QUIT THE GAME?",
    ask_sub: "The fight in progress is lost.",
    leave_home: "HOME SCREEN", leave_restart: "RESTARTING", leave_quit: "SEE YOU AT THE NEXT FIGHT!",
    leave_sub_home: "(in the app: the launcher opens; here: the launcher mock-up)", leave_sub: "(in the mock-up: the fight comes back)",
  },
};
const SCALES = { s270: "270p · 25%", s360: "360p · 33%", s540: "540p · 50%", s720: "720p · 67%", s900: "900p · 83%", s1080: "1080p · 100%" };
function lang() { const v = Q.get("lang") || S.lang; return v === "en" || v === "pt" ? v : ((navigator.language || "pt").startsWith("pt") ? "pt" : "en"); }
const t = k => (T[lang()][k] !== undefined ? T[lang()][k] : k);

/* ---------------- settings (Settings.java / Graphics.java, as launcher-game.js keeps them) ---------------- */
const GKEYS = ["gshadow", "gsoft", "gblur", "gdof", "gparticle", "gmodel", "gstage"];
const PRESET = { quality: ["high", "high", "high", "on", "high", "high", "high", "s720", false],
                 balanced: ["middle", "low", "low", "on", "middle", "high", "high", "s720", true],
                 performance: ["low", "off", "off", "off", "low", "high", "high", "s540", true] };
const DEF = { lang: "auto", movies: true, fps: "off", autostart: false, gmode: "performance", gdriver: "auto",
              touch: true, hide: true, opacity: 70, size: 100, haptics: true, letters: false, net: true, netname: "", netpeer: "" };
/* the device's name for the lobby when none was typed (the app: Build.MODEL), and its addresses (the app: Online.java) */
const DEVNAME = "SM-P610", MYIP = "192.168.0.23 · 192.168.128.47";
const S = Object.assign({}, DEF, store.get("settings", {}));
const preset = m => PRESET[m] || PRESET.performance;
function gget(k) {
  const p = preset(S.gmode === "custom" ? "performance" : S.gmode);
  const d = k === "glean" ? p[8] : k === "scale" ? p[7] : p[GKEYS.indexOf(k)];
  return S.gmode === "custom" && S["c_" + k] !== undefined ? S["c_" + k] : d;
}
function gset(k, v) {
  if (k === "gmode") {
    S.gmode = v;
    if (v !== "custom") { const p = preset(v); GKEYS.forEach((g, i) => S["c_" + g] = p[i]); S.c_scale = p[7]; S.c_glean = p[8]; }
  } else {
    if (S.gmode !== "custom") GKEYS.concat(["glean", "scale"]).forEach(g => S["c_" + g] = gget(g));
    S.gmode = "custom"; S["c_" + k] = v;
  }
}
const isG = k => k === "scale" || k === "glean" || GKEYS.includes(k);
const get = k => (isG(k) ? gget(k) : S[k]);
function set(k, v) { if (isG(k) || k === "gmode") gset(k, v); else S[k] = v; store.set("settings", S); }

/* a row: [key, type, pt label, en label, pt description, en description, values | {min,max} | caption]; rs: restart-only */
const R = (key, type, pt, en, dpt, den, x, rs) => ({ key, type, pt, en, dpt, den, x, rs: !!rs });
const ON_OFF = ["off", "on"], LMH = ["low", "middle", "high"], OLMH = ["off", "low", "middle", "high"];
const PAGES = {
  gfx: { t: "o_gfx", rows: [
    R("gmode", "choice", "MODO", "MODE", "Qualidade: o jogo como no PC. Desempenho: 60 fps em celulares\nmais fracos. Mudar uma opção abaixo o deixa Personalizado.", "Quality: the game as on PC. Performance: 60 fps on weaker phones.\nChanging an option below makes it Custom.", ["quality", "balanced", "performance", "custom"], 1),
    R("gdriver", "choice", "DRIVER DA GPU", "GPU DRIVER", "Automático: Turnip nas Adreno cujo driver não tem o formato\nde textura do jogo; senão o do celular.", "Automatic: Turnip on Adrenos whose own driver lacks the game's\ntexture format, else the phone's.", ["auto", "system", "turnip"], 1),
    R("scale", "choice", "ESCALA DE RESOLUÇÃO", "RESOLUTION SCALE", "Em que resolução o jogo desenha: menor é mais rápido.", "What the game draws at: lower is faster.", Object.keys(SCALES), 1),
    R("gshadow", "choice", "SOMBRAS", "SHADOWS", "As sombras dos personagens.", "The characters' shadows.", OLMH, 1),
    R("gsoft", "choice", "SOMBRAS SUAVES", "SOFT SHADOWS", "Bordas das sombras desfocadas.", "Blurred shadow edges.", OLMH, 1),
    R("gblur", "choice", "DESFOQUE DE MOVIMENTO", "MOTION BLUR", "Desfoque nos golpes rápidos.", "Blur on fast moves.", OLMH, 1),
    R("gdof", "choice", "PROFUNDIDADE DE CAMPO", "DEPTH OF FIELD", "O fundo levemente fora de foco.", "The background slightly out of focus.", ON_OFF, 1),
    R("gparticle", "choice", "EFEITOS", "EFFECTS", "Faíscas, poeira e efeitos de golpe.", "Sparks, dust and hit effects.", LMH, 1),
    R("gmodel", "choice", "PERSONAGENS", "CHARACTERS", "O detalhe dos personagens.", "The characters' detail.", LMH, 1),
    R("gstage", "choice", "CENÁRIOS", "STAGES", "O detalhe dos cenários.", "The stages' detail.", LMH, 1),
    R("glean", "toggle", "LEITURA DE TEXTURAS LEVE", "LEAN TEXTURE READS", "Leitura de texturas mais simples nos shaders\n(mais rápido em GPUs fracas, a mesma imagem).", "Simpler texture reads in the shaders\n(faster on weak GPUs, the same picture).", null, 1),
  ] },
  game: { t: "o_game", rows: [
    R("lang", "choice", "IDIOMA", "LANGUAGE", "O idioma do app. Automático segue o aparelho.", "The app's language. Automatic follows the device.", ["auto", "en", "pt"]),
    R("movies", "toggle", "VÍDEOS EM ANIME", "ANIME MOVIES", "As aberturas e finais animados do jogo. Desligado: são pulados.", "The game's animated intros and endings. Off: they are skipped.", null, 1),
    R("fps", "choice", "CONTADOR DE FPS", "FPS COUNTER", "Mostra a taxa de quadros no alto da tela. Vale na hora.", "Shows the frame rate at the top of the screen. Applies at once.", ["off", "simple", "full"]),
  ] },
  ctl: { t: "o_ctl", rows: [
    R("touch", "toggle", "CONTROLES NA TELA", "ON-SCREEN CONTROLS", "A alavanca de arcade e os oito botões (jogador 1).", "The arcade lever and the eight buttons (player 1)."),
    R("hide", "toggle", "ESCONDER COM CONTROLE", "HIDE WITH A CONTROLLER", "Escondidos enquanto um controle está conectado.", "Hidden while a controller is connected."),
    R("opacity", "range", "OPACIDADE", "OPACITY", "O quanto os botões são transparentes.", "How see-through the buttons are.", { min: 30, max: 100 }),
    R("size", "range", "TAMANHO", "SIZE", "O tamanho da alavanca e dos botões.", "How big the lever and the buttons are.", { min: 70, max: 130 }),
    R("edit", "action", "POSIÇÃO DOS BOTÕES", "BUTTON POSITIONS", "Arraste a alavanca e os botões para onde ficam os seus dedos.", "Drag the lever and the buttons where your thumbs are.", "edit"),
    R("reset", "action", "RESTAURAR POSIÇÕES", "RESET POSITIONS", "Devolve os botões para a posição inicial.", "Put the buttons back where they start.", "reset"),
    R("haptics", "toggle", "VIBRAÇÃO", "VIBRATION", "Uma vibração curta a cada toque (aqui: o controle vibra, se puder).", "A short vibration on each press (here: the gamepad rumbles, if it can)."),
    R("letters", "toggle", "LETRAS DO XBOX", "XBOX LETTERS", "Mostra qual botão do Xbox é cada um (X Y RB LB / A B RT LT),\ncomo nas dicas do jogo.", "Show which Xbox button each one is (X Y RB LB / A B RT LT),\nas the game's hints."),
  ] },
  net: { t: "o_net", rows: [
    R("net", "toggle", "ONLINE", "ONLINE", "Partidas pela rede com outro aparelho que rode o port\n(Partida Ranqueada, Partida Rápida). Desligado: só offline.", "Matches over the network with another device running the port\n(Ranked Match, Quick Match). Off: offline only.", null, 1),
    R("netname", "text", "NOME NO ONLINE", "ONLINE NAME", "Como o outro jogador vê você no lobby (até 32 letras).\nToque ou confirme para escrever.", "How the other player sees you in the lobby (up to 32 letters).\nTap or confirm to type it.", "", 1),
    R("netpeer", "text", "ENDEREÇO DO OUTRO JOGADOR", "OTHER PLAYER'S ADDRESS", "Opcional: o IP do outro aparelho (host ou host:porta).\nVazio: procura sozinho na rede local.", "Optional: the other device's IP (host or host:port).\nEmpty: it searches the local network by itself.", "auto", 1),
    R("netip", "info", "ESTE APARELHO", "THIS DEVICE", "Os endereços deste aparelho na rede: digite um deles\ndo outro lado, em Endereço do outro jogador.", "This device's addresses on the network: type one of them\non the other side, in Other player's address.", "ip"),
  ] },
};
const OPT_PAGES = ["gfx", "game", "ctl", "net"];
/* the values the running game started with: a restart-only row that differs gets the REINICIAR badge */
const STARTED = {};
for (const p of OPT_PAGES) for (const r of PAGES[p].rows) if (r.rs) STARTED[r.key] = get(r.key);
if (Q.has("changed")) STARTED.movies = !get("movies");
const changed = r => r.rs && STARTED[r.key] !== get(r.key);
const restartNeeded = () => OPT_PAGES.some(p => PAGES[p].rows.some(changed));

/* the pause list (PauseView.items(): resume, options, button positions, restart to apply when needed, home screen;
   CONTROLS and QUIT GAME are new, to decide) */
function pauseItems() {
  return ["resume", "poptions", "pctl", "pedit"].concat(restartNeeded() ? ["prestart"] : [], ["phome", "pquit"]);
}

/* ---------------- the touch pad (TouchLayout's places on the 1170 x 540 stage, as fractions of the screen) ---------------- */
const PADN = ["stick", "LP", "MP", "HP", "3P", "LK", "MK", "HK", "3K", "START", "BACK", "MENU"];
const PADDEF = [[190, 372], [816, 368], [900, 344], [986, 352], [1072, 362], [816, 454], [900, 430], [986, 438], [1072, 448],
                [998, 30], [68, 30], [1116, 30]];
const XB = { LP: "X", MP: "Y", HP: "RB", "3P": "LB", LK: "A", MK: "B", HK: "RT", "3K": "LT" };
let POS = store.get("padpos", null);                         /* {name: [fx, fy]} or null = the defaults */
const posOf = n => (POS && POS[n]) || [PADDEF[PADN.indexOf(n)][0] / 1170, PADDEF[PADN.indexOf(n)][1] / 540];
const stageW = () => $("stage").offsetWidth;
const pad = { visible: true, gamepad: false };
function drawPad() {
  const el = $("g-pad"), W = stageW(), s = get("size") / 100;
  let h = "";
  for (const n of PADN) {
    const [fx, fy] = posOf(n), x = fx * W, y = fy * 1080;
    if (n === "stick") h += `<div class="gate" data-n="stick" style="left:${x}px;top:${y}px;transform:scale(${s})"><div class="shaft"></div><div class="ball"></div></div>`;
    else if (XB[n]) h += `<div class="pbtn" data-n="${n}" style="left:${x}px;top:${y}px;transform:scale(${s})"><div class="cap"><b>${n}${get("letters") ? `<small>${XB[n]}</small>` : ""}</b></div></div>`;
    else h += `<div class="pkey${n === "MENU" ? " menu" : ""}" data-n="${n}" style="left:${x}px;top:${y}px">${n}</div>`;
  }
  el.innerHTML = h;
  el.style.opacity = get("opacity") / 100;
  padShown();
}
/* TouchPad is shown when ON-SCREEN CONTROLS is on, unless a controller is connected and HIDE WITH A CONTROLLER is on */
function padShown() {
  const on = !Q.has("pad") || Q.get("pad") !== "0";
  $("g-pad").classList.toggle("hidden", !(on && pad.visible && get("touch") && !(pad.gamepad && get("hide"))));
}
/* the FPS counter: simple = fps and frame time; full = also the worst frame and the CPU time (FpsView) */
function drawFps() {
  const m = get("fps"), el = $("g-fps");
  el.classList.toggle("on", m !== "off");
  const f = 59 + Math.round(Math.random()), ms = (16.4 + Math.random() * .4).toFixed(1);
  el.innerHTML = `<b>${f}</b> fps · ${ms} ms` + (m === "full" ? ` · worst ${(18 + Math.random() * 4).toFixed(1)} ms · CPU ${(9 + Math.random()).toFixed(1)} ms` : "");
}
setInterval(drawFps, 500);

/* pressing the pad while playing: the buttons light up, the lever leans (8 directions); MENU opens the pause */
let onMenuKey = () => {};
$("g-pad").addEventListener("pointerdown", e => {
  if (document.body.classList.contains("editing")) return;
  const b = e.target.closest(".pbtn,.pkey,.gate");
  if (!b) return;
  e.preventDefault();
  if (b.dataset.n === "MENU") { onMenuKey(); return; }
  if (get("haptics") && navigator.vibrate) navigator.vibrate(12);
  if (!b.classList.contains("gate")) { b.classList.add("down"); const up = () => { b.classList.remove("down"); removeEventListener("pointerup", up); }; addEventListener("pointerup", up); return; }
  const ball = b.querySelector(".ball"), r = b.getBoundingClientRect(), cx = r.left + r.width / 2, cy = r.top + r.height / 2;
  const move = m => {
    const dx = m.clientX - cx, dy = m.clientY - cy;
    if (Math.hypot(dx, dy) < r.width * .06) { ball.style.transform = ""; return; }
    const a = Math.round(Math.atan2(dy, dx) / (Math.PI / 4)) * (Math.PI / 4);
    ball.style.transform = `translate(${Math.cos(a) * 68}px,${Math.sin(a) * 68}px)`;
  };
  move(e);
  const up = () => { ball.style.transform = ""; removeEventListener("pointermove", move); removeEventListener("pointerup", up); };
  addEventListener("pointermove", move); addEventListener("pointerup", up);
});

/* ---------------- the button positions editor (EditorView: drag; SAVE / CANCEL / RESET) ---------------- */
const ed = { pick: 0, before: null };
function editStart() { ed.before = POS ? JSON.parse(JSON.stringify(POS)) : null; ed.pick = 0; document.body.classList.add("editing"); drawPad(); editPick(0); }
function editEnd(save) {
  if (!save) POS = ed.before;
  else store.set("padpos", POS);
  document.body.classList.remove("editing"); drawPad();
}
function editReset() { POS = null; drawPad(); editPick(ed.pick); }
function editPick(i) {
  ed.pick = (i + PADN.length) % PADN.length;
  for (const el of $("g-pad").children) el.classList.toggle("picked", el.dataset.n === PADN[ed.pick]);
}
function editMove(dx, dy) {                                  /* the gamepad / keys: the picked control, 12 px a step */
  const n = PADN[ed.pick], [fx, fy] = posOf(n), W = stageW();
  POS = Object.assign({}, POS || {});
  POS[n] = [Math.max(.02, Math.min(.98, fx + dx * 12 / W)), Math.max(.03, Math.min(.97, fy + dy * 12 / 1080))];
  drawPad(); editPick(ed.pick);
}
$("g-pad").addEventListener("pointerdown", e => {
  if (!document.body.classList.contains("editing")) return;
  const b = e.target.closest("[data-n]");
  if (!b) return;
  e.preventDefault();
  editPick(PADN.indexOf(b.dataset.n));
  const n = b.dataset.n, k = $("stage").getBoundingClientRect().height / 1080, r0 = $("stage").getBoundingClientRect();
  const move = m => {
    POS = Object.assign({}, POS || {});
    POS[n] = [Math.max(.02, Math.min(.98, (m.clientX - r0.left) / k / stageW())), Math.max(.03, Math.min(.97, (m.clientY - r0.top) / k / 1080))];
    b.style.left = POS[n][0] * stageW() + "px"; b.style.top = POS[n][1] * 1080 + "px";
  };
  const up = () => { removeEventListener("pointermove", move); removeEventListener("pointerup", up); };
  addEventListener("pointermove", move); addEventListener("pointerup", up);
});
