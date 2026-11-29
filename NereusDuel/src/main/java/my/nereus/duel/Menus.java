package my.nereus.duel;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Menu bertema RPG (chest 54 slot, aman untuk Bedrock). Semua teks bawaan ada di kode; tidak butuh perubahan config. */
final class Menus {

    static final class H implements InventoryHolder {
        final Map<Integer, Consumer<Player>> act = new HashMap<>();
        Inventory inv;

        @Override
        public Inventory getInventory() { return inv; }
    }

    private static final int[] GRID = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final NereusDuel plugin;

    Menus(NereusDuel plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ util

    private H open(Player p, String title) {
        H h = new H();
        Inventory inv = Bukkit.createInventory(h, 54, Text.color(title));
        h.inv = inv;
        ItemStack gray = pane(Material.GRAY_STAINED_GLASS_PANE);
        ItemStack black = pane(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack gold = pane(Material.ORANGE_STAINED_GLASS_PANE);
        for (int i = 0; i < 54; i++) {
            int r = i / 9, c = i % 9;
            boolean edge = r == 0 || r == 5 || c == 0 || c == 8;
            inv.setItem(i, edge ? black : gray);
        }
        for (int i : new int[]{0, 8, 45, 53}) inv.setItem(i, gold);
        for (int i : new int[]{1, 7, 46, 52}) inv.setItem(i, gold);
        p.openInventory(inv);
        return h;
    }

    private ItemStack pane(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.displayName(Component.empty());
        it.setItemMeta(im);
        return it;
    }

    private ItemStack item(Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.displayName(Text.item(name));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(Text.item(s));
        im.lore(l);
        it.setItemMeta(im);
        return it;
    }

    private ItemStack head(OfflinePlayer op, String name, List<String> lore) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        if (it.getItemMeta() instanceof SkullMeta sm) {
            try {
                sm.setOwningPlayer(op);
            } catch (RuntimeException ignored) {
                // kepala default
            }
            sm.displayName(Text.item(name));
            List<Component> l = new ArrayList<>();
            for (String s : lore) l.add(Text.item(s));
            sm.lore(l);
            it.setItemMeta(sm);
        }
        return it;
    }

    private void put(H h, int slot, ItemStack it, Consumer<Player> a) {
        h.inv.setItem(slot, it);
        if (a != null) h.act.put(slot, a);
    }

    private void back(H h, Consumer<Player> to) {
        put(h, 49, item(Material.ARROW, "&e« Kembali", List.of("&7Ke menu sebelumnya")), to);
    }

    private static String pretty(Material m) {
        StringBuilder sb = new StringBuilder();
        for (String w : m.name().toLowerCase(Locale.ROOT).split("_")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    private String rate(Stats.Entry e) {
        int t = e.wins + e.losses;
        return t == 0 ? "-" : Math.round(e.wins * 100.0 / t) + "%";
    }

    private List<String> statLore(Stats.Entry e) {
        Ranks.Rank r = Ranks.of(plugin, e.wins);
        List<String> l = new ArrayList<>();
        l.add("&7Gelar: " + r.name());
        l.add("&7Menang &a" + e.wins + " &8| &7Kalah &c" + e.losses + " &8| &7Rasio &e" + rate(e));
        l.add("&7Beruntun &6" + e.streak + " &8(rekor &6" + e.best + "&8)");
        return l;
    }

    // ------------------------------------------------------------------ menu utama

    void main(Player p) {
        H h = open(p, "&8» &6&lKolosseum Nereus &8«");
        Stats.Entry e = plugin.stats().get(p.getUniqueId());
        Ranks.Rank r = Ranks.of(plugin, e.wins);

        List<String> pl = new ArrayList<>(statLore(e));
        pl.add("");
        pl.add("&eKlik untuk melihat profilmu");
        put(h, 4, head(p, "&6&l" + p.getName(), pl), this::profile);

        put(h, 20, item(Material.IRON_SWORD, "&c&lDuel Cepat",
                List.of("&7Masuk antrean dan dipertemukan", "&7dengan petarung lain secara otomatis.", "", "&eKlik untuk memilih mode")),
                x -> modes(x, null));
        put(h, 22, item(Material.NAME_TAG, "&e&lTantang Petarung",
                List.of("&7Pilih pemain yang sedang online", "&7dan ajak mereka bertarung.", "", "&eKlik untuk melihat daftar")),
                x -> players(x, 0));
        put(h, 24, item(Material.GOLDEN_HELMET, "&6&lPapan Kehormatan",
                List.of("&7Sepuluh petarung terbaik Nereus.", "", "&eKlik untuk melihat")), this::top);
        put(h, 30, item(Material.COMPASS, "&b&lDaftar Arena",
                List.of("&7Lihat arena yang kosong atau", "&7sedang dipakai.", "", "&eKlik untuk melihat")), this::arenas);
        put(h, 32, item(Material.WRITTEN_BOOK, "&f&lHukum Arena",
                List.of("&7Aturan main, larangan, dan", "&7cara menang duel.", "", "&eKlik untuk membaca")), this::rules);

        DuelManager d = plugin.duels();
        if (d.matchOf(p.getUniqueId()) != null) {
            put(h, 40, item(Material.RED_BANNER, "&c&lMenyerah",
                    List.of("&7Kamu sedang dalam duel.", "&7Menyerah = kalah, inventory dikembalikan.", "", "&eKlik untuk menyerah")),
                    x -> {
                        x.closeInventory();
                        plugin.duels().leave(x);
                    });
        } else if (d.queuedFor(p.getUniqueId())) {
            put(h, 40, item(Material.BARRIER, "&c&lKeluar Antrean",
                    List.of("&7Kamu sedang menunggu lawan.", "", "&eKlik untuk keluar")),
                    x -> {
                        x.closeInventory();
                        plugin.duels().leave(x);
                    });
        } else {
            int total = 0, free = 0;
            for (Arena a : plugin.arenas().all()) {
                if (!a.ready()) continue;
                total++;
                if (a.busy == null) free++;
            }
            put(h, 40, item(Material.CLOCK, "&a&lKeadaan Kolosseum",
                    List.of("&7Arena kosong: &f" + free + "&7/&f" + total, "&7Duel berlangsung: &f" + d.activeMatches(),
                            "&7Menunggu lawan: &f" + d.queueSize())), null);
        }
        put(h, 49, item(Material.BARRIER, "&cTutup", List.of()), Player::closeInventory);
        // gelar sebagai hiasan
        put(h, 13, item(r.icon(), "&7Gelar: " + r.name(), List.of("&7Menangkan duel untuk naik gelar.")), this::profile);
    }

    // ------------------------------------------------------------------ pilih mode

    /** targetName null = antre; selain itu = tantang pemain itu. */
    void modes(Player p, String targetName) {
        boolean challenge = targetName != null;
        H h = open(p, challenge ? "&8» &e&lTantang &f" + targetName : "&8» &c&lPilih Medan Laga &8«");
        List<String> modes = new ArrayList<>();
        modes.add("own");
        for (KitManager.Kit k : plugin.kits().all()) modes.add(k.id);
        int i = 0;
        for (String mode : modes) {
            if (i >= GRID.length) break;
            ItemStack it;
            if (mode.equals("own")) {
                List<String> lore = new ArrayList<>(plugin.getConfig().getStringList("menu.own-lore"));
                if (lore.isEmpty()) lore = new ArrayList<>(List.of("&7Pakai armor dan senjata milikmu.", "&7Inventory dikembalikan utuh setelah duel."));
                lore.add("");
                lore.add(challenge ? "&eKlik untuk menantang" : "&eKlik untuk masuk antrean");
                it = item(Material.IRON_CHESTPLATE, plugin.getConfig().getString("menu.own-name", "&6Armor Sendiri"), lore);
            } else {
                KitManager.Kit k = plugin.kits().get(mode);
                if (k == null) continue;
                List<String> lore = new ArrayList<>();
                lore.add("&7Semua petarung memakai kit yang sama.");
                lore.add("");
                int armor = (k.helmet != null ? 1 : 0) + (k.chest != null ? 1 : 0) + (k.legs != null ? 1 : 0) + (k.boots != null ? 1 : 0);
                if (armor > 0) lore.add("&8» &7Armor: &f" + armor + " bagian" + (k.offhand != null ? " + " + pretty(k.offhand.getType()) : ""));
                for (ItemStack s : k.items.values()) lore.add("&8» &f" + s.getAmount() + "x &7" + pretty(s.getType()));
                lore.add("");
                lore.add(challenge ? "&eKlik untuk menantang" : "&eKlik untuk masuk antrean");
                it = item(k.icon, k.name, lore);
            }
            final String md = mode;
            put(h, GRID[i++], it, x -> {
                x.closeInventory();
                if (challenge) {
                    Player t = Bukkit.getPlayerExact(targetName);
                    if (t == null) plugin.tell(x, "player-not-found");
                    else plugin.duels().challenge(x, t, md);
                } else {
                    plugin.duels().join(x, md);
                }
            });
        }
        back(h, challenge ? x -> players(x, 0) : this::main);
    }

    // ------------------------------------------------------------------ daftar pemain

    void players(Player p, int page) {
        H h = open(p, "&8» &e&lTantang Petarung &8«");
        List<Player> list = new ArrayList<>();
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (o.equals(p)) continue;
            if (plugin.duels().matchOf(o.getUniqueId()) != null || plugin.duels().queuedFor(o.getUniqueId())) continue;
            list.add(o);
        }
        list.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        int per = 21;
        int pages = Math.max(1, (list.size() + per - 1) / per);
        int pg = Math.max(0, Math.min(page, pages - 1));
        if (list.isEmpty()) {
            put(h, 22, item(Material.SKELETON_SKULL, "&7Sepi...", List.of("&7Tidak ada petarung lain yang", "&7bisa ditantang saat ini.")), null);
        }
        for (int i = 0; i < per && pg * per + i < list.size(); i++) {
            Player t = list.get(pg * per + i);
            List<String> lore = new ArrayList<>(statLore(plugin.stats().get(t.getUniqueId())));
            lore.add("");
            lore.add("&eKlik untuk memilih medan laga");
            final String name = t.getName();
            put(h, GRID[i], head(t, "&f" + name, lore), x -> modes(x, name));
        }
        if (pg > 0) {
            final int np = pg - 1;
            put(h, 48, item(Material.SPECTRAL_ARROW, "&e« Halaman " + pg, List.of()), x -> players(x, np));
        }
        if (pg < pages - 1) {
            final int np = pg + 1;
            put(h, 50, item(Material.SPECTRAL_ARROW, "&eHalaman " + (pg + 2) + " »", List.of()), x -> players(x, np));
        }
        back(h, this::main);
    }

    // ------------------------------------------------------------------ papan kehormatan

    void top(Player p) {
        H h = open(p, "&8» &6&lPapan Kehormatan &8«");
        List<Stats.Entry> top = plugin.stats().top(10);
        if (top.isEmpty()) put(h, 22, item(Material.PAPER, "&7Belum ada pertarungan", List.of("&7Jadilah yang pertama!")), null);
        int[] slots = {13, 20, 22, 24, 29, 30, 31, 32, 33, 40};
        String[] col = {"&6&l", "&f&l", "&c&l"};
        for (int i = 0; i < top.size() && i < slots.length; i++) {
            Stats.Entry e = top.get(i);
            List<String> lore = new ArrayList<>(statLore(e));
            OfflinePlayer op = e.id == null ? null : Bukkit.getOfflinePlayer(e.id);
            String nm = (i < 3 ? col[i] : "&7") + "#" + (i + 1) + " &f" + e.name;
            put(h, slots[i], op == null ? item(Material.PLAYER_HEAD, nm, lore) : head(op, nm, lore), null);
        }
        int pos = plugin.stats().position(p.getUniqueId());
        put(h, 4, item(Material.NETHER_STAR, "&e&lPeringkatmu", List.of(pos == 0 ? "&7Belum masuk papan." : "&7Posisi &6#" + pos)), null);
        back(h, this::main);
    }

    // ------------------------------------------------------------------ profil

    void profile(Player p) {
        H h = open(p, "&8» &6&lProfil Petarung &8«");
        Stats.Entry e = plugin.stats().get(p.getUniqueId());
        Ranks.Rank r = Ranks.of(plugin, e.wins);
        Ranks.Rank nx = Ranks.next(plugin, e.wins);
        put(h, 13, head(p, "&6&l" + p.getName(), statLore(e)), null);

        List<String> g = new ArrayList<>();
        g.add("&7Gelar saat ini: " + r.name());
        if (nx == null) {
            g.add("&6Kamu sudah di puncak kejayaan!");
        } else {
            g.add("&7Berikutnya: " + nx.name());
            g.add(Ranks.bar(e.wins, r.wins(), nx.wins(), 20));
            g.add("&7Butuh &e" + (nx.wins() - e.wins) + " &7kemenangan lagi");
        }
        put(h, 21, item(r.icon(), r.name(), g), null);

        int pos = plugin.stats().position(p.getUniqueId());
        put(h, 23, item(Material.GOLDEN_HELMET, "&6Peringkat", List.of(pos == 0 ? "&7Belum masuk papan." : "&7Posisi &6#" + pos + " &7di Nereus")), x -> top(x));
        put(h, 30, item(Material.BLAZE_POWDER, "&cRiwayat Tempur",
                List.of("&7Menang: &a" + e.wins, "&7Kalah: &c" + e.losses, "&7Rasio menang: &e" + rate(e), "&7Beruntun: &6" + e.streak + " &8(rekor " + e.best + ")")), null);

        List<String> lad = new ArrayList<>();
        for (Ranks.Rank x : Ranks.all(plugin)) {
            boolean got = e.wins >= x.wins();
            lad.add((got ? "&a✔ " : "&8✘ ") + x.name() + " &8(" + x.wins() + " menang)");
        }
        put(h, 32, item(Material.BOOK, "&eTangga Gelar", lad), null);
        back(h, this::main);
    }

    // ------------------------------------------------------------------ arena

    void arenas(Player p) {
        H h = open(p, "&8» &b&lDaftar Arena &8«");
        double cr = plugin.getConfig().getDouble("match.arena-radius", 25);
        int i = 0;
        for (Arena a : plugin.arenas().all()) {
            if (i >= GRID.length) break;
            Material m;
            String st;
            if (!a.ready()) {
                m = Material.GRAY_CONCRETE;
                st = "&7Belum lengkap";
            } else if (a.busy != null) {
                m = Material.RED_CONCRETE;
                st = "&cSedang dipakai";
            } else {
                m = Material.LIME_CONCRETE;
                st = "&aKosong";
            }
            List<String> lore = new ArrayList<>();
            lore.add("&7Status: " + st);
            if (a.ready()) lore.add("&7Ukuran: &f" + (int) a.effRadius(cr) + " blok &7(radius)");
            if (a.busy != null) {
                Player pa = Bukkit.getPlayer(a.busy.a), pb = Bukkit.getPlayer(a.busy.b);
                lore.add("&7Petarung: &f" + (pa == null ? "?" : pa.getName()) + " &8vs &f" + (pb == null ? "?" : pb.getName()));
                lore.add("&7Ronde: &f" + a.busy.round + " &8| &7Skor: &a" + a.busy.scoreA + "&8-&c" + a.busy.scoreB);
            }
            put(h, GRID[i++], item(m, "&f&l" + a.id, lore), null);
        }
        if (i == 0) put(h, 22, item(Material.BARRIER, "&7Belum ada arena", List.of("&7Hubungi staff.")), null);
        back(h, this::main);
    }

    // ------------------------------------------------------------------ aturan

    void rules(Player p) {
        H h = open(p, "&8» &f&lHukum Arena &8«");
        int rounds = Math.max(1, plugin.getConfig().getInt("match.rounds-to-win", 2));
        int limit = plugin.getConfig().getInt("match.round-time-limit-seconds", 120);
        put(h, 20, item(Material.IRON_SWORD, "&c&lCara Menang",
                List.of("&7Menangkan &e" + rounds + " &7ronde lebih dulu.", "&7Serangan yang akan mematikan dihitung", "&7sebagai ronde kalah. Tidak ada kematian.")), null);
        put(h, 22, item(Material.CLOCK, "&e&lWaktu Ronde",
                List.of(limit > 0 ? "&7Maksimal &e" + limit + " detik &7per ronde." : "&7Tanpa batas waktu.", "&7Waktu habis: HP terbanyak menang.", "&7HP sama: ronde diulang.")), null);
        put(h, 24, item(Material.BARRIER, "&c&lBatas Arena",
                List.of("&7Dinding tak terlihat menahanmu di dalam arena.", "&7Jatuh ke jurang = kalah ronde.")), null);
        put(h, 30, item(Material.CHEST, "&a&lInventory Aman",
                List.of("&7Barang, XP, HP, dan posisimu disimpan", "&7lalu dikembalikan persis setelah duel.", "&7Tidak ada drop, tidak ada kehilangan.")), null);
        put(h, 32, item(Material.TNT_MINECART, "&6&lLarangan",
                List.of("&7Tidak bisa: drop/ambil barang, bangun/hancurkan", "&7blok, buka peti, ender pearl, teleport,", "&7atau memakai perintah lain.", "&7Keluar server = menyerah.")), null);
        back(h, this::main);
    }
}
