package io.github.belmantegu.usfivpc;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

/**
 * The launcher's own texts in Portuguese and English: docs/mockups/launcher-game.js's table T, with the Android
 * wording the earlier web launcher had (the folder is copied to the device and chosen in Android's
 * window; nothing leaves the device). The language is Options, Game, Language (Texts.lang: Automatic follows the
 * device), so a change shows at once.
 * What it does not do: the rows of the pages (MenuPages) or the app's other screens' texts (Texts).
 */
final class MenuText {
    private static final Map<String, String> PT = new HashMap<>(), EN = new HashMap<>();

    private static void t(String key, String pt, String en) { PT.put(key, pt); EN.put(key, en); }

    static {
        t("imp_h", "IMPORTAR ARQUIVOS DO JOGO", "IMPORT THE GAME'S FILES");
        t("imp_s", "Copie a pasta da Steam para o aparelho e escolha-a: Super Street Fighter IV - Arcade Edition (com a DLC Ultra).",
          "Copy the Steam folder to the device and choose it: Super Street Fighter IV - Arcade Edition (with the Ultra DLC).");
        t("imp_pick", "ESCOLHER PASTA", "CHOOSE FOLDER");
        t("ready", "JOGO PRONTO", "GAME READY");
        t("noultra", "JOGO PRONTO (SEM A DLC ULTRA: dlc/04_ae2)", "GAME READY (WITHOUT THE ULTRA DLC: dlc/04_ae2)");
        t("foot_l", "Recompilação estática para Linux e Android", "Static recompilation for Linux and Android");
        t("foot_r", "Arquivos do seu jogo da Steam: nada sai do aparelho", "Files from your own Steam game: nothing leaves the device");
        t("noassets", "As imagens do jogo vêm da pasta dele: escolha a pasta do jogo", "The game's pictures come from its folder: choose the game's folder");
        t("picker", "Escolha a pasta do jogo na janela do Android.", "Choose the game's folder in Android's window.");
        t("m_menu", "MENU PRINCIPAL", "MAIN MENU");
        t("press", "APERTE START", "PRESS START");
        t("m_play", "JOGAR", "PLAY");
        t("m_opts", "CONFIGURAÇÕES", "SETTINGS");
        t("m_ach", "CONQUISTAS", "ACHIEVEMENTS");
        t("m_stats", "ESTATÍSTICAS", "STATISTICS");
        t("m_files", "ARQUIVOS DO JOGO", "GAME FILES");
        t("m_about", "SOBRE", "ABOUT");
        t("m_quit", "SAIR", "QUIT");
        t("d_play", "Abre o Ultra Street Fighter IV com as configurações\nabaixo. Pausa e Tela inicial trazem este menu de volta.",
          "Starts Ultra Street Fighter IV with the settings\nbelow. Pause, then Home screen, brings this menu back.");
        t("d_opts", "Gráficos, jogo, controles na tela e saves.", "Graphics, game, touch controls and saves.");
        t("d_ach", "As conquistas da Steam que o jogo desbloqueou,\nguardadas no seu save.", "The Steam achievements the game unlocked,\nkept in your save.");
        t("d_stats", "Partidas, vitórias e tempo de jogo deste aparelho.", "Matches, wins and play time on this device.");
        t("d_files", "A pasta do jogo que o launcher usa:\nver, verificar ou importar de novo.", "The game folder the launcher uses:\nsee it, check it or import it again.");
        t("d_about", "Versão, licenças e onde ficam os arquivos.", "Version, licenses and where the files are.");
        t("d_quit", "Fecha o launcher.", "Closes the launcher.");
        t("o_gfx", "GRÁFICOS", "GRAPHICS");
        t("o_game", "JOGO", "GAME");
        t("o_ctl", "CONTROLES", "CONTROLS");
        t("o_saves", "SAVES", "SAVES");
        t("o_about", "SOBRE", "ABOUT");
        t("od_gfx", "Modo, driver da GPU, resolução e as opções\ngráficas do próprio jogo.", "Mode, GPU driver, resolution and the game's\nown graphics options.");
        t("od_game", "Idioma, vídeos em anime e contador de FPS.", "Language, anime movies and FPS counter.");
        t("od_ctl", "Os controles na tela: tamanho, opacidade,\nposições, vibração.", "The touch controls: size, opacity,\npositions, vibration.");
        t("od_saves", "Backup e restauração do seu progresso.", "Back up and restore your progress.");
        t("od_about", "A versão deste launcher.", "This launcher's version.");
        t("h_ok", "CONFIRMAR", "CONFIRM");
        t("h_back", "VOLTAR", "BACK");
        t("h_change", "MUDAR", "CHANGE");
        t("h_def", "PADRÃO", "DEFAULT");
        t("ver", "ULTRA (1.05)", "ULTRA (1.05)");
        t("defaults", "Valores padrão restaurados.", "Default values restored.");
        t("quit", "Até a próxima luta!", "See you at the next fight!");
        t("on", "LIGADO", "ON");
        t("off", "DESLIGADO", "OFF");
        t("simple", "SIMPLES", "SIMPLE");
        t("full", "COMPLETO", "FULL");
        t("auto", "AUTOMÁTICO", "AUTOMATIC");
        t("en", "ENGLISH", "ENGLISH");
        t("pt", "PORTUGUÊS", "PORTUGUÊS");
        t("quality", "QUALIDADE", "QUALITY");
        t("balanced", "EQUILIBRADO", "BALANCED");
        t("performance", "DESEMPENHO", "PERFORMANCE");
        t("custom", "PERSONALIZADO", "CUSTOM");
        t("system", "DO CELULAR", "PHONE'S");
        t("turnip", "TURNIP", "TURNIP");
        t("low", "BAIXO", "LOW");
        t("middle", "MÉDIO", "MEDIUM");
        t("high", "ALTO", "HIGH");
        t("save", "SALVAR", "SAVE");
        t("restore", "RESTAURAR", "RESTORE");
        t("edit", "EDITAR", "EDIT");
        t("reset", "RESTAURAR", "RESET");
        t("reimport", "IMPORTAR", "IMPORT");
        t("yes", "OK", "OK");
        t("no", "FALTA", "MISSING");
        t("none", "NENHUMA", "NONE");
        t("bare_title", "ULTRA STREET FIGHTER IV", "ULTRA STREET FIGHTER IV");
    }

    private MenuText() {}

    private static Boolean pt;

    /** Portuguese? Kept until reset(): asked many times a frame, and the preferences are not free. */
    static boolean pt(Context c) {
        Boolean v = pt;
        if (v == null) pt = v = Texts.lang(c).equals("pt");
        return v;
    }

    /** The language may have changed (a setting, the device's). */
    static void reset() { pt = null; }

    static String get(Context c, String key) {
        String s = (pt(c) ? PT : EN).get(key);
        return s != null ? s : key;
    }
}
