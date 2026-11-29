/* launcher-game.html, part 1: texts, settings and the import of the game's files.
   Settings mirror the Android launcher (android/java/io/github/belmantegu/usfivpc/Settings.java, Graphics.java) and are
   kept in this browser's localStorage. URL options: ?lang=en|pt, ?screen=title|menu|opts|page:<id>, ?sel=N, ?ready=1,
   ?still=1 (no animations: for screenshots). The screens, navigation and transitions are in launcher-game-ui.js. */
"use strict";
const X = "../../private/ui_extract/";
const Q = new URLSearchParams(location.search);
const STILL = Q.has("still");
const $ = id => document.getElementById(id);
const store = { get(k, d) { try { const v = localStorage.getItem("usf4l." + k); return v === null ? d : JSON.parse(v); } catch (e) { return d; } },
                set(k, v) { try { localStorage.setItem("usf4l." + k, JSON.stringify(v)); } catch (e) { /* private mode */ } } };

/* ---------------- texts ---------------- */
const T = {
  pt: {
    imp_h: "IMPORTAR ARQUIVOS DO JOGO", imp_s: "Escolha ou arraste a pasta da Steam: Super Street Fighter IV - Arcade Edition (com a DLC Ultra).",
    imp_pick: "ESCOLHER PASTA", ready: "JOGO PRONTO", checking: "VERIFICANDO...", bad: "PASTA SEM SSFIV.exe / resource: ESCOLHA A PASTA DO JOGO",
    noultra: "JOGO PRONTO (SEM A DLC ULTRA: dlc/04_ae2)",
    foot_l: "Recompilação estática para Linux e Android", foot_r: "Arquivos do seu jogo da Steam: nada é enviado",
    noassets: "Gráficos do jogo não encontrados: extraia com tools/ui_extract.py e tools/font_extract.py (veja docs/BUILDING.md)",
    m_menu: "MENU PRINCIPAL", press: "APERTE START", m_play: "JOGAR", m_opts: "CONFIGURAÇÕES", m_ach: "CONQUISTAS", m_stats: "ESTATÍSTICAS", m_files: "ARQUIVOS DO JOGO", m_about: "SOBRE", m_quit: "SAIR",
    d_play: "Abre o Ultra Street Fighter IV com as configurações\nabaixo. Pausa e Tela inicial trazem este menu de volta.",
    d_opts: "Gráficos, jogo, controles na tela e saves.", d_ach: "As conquistas da Steam que o jogo desbloqueou,\nguardadas no seu save.",
    d_stats: "Partidas, vitórias e tempo de jogo deste aparelho.", d_files: "A pasta do jogo que o launcher usa:\nver, verificar ou importar de novo.",
    d_about: "Versão, licenças e onde ficam os arquivos.", d_quit: "Fecha o launcher.",
    o_gfx: "GRÁFICOS", o_game: "JOGO", o_ctl: "CONTROLES", o_net: "ONLINE", o_saves: "SAVES", o_about: "SOBRE",
    od_net: "Partidas pela rede: o seu nome, o endereço do outro jogador e o IP\ndeste aparelho. O firewall do PC pode bloquear uma partida criada\nno PC: crie-a no tablet (ou libere UDP 47610-47625 no PC).",
    play: "JOGAR", nonet: "SEM REDE", achtest: "No app: o jogo abre e desbloqueia as conquistas sozinho (TESTE).",
    ask_name: "Nome no online (até 32 letras; vazio: o nome do aparelho):", ask_peer: "Endereço do outro jogador (host ou host:porta; vazio: procurar na rede):",
    od_gfx: "Modo, driver da GPU, resolução e as opções\ngráficas do próprio jogo.", od_game: "Idioma, vídeos em anime e contador de FPS.",
    od_ctl: "Os controles na tela: tamanho, opacidade,\nposições, vibração.", od_saves: "Backup e restauração do seu progresso.",
    od_about: "A versão deste launcher.",
    h_ok: "CONFIRMAR", h_back: "VOLTAR", h_change: "MUDAR", h_def: "PADRÃO", h_page: "PÁGINA", h_start: "COMEÇAR",
    ver: "ULTRA (1.05)", loading: 0, defaults: "Valores padrão restaurados.", done: "Feito.", restart: "Vale na próxima abertura do jogo.",
    quit: "Até a próxima luta!", picker: "Escolha a pasta do jogo na janela do navegador.",
    on: "LIGADO", off: "DESLIGADO", simple: "SIMPLES", full: "COMPLETO", auto: "AUTOMÁTICO", en: "ENGLISH", pt: "PORTUGUÊS",
    quality: "QUALIDADE", balanced: "EQUILIBRADO", performance: "DESEMPENHO", custom: "PERSONALIZADO", system: "DO CELULAR", turnip: "TURNIP",
    low: "BAIXO", middle: "MÉDIO", high: "ALTO", choose: "ESCOLHER", save: "SALVAR", restore: "RESTAURAR", edit: "EDITAR", reset: "RESTAURAR",
    open: "ABRIR", reimport: "IMPORTAR", yes: "OK", no: "FALTA", none: "NENHUMA",
  },
  en: {
    imp_h: "IMPORT THE GAME'S FILES", imp_s: "Choose or drop the Steam folder: Super Street Fighter IV - Arcade Edition (with the Ultra DLC).",
    imp_pick: "CHOOSE FOLDER", ready: "GAME READY", checking: "CHECKING...", bad: "NO SSFIV.exe / resource IN IT: CHOOSE THE GAME'S FOLDER",
    noultra: "GAME READY (WITHOUT THE ULTRA DLC: dlc/04_ae2)",
    foot_l: "Static recompilation for Linux and Android", foot_r: "Files from your own Steam game: nothing is uploaded",
    noassets: "The game's pictures were not found: extract them with tools/ui_extract.py and tools/font_extract.py (see docs/BUILDING.md)",
    m_menu: "MAIN MENU", press: "PRESS START", m_play: "PLAY", m_opts: "SETTINGS", m_ach: "ACHIEVEMENTS", m_stats: "STATISTICS", m_files: "GAME FILES", m_about: "ABOUT", m_quit: "QUIT",
    d_play: "Starts Ultra Street Fighter IV with the settings\nbelow. Pause, then Home screen, brings this menu back.",
    d_opts: "Graphics, game, touch controls and saves.", d_ach: "The Steam achievements the game unlocked,\nkept in your save.",
    d_stats: "Matches, wins and play time on this device.", d_files: "The game folder the launcher uses:\nsee it, check it or import it again.",
    d_about: "Version, licenses and where the files are.", d_quit: "Closes the launcher.",
    o_gfx: "GRAPHICS", o_game: "GAME", o_ctl: "CONTROLS", o_net: "ONLINE", o_saves: "SAVES", o_about: "ABOUT",
    od_net: "Matches over the network: your name, the other player's address and\nthis device's IP. The PC's firewall may block a match created on\nthe PC: create it on the tablet (or allow UDP 47610-47625 on the PC).",
    play: "PLAY", nonet: "NO NETWORK", achtest: "In the app: the game starts and unlocks the achievements by itself (TEST).",
    ask_name: "Online name (up to 32 letters; empty: the device's name):", ask_peer: "Other player's address (host or host:port; empty: search the network):",
    od_gfx: "Mode, GPU driver, resolution and the game's\nown graphics options.", od_game: "Language, anime movies and FPS counter.",
    od_ctl: "The touch controls: size, opacity,\npositions, vibration.", od_saves: "Back up and restore your progress.",
    od_about: "This launcher's version.",
    h_ok: "CONFIRM", h_back: "BACK", h_change: "CHANGE", h_def: "DEFAULT", h_page: "PAGE", h_start: "START",
    ver: "ULTRA (1.05)", loading: 9, defaults: "Default values restored.", done: "Done.", restart: "Applies at the next game start.",
    quit: "See you at the next fight!", picker: "Choose the game's folder in the browser's window.",
    on: "ON", off: "OFF", simple: "SIMPLE", full: "FULL", auto: "AUTOMATIC", en: "ENGLISH", pt: "PORTUGUÊS",
    quality: "QUALITY", balanced: "BALANCED", performance: "PERFORMANCE", custom: "CUSTOM", system: "PHONE'S", turnip: "TURNIP",
    low: "LOW", middle: "MEDIUM", high: "HIGH", choose: "CHOOSE", save: "SAVE", restore: "RESTORE", edit: "EDIT", reset: "RESET",
    open: "OPEN", reimport: "IMPORT", yes: "OK", no: "MISSING", none: "NONE",
  },
};
const SCALES = { s270: "270p · 25%", s360: "360p · 33%", s540: "540p · 50%", s720: "720p · 67%", s900: "900p · 83%", s1080: "1080p · 100%" };
function lang() { const v = Q.get("lang") || S.lang; return v === "en" || v === "pt" ? v : ((navigator.language || "pt").startsWith("pt") ? "pt" : "en"); }
const t = k => (T[lang()][k] !== undefined ? T[lang()][k] : k);

