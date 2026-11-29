package io.github.belmantegu.usfivpc;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The CONQUISTAS page's test actions (marked TESTE: to see real unlocks, their toast and its stacking without playing
 * for them): the game starts with USF_ACH_TEST set to that many still-locked ids, which the runtime unlocks through
 * the game's own unlock function a few seconds after boot (runtime/src/steam_stats.c), or with USF_ACH_RESET=1, which
 * forgets them all (state.json).
 * What it does not do: unlock anything itself (the game does, so the save, the export and the toast are the real ones).
 */
final class AchTest {
    /** the game's 67 achievement ids, in its table's order (SSFIV.exe, file offsets 0x532614..0x532c64) */
    static final String[] IDS = {
        "COMPLETE", "UNLOCK_COLOR", "UNLOCK_APPEAL", "UNLOCK_TITLE", "UNLOCK_ICON", "HIT_SM", "HIT_EX", "HIT_SC", "HIT_UC",
        "HIT_SAVING", "FINISH_SC", "FINISH_UC", "FINISH_AKEBONO", "FINISH_PERFECT", "ARCADE_CLEAR_0", "ARCADE_CLEAR_1",
        "ARCADE_CLEAR_NOCONTINUE", "ARCADE_CLEAR_HARDEST_0", "ARCADE_CLEAR_HARDEST_1", "ARCADE_CLEAR_RIVAL",
        "ARCADE_CLEAR_RAPID_TIME", "TRIAL_CLEAR_0", "TRIAL_CLEAR_1", "TRIAL_CLEAR_2", "BONUS_CLEAR_0", "BONUS_CLEAR_1",
        "CUSTOMIZE", "RANKMATCH_WIN_0", "RANKMATCH_WIN_1", "RANKMATCH_WIN_2", "RANKMATCH_WIN_3", "RANKMATCH_RANKUP_0",
        "RANKMATCH_RANKUP_1", "RANKMATCH_RANKUP_2", "NETBATTLE_WIN_0", "NETBATTLE_WIN_1", "NETBATTLE_WIN_2",
        "NETBATTLE_PLAY_0", "NETBATTLE_PLAY_1", "NETBATTLE_PLAY_2", "TEAMBATTLE_PLAY", "TEAMBATTLE_WIN_0",
        "TEAMBATTLE_WIN_1", "ENDLESSBATTLE_PLAY", "ENDLESSBATTLE_WIN_0", "ENDLESSBATTLE_WIN_1", "WATCH_REPLAY",
        "ENDLESSBATTLE_LOBBY", "TEAMBATTLE_LOBBY", "NETBATTLE_INTRUDE", "ARCADE_CLEAR_HARDEST_2", "ARCADE_CLEAR_HARDEST_3",
        "ARCADE_CLEAR_CHARA_0", "ARCADE_CLEAR_CHARA_1", "ARCADE_CLEAR_CHARA_2", "ARCADE_CLEAR_CHARA_3", "RANKING_FOLLOW",
        "CUSTOMIZE_TU3", "ARCADE_CLEAR_RLN", "ARCADE_CLEAR_ELN", "ARCADE_CLEAR_PSN", "ARCADE_CLEAR_HUG", "ARCADE_CLEAR_DCP",
        "DOUBLE_FEATURE", "ALL_FOR_ONE", "ULTRA_EFFECTIVE", "GOOLD_OLD_TIMES"};

    private AchTest() {}

    /** The ids not yet unlocked in <data>/achievements/state.json, in the game's order. */
    static List<String> locked(File dataDir) {
        JSONObject unlocked = null;
        try (FileInputStream in = new FileInputStream(new File(dataDir, "achievements/state.json"))) {
            unlocked = new JSONObject(new String(LauncherActivity.readAll(in), StandardCharsets.UTF_8)).optJSONObject("unlocked");
        } catch (Exception ignored) {
            /* no save yet: all locked */
        }
        List<String> out = new ArrayList<>();
        for (String id : IDS) if (unlocked == null || !unlocked.has("ACH_ID_" + id)) out.add("ACH_ID_" + id);
        return out;
    }

    /** a_t1, a_t3, a_t5, a_tall: the USF_ACH_TEST list ("" when all are unlocked already); a_treset: "reset" */
    static String forAction(String key, File dataDir) {
        if (key.equals("a_treset")) return "reset";
        List<String> l = locked(dataDir);
        int n = key.equals("a_tall") ? l.size() : Integer.parseInt(key.substring(3));
        return String.join(",", l.subList(0, Math.min(n, l.size())));
    }
}
