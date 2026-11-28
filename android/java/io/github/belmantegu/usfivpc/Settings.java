package io.github.belmantegu.usfivpc;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * The rows of Options (the mockup's): GAME (language, anime movies, resolution scale, FPS counter), CONTROLS (the
 * touch pad: TouchLayout's contract) and ABOUT (home screen only). Game values live in preferences "usfiv_app";
 * GameActivity turns the restart-only ones into the runtime's switches (USF_NO_MOVIES, USF_LINES) at start.
 */
final class Settings {
    enum Type { TOGGLE, CHOICE, RANGE, ACTION, INFO }

    static final class Row {
        final String key, en, pt, enSub, ptSub;
        final Type type;
        String[] vals;
        int min, max;
        boolean restart, homeOnly;
        String caption = "";   /* an action's value text key */

        Row(String key, Type type, String en, String enSub, String pt, String ptSub) {
            this.key = key; this.type = type; this.en = en; this.enSub = enSub; this.pt = pt; this.ptSub = ptSub;
        }

        String label(Context c) { return (Texts.lang(c).equals("pt") ? pt : en); }
        String sub(Context c) { return (Texts.lang(c).equals("pt") ? ptSub : enSub); }
    }

    static final class Tab {
        final String key;
        final List<Row> rows = new ArrayList<>();
        Tab(String key) { this.key = key; }
    }

    static final String APP = Texts.PREFS;

    static List<Tab> tabs(boolean inGame) {
        List<Tab> tabs = new ArrayList<>();
        Tab g = new Tab("game");
        Row r = new Row("lang", Type.CHOICE, "Language", "The launcher's language. Automatic follows the phone.",
                "Idioma", "O idioma do launcher. Automático segue o celular.");
        r.vals = new String[] {"auto", "en", "pt"};
        g.rows.add(r);
        r = new Row("movies", Type.TOGGLE, "Anime movies", "The game's animated intros and endings. Off: they are skipped.",
                "Vídeos em anime", "As aberturas e finais animados do jogo. Desligado: são pulados.");
        r.restart = true;
        g.rows.add(r);
        r = new Row("scale", Type.CHOICE, "Resolution scale", "What the game draws at, on this screen's shape: lower is faster. Applies at the next start.",
                "Escala de resolução", "Em que resolução o jogo desenha, no formato desta tela: menor é mais rápido. Vale na próxima abertura.");
        r.vals = new String[] {"s270", "s360", "s540", "s720", "s900", "s1080"};
        r.restart = true;
        g.rows.add(r);
        r = new Row("fps", Type.CHOICE, "FPS counter", "Shows the frame rate on screen while playing.",
                "Contador de FPS", "Mostra a taxa de quadros na tela durante o jogo.");
        r.vals = new String[] {"off", "simple", "full"};
        g.rows.add(r);
        tabs.add(g);

        Tab gr = new Tab("graphics");                     /* (Graphics.java: the modes and the game's own options) */
        String[][] rows = {
            {"gmode", "Mode", "Quality: the game as on PC. Performance: 60 fps on weaker phones. Changing an option below makes it Custom.",
             "Modo", "Qualidade: o jogo como no PC. Desempenho: 60 fps em celulares mais fracos. Mudar uma opção abaixo o deixa Personalizado."},
            {"gdriver", "GPU driver", "Automatic: Turnip on Adrenos whose own driver lacks the game's texture format, else the phone's.",
             "Driver da GPU", "Automático: Turnip nas Adreno cujo driver não tem o formato de textura do jogo; senão o do celular."},
            {"gshadow", "Shadows", "The characters' shadows.", "Sombras", "As sombras dos personagens."},
            {"gsoft", "Soft shadows", "Blurred shadow edges.", "Sombras suaves", "Bordas das sombras desfocadas."},
            {"gblur", "Motion blur", "Blur on fast moves.", "Desfoque de movimento", "Desfoque nos golpes rápidos."},
            {"gdof", "Depth of field", "The background slightly out of focus.", "Profundidade de campo", "O fundo levemente fora de foco."},
            {"gparticle", "Effects", "Sparks, dust and hit effects.", "Efeitos", "Faíscas, poeira e efeitos de golpe."},
            {"gmodel", "Characters", "The characters' detail.", "Personagens", "O detalhe dos personagens."},
            {"gstage", "Stages", "The stages' detail.", "Cenários", "O detalhe dos cenários."},
        };
        for (String[] d : rows) {
            r = new Row(d[0], Type.CHOICE, d[1], d[2], d[3], d[4]);
            r.vals = Graphics.values(d[0]);
            r.restart = true;
            gr.rows.add(r);
        }
        r = new Row("glean", Type.TOGGLE, "Lean texture reads", "Simpler texture reads in the shaders (faster on weak GPUs, the same picture).",
                "Leitura de texturas leve", "Leitura de texturas mais simples nos shaders (mais rápido em GPUs fracas, a mesma imagem).");
        r.restart = true;
        gr.rows.add(r);
        tabs.add(gr);

        Tab k = new Tab("controls");
        k.rows.add(new Row("touch", Type.TOGGLE, "On-screen controls", "The arcade lever and the eight buttons (player 1).",
                "Controles na tela", "A alavanca de arcade e os oito botões (jogador 1)."));
        k.rows.add(new Row("hide", Type.TOGGLE, "Hide with a controller", "Hidden while a controller is connected.",
                "Esconder com controle", "Escondidos enquanto um controle está conectado."));
        r = new Row("opacity", Type.RANGE, "Controls opacity", "How see-through the buttons are.", "Opacidade dos controles", "O quanto os botões são transparentes.");
        r.min = 30; r.max = 100;
        k.rows.add(r);
        r = new Row("size", Type.RANGE, "Controls size", "How big the lever and the buttons are.", "Tamanho dos controles", "O tamanho da alavanca e dos botões.");
        r.min = 70; r.max = 130;
        k.rows.add(r);
        r = new Row("edit", Type.ACTION, "Button positions", "Drag the lever and the buttons where your thumbs are.",
                "Posição dos botões", "Arraste a alavanca e os botões para onde ficam os seus dedos.");
        r.caption = "edit";
        k.rows.add(r);
        r = new Row("reset", Type.ACTION, "Reset positions", "Put the buttons back where they start.", "Restaurar posições", "Devolve os botões para a posição inicial.");
        r.caption = "reset";
        k.rows.add(r);
        k.rows.add(new Row("haptics", Type.TOGGLE, "Vibration", "A short vibration on each press.", "Vibração", "Uma vibração curta a cada toque."));
        k.rows.add(new Row("letters", Type.TOGGLE, "Xbox letters", "Show which Xbox button each one is (X Y RB LB / A B RT LT), as the game's hints.",
                "Letras do Xbox", "Mostra qual botão do Xbox é cada um (X Y RB LB / A B RT LT), como nas dicas do jogo."));
        tabs.add(k);

        if (!inGame) {
            Tab a = new Tab("about");
            a.rows.add(new Row("version", Type.INFO, "Version", "This app's version.", "Versão", "A versão deste app."));
            a.rows.add(new Row("saves", Type.INFO, "Saves", "What the game has saved on this phone.", "Saves", "O que o jogo já salvou neste celular."));
            a.rows.add(new Row("autostart", Type.TOGGLE, "Open game directly", "Opening the app starts the game at once. Pause, then Home screen, brings this screen back.",
                    "Abrir jogo diretamente", "Abrir o app já inicia o jogo. Pausa e Tela inicial trazem esta tela de volta."));
            r = new Row("folder", Type.ACTION, "Game folder", "The Steam folder copied to the phone: read where it is (no copy).",
                    "Pasta do jogo", "A pasta da Steam copiada para o celular: lida onde está (sem cópia).");
            r.caption = "choose";
            a.rows.add(r);
            r = new Row("backup", Type.ACTION, "Back up saves", "Your progress as a .zip, anywhere.", "Fazer backup dos saves", "Seu progresso em um .zip, onde quiser.");
            r.caption = "save";
            a.rows.add(r);
            r = new Row("restore", Type.ACTION, "Restore saves", "From a backup .zip.", "Restaurar saves", "De um .zip de backup.");
            r.caption = "restore";
            a.rows.add(r);
            r = new Row("diag", Type.ACTION, "Save diagnostics", "The phone, the settings and the logs in a .zip for a bug report.",
                    "Salvar diagnóstico", "O celular, as configurações e os logs em um .zip para relatar um erro.");
            r.caption = "save";
            a.rows.add(r);
            tabs.add(a);
        }
        return tabs;
    }

    private static SharedPreferences app(Context c) { return c.getSharedPreferences(APP, Context.MODE_PRIVATE); }

    /** The stored value as text (a toggle "true" / "false", a range its number, a choice its key). */
    static String get(Context c, String key) {
        if (Graphics.handles(key) || key.equals("scale")) return Graphics.get(c, key);
        switch (key) {
            case "lang": return app(c).getString("lang", "auto");
            case "movies": return String.valueOf(app(c).getBoolean("movies", true));
            case "scale": return app(c).getString("scale", "s720");
            case "fps": return app(c).getString("fps", "off");
            case "autostart": return String.valueOf(app(c).getBoolean("autostart", false));
            case "touch": return String.valueOf(TouchLayout.visible(c));
            case "hide": return String.valueOf(TouchLayout.autoHide(c));
            case "opacity": return String.valueOf(TouchLayout.opacity(c));
            case "size": return String.valueOf(TouchLayout.scale(c));
            case "haptics": return String.valueOf(TouchLayout.haptics(c));
            case "letters": return String.valueOf(TouchLayout.letters(c));
            default: return "";
        }
    }

    static void set(Context c, String key, String v) {
        if (Graphics.handles(key)) { Graphics.set(c, key, v); return; }
        if (key.equals("scale")) { Graphics.set(c, "scale", v); return; }   /* a scale of its own makes the mode Custom */
        SharedPreferences.Editor a = app(c).edit(), t = TouchLayout.prefs(c).edit();
        switch (key) {
            case "lang": case "scale": case "fps": a.putString(key, v); break;
            case "movies": case "autostart": a.putBoolean(key, v.equals("true")); break;
            case "touch": t.putBoolean(TouchLayout.KEY_VISIBLE, v.equals("true")); break;
            case "hide": t.putString(TouchLayout.KEY_AUTOHIDE, v); break;
            case "opacity": t.putInt(TouchLayout.KEY_OPACITY, Integer.parseInt(v)); break;
            case "size": t.putInt(TouchLayout.KEY_SCALE, Integer.parseInt(v)); break;
            case "haptics": t.putBoolean(TouchLayout.KEY_HAPTICS, v.equals("true")); break;
            case "letters": t.putBoolean(TouchLayout.KEY_LETTERS, v.equals("true")); break;
            default: return;
        }
        a.commit();
        t.commit();
    }

    /** Moves a row's value by d (toggle flips, choice cycles, range by 5). False for actions and info. */
    static boolean step(Context c, Row r, int d) {
        String v = get(c, r.key);
        switch (r.type) {
            case TOGGLE: set(c, r.key, String.valueOf(!v.equals("true"))); return true;
            case CHOICE: {
                int i = 0;
                for (int k = 0; k < r.vals.length; k++) if (r.vals[k].equals(v)) i = k;
                set(c, r.key, r.vals[(i + d + r.vals.length) % r.vals.length]);
                return true;
            }
            case RANGE: set(c, r.key, String.valueOf(Math.max(r.min, Math.min(r.max, Integer.parseInt(v) + 5 * d)))); return true;
            default: return false;
        }
    }

    /** The value shown on the right of a row, in capitals. */
    static String shown(Context c, Row r, String external) {
        String v = get(c, r.key);
        switch (r.type) {
            case TOGGLE: return Texts.get(c, v.equals("true") ? "on" : "off").toUpperCase();
            case CHOICE: return Texts.get(c, v).toUpperCase();
            case RANGE: return v + "%";
            case ACTION: return Texts.get(c, r.caption).toUpperCase();
            default: return external == null ? "" : external.toUpperCase();
        }
    }

    /** The runtime's lines for the resolution scale ("s720" -> 720). */
    static int lines(Context c) {
        try { return Integer.parseInt(get(c, "scale").substring(1)); } catch (RuntimeException e) { return 720; }
    }

    /** The restart-only values, to tell a change from what the running game started with. */
    static String snapshot(Context c) {
        StringBuilder b = new StringBuilder(get(c, "movies") + "|" + get(c, "scale"));
        for (String[] e : Graphics.env(c)) b.append('|').append(e[1]);
        return b.toString();
    }

    static String restartValue(Context c, String key) {
        return key.equals("movies") || key.equals("scale") || Graphics.handles(key) ? get(c, key) : null;
    }
}