/* ---------------- settings (Settings.java / Graphics.java) ---------------- */
const GKEYS = ["gshadow", "gsoft", "gblur", "gdof", "gparticle", "gmodel", "gstage"];
const PRESET = { quality: ["high", "high", "high", "on", "high", "high", "high", "s720", false],
                 balanced: ["middle", "low", "low", "on", "middle", "high", "high", "s720", true],
                 performance: ["low", "off", "off", "off", "low", "high", "high", "s540", true] };
const DEF = { lang: "auto", movies: true, fps: "off", autostart: false, gmode: "performance", gdriver: "auto",
              touch: true, hide: true, opacity: 70, size: 100, haptics: true, letters: false, net: true, netname: "", netpeer: "" };
/* the device's name for the lobby when none was typed (the app: Build.MODEL), and its addresses (the app: Online.java) */
const DEVNAME = "SM-P610", MYIP = "192.168.0.23 · 192.168.128.47";
const S = Object.assign({}, DEF, store.get("settings", {}));
function preset(m) { return PRESET[m] || PRESET.performance; }
function gget(k) {                                        /* a graphics value: stored when Custom, else the mode's */
  const p = preset(S.gmode === "custom" ? "performance" : S.gmode);
  const d = k === "glean" ? p[8] : k === "scale" ? p[7] : p[GKEYS.indexOf(k)];
  return S.gmode === "custom" && S["c_" + k] !== undefined ? S["c_" + k] : d;
}
function gset(k, v) {
  if (k === "gmode") {
    S.gmode = v;
    if (v !== "custom") { const p = preset(v); GKEYS.forEach((g, i) => S["c_" + g] = p[i]); S.c_scale = p[7]; S.c_glean = p[8]; }
  } else {
    if (S.gmode !== "custom") { GKEYS.concat(["glean", "scale"]).forEach(g => S["c_" + g] = gget(g)); }
    S.gmode = "custom"; S["c_" + k] = v;
  }
}
const isG = k => k === "scale" || k === "glean" || GKEYS.includes(k);
function get(k) { return isG(k) ? gget(k) : S[k]; }
function set(k, v) { if (isG(k) || k === "gmode") gset(k, v); else S[k] = v; store.set("settings", S); }

