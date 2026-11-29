package my.nereus.duel;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class DuelCommand implements CommandExecutor, TabCompleter {

    private final NereusDuel plugin;

    DuelCommand(NereusDuel plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        if (sub.equals("admin")) {
            if (!s.hasPermission("nereusduel.admin")) {
                plugin.tell(s, "no-permission");
                return true;
            }
            admin(s, a);
            return true;
        }
        if (sub.equals("top")) {
            plugin.raw(s, "&6Top Duel");
            int i = 1;
            for (Stats.Entry e : plugin.stats().top(10)) {
                plugin.raw(s, "&e" + i++ + ". &f" + e.name + " &8- &a" + e.wins + "W &c" + e.losses + "L &8| " + Ranks.of(plugin, e.wins).name());
            }
            return true;
        }
        if (!(s instanceof Player p)) {
            plugin.raw(s, "Perintah ini untuk pemain.");
            return true;
        }
        switch (sub) {
            case "queue", "join" -> plugin.duels().join(p, a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "own");
            case "leave", "keluar", "surrender" -> plugin.duels().leave(p);
            case "accept", "terima" -> plugin.duels().accept(p);
            case "deny", "tolak" -> plugin.duels().deny(p);
            case "challenge", "tantang" -> {
                if (a.length < 2) {
                    plugin.raw(p, "&cPakai: /duel challenge <pemain> [own|" + kitIds() + "]");
                    return true;
                }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) {
                    plugin.tell(p, "player-not-found");
                    return true;
                }
                plugin.duels().challenge(p, t, a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "own");
            }
            case "stats" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : p;
                if (t == null) {
                    plugin.tell(p, "player-not-found");
                    return true;
                }
                Stats.Entry e = plugin.stats().get(t.getUniqueId());
                plugin.tell(p, "stats", "player", t.getName(), "wins", String.valueOf(e.wins), "losses", String.valueOf(e.losses));
                plugin.raw(p, "&7Gelar: " + Ranks.of(plugin, e.wins).name() + " &8| &7Beruntun &6" + e.streak + " &8(rekor " + e.best + ")");
            }
            default -> plugin.menus().main(p);
        }
        return true;
    }

    private String kitIds() {
        List<String> ids = new ArrayList<>();
        for (KitManager.Kit k : plugin.kits().all()) ids.add(k.id);
        return String.join("|", ids);
    }

    private void admin(CommandSender s, String[] a) {
        String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "help";
        if (!sub.equals("arena")) {
            if (sub.equals("reload")) {
                plugin.reloadConfig();
                plugin.kits().load();
                plugin.raw(s, "&aconfig dan kit dimuat ulang.");
            } else if (sub.equals("forceend") && a.length > 2) {
                Player t = Bukkit.getPlayerExact(a[2]);
                Match m = t == null ? null : plugin.duels().matchOf(t.getUniqueId());
                if (m == null) {
                    plugin.raw(s, "&cPemain tidak sedang duel.");
                } else {
                    plugin.duels().endMatch(m, null, true);
                    plugin.raw(s, "&aDuel dihentikan, inventory dikembalikan.");
                }
            } else {
                plugin.raw(s, "&e/duel admin arena create <id> &8| &esetspawn <id> <1|2> &8| &esetsize <id> <radius> [tinggi] &8| &eshow <id> &8| &eremove <id> &8| &elist");
                plugin.raw(s, "&e/duel admin forceend <pemain> &8| &ereload");
            }
            return;
        }
        String act = a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "list";
        switch (act) {
            case "create" -> {
                if (a.length < 4) {
                    plugin.raw(s, "&cPakai: /duel admin arena create <id>");
                    return;
                }
                plugin.raw(s, plugin.arenas().create(a[3]) ? "&aArena dibuat. Atur dua titik: /duel admin arena setspawn " + a[3] + " 1 dan 2"
                        : "&cArena itu sudah ada.");
            }
            case "setspawn" -> {
                if (!(s instanceof Player p) || a.length < 5) {
                    plugin.raw(s, "&cPakai (di game): /duel admin arena setspawn <id> <1|2>");
                    return;
                }
                Arena ar = plugin.arenas().get(a[3]);
                if (ar == null) {
                    plugin.raw(s, "&cArena tidak ada.");
                    return;
                }
                if (ar.busy != null) {
                    plugin.raw(s, "&cArena sedang dipakai.");
                    return;
                }
                if (a[4].equals("1")) ar.s1 = Spot.of(p.getLocation());
                else if (a[4].equals("2")) ar.s2 = Spot.of(p.getLocation());
                else {
                    plugin.raw(s, "&cTitik harus 1 atau 2.");
                    return;
                }
                plugin.arenas().save();
                plugin.raw(s, "&aSpawn " + a[4] + " diatur." + (ar.ready() ? " &7Arena siap dipakai." : ""));
            }
            case "setsize" -> {
                Arena ar = a.length > 3 ? plugin.arenas().get(a[3]) : null;
                if (ar == null || a.length < 5) {
                    plugin.raw(s, "&cPakai: /duel admin arena setsize <id> <radius> [tinggi]   (radius dalam blok, dari titik tengah dua spawn)");
                    return;
                }
                if (!ar.ready()) {
                    plugin.raw(s, "&cAtur dulu kedua spawn arena.");
                    return;
                }
                if (ar.busy != null) {
                    plugin.raw(s, "&cArena sedang dipakai.");
                    return;
                }
                double rad, hei = 0;
                try {
                    rad = Double.parseDouble(a[4]);
                    if (a.length > 5) hei = Double.parseDouble(a[5]);
                } catch (NumberFormatException ex) {
                    plugin.raw(s, "&cRadius/tinggi harus angka.");
                    return;
                }
                double min = Math.ceil(ar.half() + 3.0);
                if (rad < min || rad > 200) {
                    plugin.raw(s, "&cRadius minimal &f" + (int) min + " &c(setengah jarak spawn + 3) dan maksimal 200.");
                    return;
                }
                if (hei != 0 && (hei < 5 || hei > 256)) {
                    plugin.raw(s, "&cTinggi harus 5-256 blok.");
                    return;
                }
                ar.radius = rad;
                ar.height = hei;
                plugin.arenas().save();
                plugin.raw(s, "&aUkuran arena &f" + ar.id + " &adiatur: radius &f" + rad + (hei > 0 ? " &atinggi &f" + hei : "")
                        + "&a. Pemain tidak bisa keluar dari batas ini. Lihat batasnya: &f/duel admin arena show " + ar.id);
            }
            case "show" -> {
                Arena ar = a.length > 3 ? plugin.arenas().get(a[3]) : null;
                if (!(s instanceof Player p) || ar == null || !ar.ready()) {
                    plugin.raw(s, "&cPakai (di game, arena harus lengkap): /duel admin arena show <id>");
                    return;
                }
                showBounds(p, ar);
            }
            case "remove" -> {
                if (a.length < 4) return;
                plugin.raw(s, plugin.arenas().remove(a[3]) ? "&aArena dihapus." : "&cArena tidak ada atau sedang dipakai.");
            }
            default -> {
                if (plugin.arenas().all().isEmpty()) plugin.raw(s, "&7Belum ada arena.");
                for (Arena ar : plugin.arenas().all()) {
                    plugin.raw(s, "&f" + ar.id + " &8- " + (ar.ready() ? "&asiap &7radius " + (int) ar.effRadius(plugin.getConfig().getDouble("match.arena-radius", 25)) : "&ctidak lengkap") + (ar.busy != null ? " &e(dipakai)" : ""));
                }
            }
        }
    }

    /** Menampilkan batas arena (cincin partikel di lantai dan langit-langit) ke admin selama ~15 detik. */
    private void showBounds(Player p, Arena ar) {
        double r = ar.effRadius(plugin.getConfig().getDouble("match.arena-radius", 25));
        double h = ar.effHeight(plugin.getConfig().getDouble("match.arena-height", 30));
        double[] c = ar.center();
        org.bukkit.World w = org.bukkit.Bukkit.getWorld(ar.s1.world());
        if (w == null) return;
        double y0 = Math.min(ar.s1.y(), ar.s2.y()) + 0.3;
        double y1 = Math.max(ar.s1.y(), ar.s2.y()) + h;
        int pts = (int) Math.max(48, Math.min(240, r * 4));
        plugin.raw(p, "&7Batas arena &f" + ar.id + " &7ditampilkan 15 detik (radius " + (int) r + ", langit-langit Y=" + (int) y1 + ").");
        new org.bukkit.scheduler.BukkitRunnable() {
            int n = 0;

            @Override
            public void run() {
                if (!p.isOnline() || n++ > 30) {
                    cancel();
                    return;
                }
                for (int i = 0; i < pts; i++) {
                    double ang = 2 * Math.PI * i / pts;
                    double x = c[0] + r * Math.cos(ang), z = c[1] + r * Math.sin(ang);
                    p.spawnParticle(org.bukkit.Particle.END_ROD, x, y0, z, 1, 0, 0, 0, 0);
                    p.spawnParticle(org.bukkit.Particle.FLAME, x, y1, z, 1, 0, 0, 0, 0);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            out.addAll(List.of("queue", "leave", "challenge", "accept", "deny", "stats", "top"));
            if (s.hasPermission("nereusduel.admin")) out.add("admin");
        } else if (a.length == 2 && (a[0].equalsIgnoreCase("challenge") || a[0].equalsIgnoreCase("stats"))) {
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if ((a.length == 2 && a[0].equalsIgnoreCase("queue")) || (a.length == 3 && a[0].equalsIgnoreCase("challenge"))) {
            out.add("own");
            for (KitManager.Kit k : plugin.kits().all()) out.add(k.id);
        } else if (a.length == 2 && a[0].equalsIgnoreCase("admin")) {
            out.addAll(List.of("arena", "forceend", "reload"));
        } else if (a.length == 3 && a[1].equalsIgnoreCase("arena")) {
            out.addAll(List.of("create", "setspawn", "setsize", "show", "remove", "list"));
        } else if (a.length == 4 && a[1].equalsIgnoreCase("arena")) {
            for (Arena ar : plugin.arenas().all()) out.add(ar.id);
        }
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
