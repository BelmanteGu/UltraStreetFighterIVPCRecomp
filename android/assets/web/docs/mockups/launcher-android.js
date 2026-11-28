/* launcher-game.html in the Android app (LauncherActivity adds this file after the page's own scripts; the browser
   never loads it). It makes the page's model the app's: the settings are read and written through the "USF" bridge
   (LauncherBridge.java: Settings.java, Graphics.java, TouchLayout), the game folder is the one the app uses (chosen
   in the system's folder picker), JOGAR starts the game, SAIR closes the app, the actions (button positions, saves,
   diagnostics, achievements) are the app's, Statistics shows what the native StatsView showed. The activity hands
   the controller's and the Back key's presses to usfKey() (the page's Gamepad API poll is turned off here so a press
   counts once) and its news to usfEvent().
   What it does not do: change the page's look, or keep anything in localStorage that the app does not also keep. */
"use strict";
(function () {
  const A = window.USF;
  if (!A) return;
  const J = s => { try { return JSON.parse(s); } catch (e) { return null; } };
  try { Object.defineProperty(navigator, "getGamepads", { value: () => [] }); } catch (e) { /* the activity's keys only */ }

  /* texts that differ in the app */
  Object.assign(T.pt, { imp_s: "Copie a pasta da Steam para o aparelho e escolha-a: Super Street Fighter IV - Arcade Edition (com a DLC Ultra).",
    picker: "Escolha a pasta do jogo na janela do Android.", foot_r: "Arquivos do seu jogo da Steam: nada sai do aparelho",
    noassets: "As imagens do jogo vêm da pasta dele: escolha a pasta do jogo" });
  Object.assign(T.en, { imp_s: "Copy the Steam folder to the device and choose it: Super Street Fighter IV - Arcade Edition (with the Ultra DLC).",
    picker: "Choose the game's folder in Android's window.", foot_r: "Files from your own Steam game: nothing leaves the device",
    noassets: "The game's pictures come from its folder: choose the game's folder" });
  const d = { pt: "Lidas do save do jogo neste aparelho.", en: "Read from the game's save on this device." };
  PAGES.stats.rows = [
    R("s_time", "info", "TEMPO DE JOGO", "PLAY TIME", "O tempo com o jogo aberto neste aparelho.", "The time with the game open on this device.", "—"),
    R("s_sessions", "info", "SESSÕES", "SESSIONS", "Quantas vezes o jogo foi aberto.", "How many times the game was opened.", "—"),
    R("s_avg", "info", "FPS MÉDIO", "AVERAGE FPS", "A taxa de quadros média da última sessão.", "The last session's average frame rate.", "—"),
    R("s_low", "info", "1% MAIS BAIXO", "1% LOW", "Os quadros mais lentos da última sessão: quanto mais perto\nda média, mais suave.", "The last session's slowest frames: the closer to the\naverage, the smoother.", "—"),
  ];
  PAGES.ach.rows[0].dpt = d.pt; PAGES.ach.rows[0].den = d.en;
  const sd = PAGES.saves.rows.find(r => r.key === "savedir");
  if (sd) Object.assign(sd, { pt: "SAVES", en: "SAVES", dpt: "O que o jogo já salvou neste aparelho (a pasta do app).", den: "What the game has saved on this device (the app's folder)." });

  /* settings: the app's values, every change written through */
  const pull = () => Object.assign(S, J(A.settings()) || {});
  Object.assign(DEF, J(A.defaults()) || {});
  pull();
  const set0 = set;
  set = (k, v) => { set0(k, v); A.set(k, String(v)); pull(); };
  defaults = function () {
    if (st.page === "gfx") { set("gmode", "performance"); set("gdriver", "auto"); }
    PAGES[st.page].rows.forEach(r => { if (r.key in DEF && !isG(r.key) && r.key !== "gmode") set(r.key, DEF[r.key]); });
    drawAll(); msg(t("defaults"));
  };

  /* the game folder and the info rows */
  let INFO = {};
  const pullGame = () => { game = J(A.game()); };
  const pullInfo = () => { INFO = J(A.info()) || {}; };
  pullGame(); pullInfo();
  const shown0 = shown;
  shown = row => row.type === "info" && INFO[row.key] !== undefined ? INFO[row.key] : row.x === "dir" ? (INFO.f_dir || t("none")) : shown0(row);
  $("t-file").addEventListener("click", e => { e.preventDefault(); A.pickFolder(); });   /* the label and input("ok") */

  /* JOGAR, SAIR and the actions */
  const confirm0 = confirmMenu;
  confirmMenu = function () {
    const k = MENU[st.m][0];
    if (k === "m_play") {
      const why = A.canPlay();
      if (why) { msg(why); return; }
      go("load"); setTimeout(() => A.play(), 700); return;      /* the game's "now loading", then the game */
    }
    if (k === "m_quit") { msg(t("quit")); setTimeout(() => A.quit(), 900); return; }
    pullInfo(); confirm0();
  };
  const action0 = action;
  action = function () {
    const r = r0();
    if (r.type === "action") A.action(r.key); else action0();
  };

  /* from the activity */
  window.usfKey = k => {
    if (k === "back" && st.screen === "title" && !st.busy) { A.quit(); return; }
    input(k);
  };
  window.usfEvent = e => {
    if (e.reload) { location.reload(); return; }
    if (e.game) { pullGame(); if (st.screen === "title") titleState(); }
    if (e.info) { pullInfo(); if (st.screen === "page") drawPage(); }
    if (e.settings) { pull(); drawAll(); }
    if (e.status !== undefined && st.screen === "title") status(esc(e.status), e.ok);
    if (e.msg) msg(e.msg);
  };
  const style = document.createElement("style");                 /* the app's messages can be longer */
  style.textContent = "#o-msg { white-space: normal; max-width: 1400px; }";
  document.head.appendChild(style);
  drawAll();
})();