/* a row: [key, type, pt label, en label, pt description, en description, values | {min,max} | caption | a text's word
   when empty]; a text row (the online name, the other player's address) is typed in a prompt (the app: TextAsk) */
const R = (key, type, pt, en, dpt, den, x) => ({ key, type, pt, en, dpt, den, x });
const ON_OFF = ["off", "on"], LMH = ["low", "middle", "high"], OLMH = ["off", "low", "middle", "high"];
const PAGES = {
  gfx: { t: "o_gfx", rows: [
    R("gmode", "choice", "MODO", "MODE", "Qualidade: o jogo como no PC. Desempenho: 60 fps em celulares\nmais fracos. Mudar uma opção abaixo o deixa Personalizado.", "Quality: the game as on PC. Performance: 60 fps on weaker phones.\nChanging an option below makes it Custom.", ["quality", "balanced", "performance", "custom"]),
    R("gdriver", "choice", "DRIVER DA GPU", "GPU DRIVER", "Automático: Turnip nas Adreno cujo driver não tem o formato\nde textura do jogo; senão o do celular.", "Automatic: Turnip on Adrenos whose own driver lacks the game's\ntexture format, else the phone's.", ["auto", "system", "turnip"]),
    R("scale", "choice", "ESCALA DE RESOLUÇÃO", "RESOLUTION SCALE", "Em que resolução o jogo desenha: menor é mais rápido.\nVale na próxima abertura.", "What the game draws at: lower is faster.\nApplies at the next start.", Object.keys(SCALES)),
    R("gshadow", "choice", "SOMBRAS", "SHADOWS", "As sombras dos personagens.", "The characters' shadows.", OLMH),
    R("gsoft", "choice", "SOMBRAS SUAVES", "SOFT SHADOWS", "Bordas das sombras desfocadas.", "Blurred shadow edges.", OLMH),
    R("gblur", "choice", "DESFOQUE DE MOVIMENTO", "MOTION BLUR", "Desfoque nos golpes rápidos.", "Blur on fast moves.", OLMH),
    R("gdof", "choice", "PROFUNDIDADE DE CAMPO", "DEPTH OF FIELD", "O fundo levemente fora de foco.", "The background slightly out of focus.", ON_OFF),
    R("gparticle", "choice", "EFEITOS", "EFFECTS", "Faíscas, poeira e efeitos de golpe.", "Sparks, dust and hit effects.", LMH),
    R("gmodel", "choice", "PERSONAGENS", "CHARACTERS", "O detalhe dos personagens.", "The characters' detail.", LMH),
    R("gstage", "choice", "CENÁRIOS", "STAGES", "O detalhe dos cenários.", "The stages' detail.", LMH),
    R("glean", "toggle", "LEITURA DE TEXTURAS LEVE", "LEAN TEXTURE READS", "Leitura de texturas mais simples nos shaders\n(mais rápido em GPUs fracas, a mesma imagem).", "Simpler texture reads in the shaders\n(faster on weak GPUs, the same picture)."),
  ] },
  game: { t: "o_game", rows: [
    R("lang", "choice", "IDIOMA", "LANGUAGE", "O idioma do launcher. Automático segue o aparelho.", "The launcher's language. Automatic follows the device.", ["auto", "en", "pt"]),
    R("movies", "toggle", "VÍDEOS EM ANIME", "ANIME MOVIES", "As aberturas e finais animados do jogo. Desligado: são pulados.", "The game's animated intros and endings. Off: they are skipped."),
    R("fps", "choice", "CONTADOR DE FPS", "FPS COUNTER", "Mostra a taxa de quadros na tela durante o jogo.", "Shows the frame rate on screen while playing.", ["off", "simple", "full"]),
    R("autostart", "toggle", "ABRIR JOGO DIRETAMENTE", "OPEN GAME DIRECTLY", "Abrir o app já inicia o jogo. Pausa e Tela inicial\ntrazem este menu de volta.", "Opening the app starts the game at once.\nPause, then Home screen, brings this menu back."),
  ] },
  ctl: { t: "o_ctl", rows: [
    R("touch", "toggle", "CONTROLES NA TELA", "ON-SCREEN CONTROLS", "A alavanca de arcade e os oito botões (jogador 1).", "The arcade lever and the eight buttons (player 1)."),
    R("hide", "toggle", "ESCONDER COM CONTROLE", "HIDE WITH A CONTROLLER", "Escondidos enquanto um controle está conectado.", "Hidden while a controller is connected."),
    R("opacity", "range", "OPACIDADE", "OPACITY", "O quanto os botões são transparentes.", "How see-through the buttons are.", { min: 30, max: 100 }),
    R("size", "range", "TAMANHO", "SIZE", "O tamanho da alavanca e dos botões.", "How big the lever and the buttons are.", { min: 70, max: 130 }),
    R("edit", "action", "POSIÇÃO DOS BOTÕES", "BUTTON POSITIONS", "Arraste a alavanca e os botões para onde ficam os seus dedos.", "Drag the lever and the buttons where your thumbs are.", "edit"),
    R("reset", "action", "RESTAURAR POSIÇÕES", "RESET POSITIONS", "Devolve os botões para a posição inicial.", "Put the buttons back where they start.", "reset"),
    R("haptics", "toggle", "VIBRAÇÃO", "VIBRATION", "Uma vibração curta a cada toque.", "A short vibration on each press."),
    R("letters", "toggle", "LETRAS DO XBOX", "XBOX LETTERS", "Mostra qual botão do Xbox é cada um (X Y RB LB / A B RT LT),\ncomo nas dicas do jogo.", "Show which Xbox button each one is (X Y RB LB / A B RT LT),\nas the game's hints."),
  ] },
  net: { t: "o_net", rows: [
    R("net", "toggle", "ONLINE", "ONLINE", "Partidas pela rede com outro aparelho que rode o port\n(Partida Ranqueada, Partida Rápida). Desligado: só offline.", "Matches over the network with another device running the port\n(Ranked Match, Quick Match). Off: offline only."),
    R("netname", "text", "NOME NO ONLINE", "ONLINE NAME", "Como o outro jogador vê você no lobby (até 32 letras).\nToque ou confirme para escrever.", "How the other player sees you in the lobby (up to 32 letters).\nTap or confirm to type it.", ""),
    R("netpeer", "text", "ENDEREÇO DO OUTRO JOGADOR", "OTHER PLAYER'S ADDRESS", "Opcional: o IP do outro aparelho (host ou host:porta).\nVazio: procura sozinho na rede local.", "Optional: the other device's IP (host or host:port).\nEmpty: it searches the local network by itself.", "auto"),
    R("netip", "info", "ESTE APARELHO", "THIS DEVICE", "Os endereços deste aparelho na rede: digite um deles\ndo outro lado, em Endereço do outro jogador.", "This device's addresses on the network: type one of them\non the other side, in Other player's address.", "ip"),
  ] },
  saves: { t: "o_saves", rows: [
    R("backup", "action", "FAZER BACKUP DOS SAVES", "BACK UP SAVES", "Seu progresso em um .zip, onde quiser.", "Your progress as a .zip, anywhere.", "save"),
    R("restore", "action", "RESTAURAR SAVES", "RESTORE SAVES", "De um .zip de backup.", "From a backup .zip.", "restore"),
    R("savedir", "info", "PASTA DOS SAVES", "SAVES FOLDER", "Onde o jogo guarda o progresso neste aparelho.", "Where the game keeps your progress on this device.", "<data>/save"),
    R("diag", "action", "SALVAR DIAGNÓSTICO", "SAVE DIAGNOSTICS", "O aparelho, as configurações e os logs em um .zip\npara relatar um erro.", "The device, the settings and the logs in a .zip\nfor a bug report.", "save"),
  ] },
  about: { t: "o_about", rows: [
    R("version", "info", "VERSÃO", "VERSION", "A versão deste launcher.", "This launcher's version.", "MOCKUP 1"),
    R("gamever", "info", "JOGO", "GAME", "A versão do jogo que os arquivos importados trazem.", "The game version the imported files carry.", "ULTRA 1.05"),
    R("repo", "info", "CÓDIGO", "SOURCE", "github.com/BelmanteGu: o código da recompilação. Os arquivos\ndo jogo são seus e nunca vão para o repositório.", "github.com/BelmanteGu: the recompilation's code. The game's\nfiles are yours and never go into the repository.", "GITHUB"),
  ] },
  ach: { t: "m_ach", rows: [
    R("a_count", "info", "DESBLOQUEADAS", "UNLOCKED", "Lidas do save do jogo quando o app tiver rodado o jogo.", "Read from the game's save once the app has run the game.", "— / —"),
    R("a_last", "info", "ÚLTIMA", "LATEST", "A conquista desbloqueada mais recente.", "The most recently unlocked achievement.", "—"),
    R("a_export", "action", "EXPORTAR", "EXPORT", "As conquistas em um arquivo para outros apps.", "The achievements as a file for other apps.", "save"),
    R("a_t1", "action", "DESBLOQUEAR 1 CONQUISTA (TESTE)", "UNLOCK 1 ACHIEVEMENT (TEST)", "Teste: abre o jogo e desbloqueia uma conquista ainda bloqueada\n(a de verdade: o save, a exportação e o aviso).", "Test: starts the game and unlocks one still-locked achievement\n(the real thing: the save, the export and the toast).", "play"),
    R("a_t3", "action", "DESBLOQUEAR 3 (TESTE)", "UNLOCK 3 (TEST)", "Teste: três de uma vez, para ver os avisos empilhados.", "Test: three at once, to see the toasts stack.", "play"),
    R("a_t5", "action", "DESBLOQUEAR 5 (TESTE)", "UNLOCK 5 (TEST)", "Teste: cinco de uma vez, para ver os avisos empilhados.", "Test: five at once, to see the toasts stack.", "play"),
    R("a_tall", "action", "DESBLOQUEAR TODAS (100%) (TESTE)", "UNLOCK ALL (100%) (TEST)", "Teste: todas as que faltam, até 100%.", "Test: every one still locked, up to 100%.", "play"),
    R("a_treset", "action", "ZERAR CONQUISTAS (TESTE)", "RESET ACHIEVEMENTS (TEST)", "Teste: abre o jogo com todas as conquistas bloqueadas de novo\n(o save do jogo continua).", "Test: starts the game with every achievement locked again\n(the game's save stays).", "reset"),
  ] },
  stats: { t: "m_stats", rows: [
    R("s_matches", "info", "PARTIDAS", "MATCHES", "Lutas jogadas neste aparelho.", "Fights played on this device.", "—"),
    R("s_wins", "info", "VITÓRIAS", "WINS", "Lutas vencidas.", "Fights won.", "—"),
    R("s_time", "info", "TEMPO DE JOGO", "PLAY TIME", "O tempo com o jogo aberto.", "The time with the game open.", "—"),
    R("s_main", "info", "MAIS USADO", "MOST USED", "O personagem que você mais escolheu.", "The character you chose the most.", "—"),
  ] },
  files: { t: "m_files", rows: [
    R("f_dir", "info", "PASTA DO JOGO", "GAME FOLDER", "A pasta da Steam que o launcher lê (sem cópia).", "The Steam folder the launcher reads (no copy).", "dir"),
    R("f_exe", "info", "SSFIV.exe", "SSFIV.exe", "O executável do jogo, que a recompilação traduziu.", "The game's executable, which the recompilation translated.", "exe"),
    R("f_res", "info", "resource", "resource", "Os personagens, cenários, sons e menus.", "The characters, stages, sounds and menus.", "res"),
    R("f_ultra", "info", "ULTRA (dlc/04_ae2)", "ULTRA (dlc/04_ae2)", "A atualização Ultra: personagens e menus novos.", "The Ultra update: new characters and menus.", "ultra"),
    R("f_again", "action", "IMPORTAR DE NOVO", "IMPORT AGAIN", "Volta à tela de título para escolher outra pasta.", "Back to the title screen to choose another folder.", "reimport"),
  ] },
};
const OPT_PAGES = ["gfx", "game", "ctl", "net", "saves", "about"];
const MENU = [["m_play", "d_play"], ["m_opts", "d_opts"], ["m_ach", "d_ach"], ["m_stats", "d_stats"], ["m_files", "d_files"], ["m_about", "d_about"], ["m_quit", "d_quit"]];

