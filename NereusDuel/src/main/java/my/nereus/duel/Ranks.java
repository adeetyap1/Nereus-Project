package my.nereus.duel;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Gelar petarung berdasarkan jumlah kemenangan. Bisa diganti lewat `ranks:` di config.yml. */
final class Ranks {
    record Rank(int wins, String name, Material icon) {}

    private Ranks() {}

    static List<Rank> all(NereusDuel plugin) {
        List<Rank> out = new ArrayList<>();
        for (Map<?, ?> m : plugin.getConfig().getMapList("ranks")) {
            try {
                Object w = m.get("wins");
                Object n = m.get("name");
                Object ic = m.get("icon");
                if (!(w instanceof Number) || n == null) continue;
                Material mat = ic == null ? null : Material.matchMaterial(String.valueOf(ic));
                out.add(new Rank(((Number) w).intValue(), String.valueOf(n), mat == null ? Material.IRON_HELMET : mat));
            } catch (RuntimeException ignored) {
                // lewati entri rusak
            }
        }
        if (out.isEmpty()) {
            out.add(new Rank(0, "&7Rekrut Arena", Material.LEATHER_HELMET));
            out.add(new Rank(5, "&aPetarung", Material.CHAINMAIL_HELMET));
            out.add(new Rank(15, "&fGladiator", Material.IRON_HELMET));
            out.add(new Rank(30, "&6Penakluk", Material.GOLDEN_HELMET));
            out.add(new Rank(60, "&bJuara Arena", Material.DIAMOND_HELMET));
            out.add(new Rank(100, "&d&lLegenda Kolosseum", Material.NETHERITE_HELMET));
        }
        out.sort((a, b) -> Integer.compare(a.wins(), b.wins()));
        return out;
    }

    static Rank of(NereusDuel plugin, int wins) {
        Rank best = null;
        for (Rank r : all(plugin)) if (wins >= r.wins()) best = r;
        return best != null ? best : all(plugin).get(0);
    }

    /** Rank berikutnya, atau null bila sudah tertinggi. */
    static Rank next(NereusDuel plugin, int wins) {
        for (Rank r : all(plugin)) if (r.wins() > wins) return r;
        return null;
    }

    static String bar(int cur, int from, int to, int len) {
        double f = to <= from ? 1.0 : Math.min(1.0, Math.max(0.0, (cur - from) / (double) (to - from)));
        int filled = (int) Math.round(f * len);
        StringBuilder sb = new StringBuilder("&6");
        for (int i = 0; i < len; i++) {
            if (i == filled) sb.append("&8");
            sb.append(i < filled ? "|" : "|");
        }
        return sb.toString();
    }
}
