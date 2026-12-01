package dev.espiral.arsenal.system;

/*
 * Representa progresso e recompensas resgatadas das missões de Samuel.
 * As listas são copiadas ao mudar o estado, para serem gravadas novamente nos attachments do jogador.
 */

import java.util.ArrayList;
import java.util.List;

/** Immutable, per-player Samuel quest state stored in Fabric attachments. */
public final class QuestLedger {
    private QuestLedger() {}
    public static int progress(List<String> rows, String key) {
        String prefix = "p:" + key + "=";
        for (String row : rows) if (row.startsWith(prefix)) {
            try { return Math.max(0, Integer.parseInt(row.substring(prefix.length()))); }
            catch (NumberFormatException ignored) { return 0; }
        }
        return 0;
    }
    public static boolean claimed(List<String> rows, String key) {
        return rows.contains("c:" + key);
    }
    public static List<String> advance(List<String> rows, String key, int count, int target) {
        int next = Math.min(target, Math.max(progress(rows, key), count));
        if (next == progress(rows, key)) return rows;
        List<String> updated = new ArrayList<>(rows);
        updated.removeIf(row -> row.startsWith("p:" + key + "="));
        updated.add("p:" + key + "=" + next);
        return List.copyOf(updated);
    }
    public static List<String> claim(List<String> rows, String key, int target) {
        if (progress(rows, key) < target || claimed(rows, key)) return rows;
        List<String> updated = new ArrayList<>(rows);
        updated.add("c:" + key);
        return List.copyOf(updated);
    }
}
