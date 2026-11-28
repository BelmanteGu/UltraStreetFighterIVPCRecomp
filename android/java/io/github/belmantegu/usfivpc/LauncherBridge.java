package io.github.belmantegu.usfivpc;

import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.webkit.JavascriptInterface;

import io.github.belmantegu.ds.android.Diagnostics;
import io.github.belmantegu.ds.android.DsDialog;
import io.github.belmantegu.ds.android.PerfLog;
import io.github.belmantegu.ds.core.SessionStats;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * The web launcher's "USF" object (launcher-android.js uses it): the page's settings are the app's (Settings.java,
 * Graphics.java, TouchLayout: the same keys and values as the page's localStorage model), and its actions are the
 * ones of the native launcher: the game folder (the system's folder picker, read where it is), JOGAR (GameActivity,
 * as before), SAIR, the button editor, the saves' backup / restore and the diagnostics (the system's file pickers),
 * the achievements (<data>/achievements/state.json, and the titles from the runtime's exported conquistas.json) and
 * the statistics StatsView shows (PerfLog: play time, sessions, the last session's average and 1% low).
 * The methods run on the WebView's bridge thread; whatever touches the screen is posted to the main thread.
 * What it does not do: let the page reach any file other than these (no file paths come from JS).
 */
final class LauncherBridge {
    private final LauncherActivity a;
    private volatile boolean busy;

    LauncherBridge(LauncherActivity a) { this.a = a; }

    // ---- Settings ----

    private static final String[] BOOLS = {"movies", "autostart", "touch", "hide", "haptics", "letters"};
    private static final String[] INTS = {"opacity", "size"};
    private static final String[] GFX = {"gshadow", "gsoft", "gblur", "gdof", "gparticle", "gmodel", "gstage", "scale"};

    /** Every value in the page's model: the plain keys, and c_<key> for each graphics value now in effect. */
    @JavascriptInterface
    public String settings() {
        JSONObject o = new JSONObject();
        try {
            for (String k : new String[] {"lang", "fps", "gmode", "gdriver"}) o.put(k, Settings.get(a, k));
            for (String k : BOOLS) o.put(k, "true".equals(Settings.get(a, k)));
            for (String k : INTS) o.put(k, Integer.parseInt(Settings.get(a, k)));
            for (String k : GFX) o.put("c_" + k, Settings.get(a, k));
            o.put("c_glean", "true".equals(Settings.get(a, "glean")));
        } catch (JSONException | NumberFormatException ignored) { }
        return o.toString();
    }

    /** The app's own defaults (Restore defaults, X), where they differ from the page's. */
    @JavascriptInterface
    public String defaults() {
        return "{\"lang\":\"auto\",\"movies\":true,\"fps\":\"off\",\"autostart\":false,\"gmode\":\"performance\",\"gdriver\":\"auto\","
                + "\"touch\":true,\"hide\":true,\"opacity\":100,\"size\":100,\"haptics\":true,\"letters\":true}";
    }

    @JavascriptInterface
    public void set(String key, String value) {
        if (key == null || value == null) return;
        try {
            if (key.equals("opacity") || key.equals("size")) Integer.parseInt(value);
            Settings.set(a, key, value);
        } catch (RuntimeException ignored) { }                       /* a value the app does not take: left as it was */
    }

    // ---- The game folder ----

    /** {name, exe, res, ultra} like the page's own check of a folder, or null without a game. */
    @JavascriptInterface
    public String game() {
        if (!a.files.gameReady()) return "null";
        File dir = a.files.gameDir();
        try {
            return new JSONObject().put("name", dir.getName()).put("exe", true).put("res", GameFile.isDir(dir, "resource"))
                    .put("ultra", GameFile.isDir(dir, "dlc/04_ae2")).put("art", new File(a.artDir(), "stamp.txt").isFile()).toString();
        } catch (JSONException e) {
            return "null";
        }
    }

    /** The system's folder picker ("ESCOLHER PASTA", Game files, Import again); "access to all files" first. */
    @JavascriptInterface
    public void pickFolder() {
        a.runOnUiThread(() -> {
            if (busy) return;
            if (!a.files.storageAllowed()) { a.say(Texts.get(a, "allowShort")); return; }
            try { a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), LauncherActivity.PICK_FOLDER); }
            catch (RuntimeException e) { a.alert(String.valueOf(e.getMessage())); }
        });
    }

    /** An XAPK's OBB, the first time the home screen shows without the game: extracted into the app, then the art. */
    boolean importFromObbIfPresent() {
        if (busy || a.files.gameReady()) return false;
        final File obb = a.files.findObb();
        if (obb == null) return false;
        work(() -> {
            a.files.unzip(obb, (line, f) -> a.status(Texts.get(a, "busyInstall") + (f >= 0 ? String.format(Locale.ROOT, " %d%%", Math.round(f * 100)) : ""), false));
            if (a.files.gameReady() && !obb.delete()) obb.deleteOnExit();
        }, () -> { a.event(new JSONObject().put("game", true)); a.makeArt(); });
        return true;
    }

    // ---- Play, quit ----

    /** Why JOGAR cannot start the game now ("" when it can). */
    @JavascriptInterface
    public String canPlay() { String why = busy ? "…" : a.cannotPlay(); return why == null ? "" : why; }

    @JavascriptInterface
    public void play() { a.runOnUiThread(a::startGame); }

    @JavascriptInterface
    public void quit() { a.runOnUiThread(a::finishAffinity); }

    // ---- The pages' info rows ----

    @JavascriptInterface
    public String info() {
        JSONObject o = new JSONObject();
        try {
            o.put("version", BuildConfig.VERSION_NAME);
            File dir = a.files.gameDir();
            boolean ready = a.files.gameReady();
            o.put("gamever", !ready ? "—" : GameFile.isDir(dir, "dlc/04_ae2") ? "ULTRA 1.05" : "ARCADE EDITION");
            String root = Environment.getExternalStorageDirectory().getPath() + "/";
            o.put("f_dir", !ready ? "—" : dir.getPath().startsWith(root) ? dir.getPath().substring(root.length()) : dir.getName());
            long[] t = {0, 0};
            walk(a.files.saveDir(), t);
            o.put("savedir", t[0] == 0 ? Texts.get(a, "savesNone") : Texts.f(a, "savesSummary", (int) t[0], t[1] / 1024.0));
            long pt = PerfLog.playTime(a);
            List<SessionStats.Session> hist = PerfLog.history(a);
            SessionStats.Session last = hist.isEmpty() ? null : hist.get(hist.size() - 1);
            o.put("s_time", String.format(Locale.ROOT, "%d h %02d", pt / 3600, pt / 60 % 60));
            o.put("s_sessions", String.valueOf(PerfLog.sessions(a)));
            o.put("s_avg", last != null && last.hasFrames() ? String.format(Locale.ROOT, "%.1f", last.avg) : "—");
            o.put("s_low", last != null && last.hasFrames() ? String.format(Locale.ROOT, "%.1f", last.low) : "—");
            achievements(o);
        } catch (JSONException ignored) { }
        return o.toString();
    }

    private static void walk(File f, long[] t) {
        File[] kids = f.listFiles();
        if (kids == null) return;
        for (File k : kids) { if (k.isDirectory()) walk(k, t); else { t[0]++; t[1] += k.length(); } }
    }

    /** The runtime's export of the achievements (runtime/src/ach_export.c), where it writes it on Android. */
    File exported() {
        File[] where = {new File(Environment.getExternalStorageDirectory(), "Documents/Stationz/ultra-street-fighter-iv/conquistas.json"),
                        new File(a.files.saveDir(), "export/conquistas.json")};
        for (File f : where) if (f.canRead()) return f;
        return null;
    }

    private static JSONObject readJson(File f) {
        try (InputStream in = new FileInputStream(f)) {
            return new JSONObject(new String(LauncherActivity.readAll(in), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    /** a_count "unlocked / all", a_last: the latest one's title (the export's), else its id. */
    private void achievements(JSONObject o) throws JSONException {
        JSONObject state = readJson(new File(a.files.saveDir(), "achievements/state.json"));
        JSONObject unlocked = state == null ? null : state.optJSONObject("unlocked");
        int n = unlocked == null ? 0 : unlocked.length();
        String lastId = null;
        long lastT = 0;
        if (unlocked != null) for (Iterator<String> it = unlocked.keys(); it.hasNext(); ) {
            String id = it.next();
            long t = unlocked.optLong(id, 0);
            if (t >= lastT) { lastT = t; lastId = id; }
        }
        File ex = exported();
        JSONObject export = ex == null ? null : readJson(ex);
        org.json.JSONArray all = export == null ? null : export.optJSONArray("conquistas");
        String lastTitle = lastId;
        if (all != null && lastId != null)
            for (int i = 0; i < all.length(); i++) {
                JSONObject c = all.optJSONObject(i);
                if (c != null && lastId.equals(c.optString("id"))) lastTitle = c.optString("titulo", lastId);
            }
        o.put("a_count", all != null ? n + " / " + all.length() : state != null ? String.valueOf(n) : "— / —");
        o.put("a_last", lastTitle == null ? "—" : lastTitle.toUpperCase(Locale.ROOT));
    }

    // ---- Actions (rows of type "action") ----

    @JavascriptInterface
    public void action(String key) {
        a.runOnUiThread(() -> {
            if (busy) return;
            switch (key == null ? "" : key) {
                case "edit": a.openEditor(); break;
                case "reset": TouchLayout.reset(a); a.say(Texts.get(a, "layoutReset")); break;
                case "backup":
                    if (!a.files.hasSaves()) { a.say(Texts.get(a, "noSaves")); break; }
                    create("application/zip", "USFIV-saves-" + new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date()) + ".zip",
                            LauncherActivity.EXPORT_SAVES);
                    break;
                case "restore": {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip");
                    i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"application/zip", "application/x-zip-compressed", "application/octet-stream"});
                    start(i, LauncherActivity.PICK_SAVES);
                    break;
                }
                case "diag": create("application/zip", Diagnostics.fileName(a, diagInput()), LauncherActivity.EXPORT_DIAG); break;
                case "a_export":
                    if (exported() == null) a.say(Texts.get(a, "achNone"));
                    else create("application/json", "conquistas.json", LauncherActivity.EXPORT_ACH);
                    break;
                case "f_again": pickFolder(); break;
                default: break;
            }
        });
    }

    private void create(String type, String name, int request) {
        start(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE, name), request);
    }

    private void start(Intent i, int request) {
        try { a.startActivityForResult(i, request); } catch (RuntimeException e) { a.alert(String.valueOf(e.getMessage())); }
    }

    private Diagnostics.Input diagInput() {
        return Game.diagnostics(a, (a.files.gameReady() ? "ready" : "not found") + " in " + a.files.gameDir().getPath() + " (web launcher)");
    }

    /** A file the player picked or named for an action (on the main thread, from onActivityResult). */
    void picked(int request, Uri uri) {
        switch (request) {
            case LauncherActivity.EXPORT_SAVES: work(() -> a.files.zipSaves(uri), () -> a.say(Texts.get(a, "saved"))); break;
            case LauncherActivity.PICK_SAVES:
                DsDialog.with(a).message(Texts.get(a, "confirmRestore"))
                        .button(Texts.get(a, "restore"), () -> work(() -> a.files.restoreSaves(uri), () -> a.say(Texts.get(a, "restored"))))
                        .button(Texts.get(a, "cancel"), null).show();
                break;
            case LauncherActivity.EXPORT_DIAG: {
                final Diagnostics.Input in = diagInput();
                work(() -> { try (OutputStream out = open(uri)) { Diagnostics.writeZip(a, in, "", out); } }, () -> a.say(Texts.get(a, "diagSaved")));
                break;
            }
            case LauncherActivity.EXPORT_ACH: {
                final File src = exported();
                work(() -> { try (OutputStream out = open(uri); InputStream in = new FileInputStream(src)) { out.write(LauncherActivity.readAll(in)); } },
                     () -> a.say(Texts.get(a, "achSaved")));
                break;
            }
            default: break;
        }
    }

    private OutputStream open(Uri uri) throws java.io.IOException {
        OutputStream out = a.getContentResolver().openOutputStream(uri);
        if (out == null) throw new java.io.IOException("cannot write the file");
        return out;
    }

    private interface Task { void run() throws Exception; }

    /** A slow task on a worker; then done (main thread), or the error in a dialog. */
    private void work(Task task, Task done) {
        busy = true;
        new Thread(() -> {
            String error = null;
            try { task.run(); } catch (Exception e) { error = String.valueOf(e.getMessage()); }
            final String message = error;
            a.runOnUiThread(() -> {
                busy = false;
                if (message != null) a.alert(Texts.f(a, "diagFailed", message));
                else try { done.run(); } catch (Exception e) { a.alert(String.valueOf(e.getMessage())); }
                try { a.event(new JSONObject().put("info", true).put("game", true)); } catch (JSONException ignored) { }
            });
        }, "launcher-task").start();
    }
}