/* ---------------- the game's files (title screen) ---------------- */
let game = Q.has("ready") ? { name: "Super Street Fighter IV - Arcade Edition", exe: true, res: true, ultra: true } : store.get("game", null);
const gameOk = () => !!(game && game.exe && game.res);
function judge(paths, name) {                             /* paths relative to the chosen folder */
  const has = p => paths.some(x => x === p || x.startsWith(p + "/"));
  game = { name, exe: has("SSFIV.exe"), res: has("resource"), ultra: has("dlc/04_ae2") };
  if (gameOk()) store.set("game", game);
  titleState();
}
function stripRoot(list) {                                /* webkitRelativePath starts with the folder's own name */
  const root = (list[0] || "").split("/")[0];
  return { root, rel: list.map(p => p.split("/").slice(1).join("/")) };
}
$("t-file").addEventListener("change", e => {
  const f = Array.from(e.target.files).map(x => x.webkitRelativePath || x.name);
  if (!f.length) return;
  const s = stripRoot(f); judge(s.rel, s.root);
});
async function readDir(entry, depth) {                    /* a dropped folder: its names two levels deep */
  if (!entry.isDirectory || depth > 2) return [];
  const r = entry.createReader(), out = [];
  for (;;) {
    const part = await new Promise(ok => r.readEntries(ok, () => ok([])));
    if (!part.length) break;
    for (const e of part) {
      out.push(e.fullPath);
      if (e.isDirectory && (e.name === "dlc" || e.name === "04_ae2")) out.push(...await readDir(e, depth + 1));
    }
  }
  return out;
}
const imp = $("t-import");
["dragenter", "dragover"].forEach(ev => $("s-title").addEventListener(ev, e => { e.preventDefault(); imp.classList.add("drag"); }));
$("s-title").addEventListener("dragleave", () => imp.classList.remove("drag"));
$("s-title").addEventListener("drop", async e => {
  e.preventDefault(); imp.classList.remove("drag");
  const it = e.dataTransfer.items && e.dataTransfer.items[0], en = it && it.webkitGetAsEntry && it.webkitGetAsEntry();
  if (!en || !en.isDirectory) { judge([], ""); return; }
  status(t("checking"));
  const all = await readDir(en, 0), pre = en.fullPath + "/";
  judge(all.map(p => p.startsWith(pre) ? p.slice(pre.length) : p), en.name);
});
/* the title screen's status line; "ok": a capsule like the import box's button (a green check, the words, the folder) */
function status(s, ok, sub) {
  $("t-status").innerHTML = !s ? "" : ok ? `<span class="ok"><span class="b ba">✓</span>${s}${sub ? `<i>${sub}</i>` : ""}</span>` : `<span>${s}</span>`; }
function titleState() {
  const need = !gameOk();
  $("s-title").classList.toggle("need", need);
  if (need) status(game ? t("bad") : "");
  else status(game.ultra ? t("ready") : t("noultra"), true, esc(game.name));
}
const esc = s => String(s).replace(/[&<>"]/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
