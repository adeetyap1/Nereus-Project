package my.nereus.duel;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class Stats {
    static final class Entry {
        UUID id;
        String name = "?";
        int wins;
        int losses;
        int streak;
        int best;
    }

    private final NereusDuel plugin;
    private final File file;
    private final Map<UUID, Entry> map = new HashMap<>();

    Stats(NereusDuel plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats.yml");
        if (file.exists()) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
            ConfigurationSection s = y.getConfigurationSection("players");
            if (s != null) {
                for (String k : s.getKeys(false)) {
                    try {
                        Entry e = new Entry();
                        e.name = s.getString(k + ".name", "?");
                        e.wins = s.getInt(k + ".wins");
                        e.losses = s.getInt(k + ".losses");
                        e.streak = s.getInt(k + ".streak");
                        e.best = s.getInt(k + ".best");
                        e.id = UUID.fromString(k);
                        map.put(e.id, e);
                    } catch (IllegalArgumentException ignored) {
                        // lewati
                    }
                }
            }
        }
    }

    Entry get(UUID id) {
        return map.computeIfAbsent(id, k -> {
            Entry e = new Entry();
            e.id = k;
            return e;
        });
    }

    void result(UUID win, String winName, UUID lose, String loseName) {
        Entry w = get(win);
        w.name = winName;
        w.wins++;
        w.streak++;
        w.best = Math.max(w.best, w.streak);
        Entry l = get(lose);
        l.name = loseName;
        l.losses++;
        l.streak = 0;
        save();
    }

    private List<Entry> sorted() {
        List<Entry> l = new ArrayList<>();
        for (Entry e : map.values()) if (e.wins + e.losses > 0) l.add(e);
        l.sort((a, b) -> a.wins != b.wins ? Integer.compare(b.wins, a.wins) : Integer.compare(a.losses, b.losses));
        return l;
    }

    List<Entry> top(int n) {
        List<Entry> l = sorted();
        return l.subList(0, Math.min(n, l.size()));
    }

    /** Peringkat pemain (1 = teratas), 0 bila belum pernah duel. */
    int position(UUID id) {
        List<Entry> l = sorted();
        for (int i = 0; i < l.size(); i++) if (id.equals(l.get(i).id)) return i + 1;
        return 0;
    }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Entry> e : map.entrySet()) {
            String p = "players." + e.getKey();
            y.set(p + ".name", e.getValue().name);
            y.set(p + ".wins", e.getValue().wins);
            y.set(p + ".losses", e.getValue().losses);
            y.set(p + ".streak", e.getValue().streak);
            y.set(p + ".best", e.getValue().best);
        }
        try {
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Gagal menyimpan stats.yml: " + ex);
        }
    }
}
