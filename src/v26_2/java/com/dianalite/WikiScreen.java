package com.dianalite;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

public class WikiScreen extends Screen {
    public record ItemEntry(String id, String name, String plain, String iconSpec, List<String> sources, String[] recipeGrid, List<String> usedIn, String lore) {}
    public record MobDrop(String itemId, String count, String chance) {}
    public record MobEntry(String id, String name, String plain, String iconSpec, List<MobDrop> drops, String lore) {}
    public record NpcEntry(String id, String name, String plain, String iconSpec, List<String> sells, String lore) {}
    public record PetEntry(String id, String name, String plain, String iconSpec, List<String> sources, String lore) {}
    public record ShardEntry(String id, String name, String plain, String iconSpec, List<String> sources, String lore) {}

    public static boolean openNextTick = false;
    private static String lastSearch = "", activeTab = "Items";
    private static int page = 0, detailScroll = 0;
    private static ItemEntry selItem = null;
    private static MobEntry selMob = null;
    private static NpcEntry selNpc = null;
    private static PetEntry selPet = null;
    private static ShardEntry selShard = null;
    private static final Deque<Object> HISTORY = new ArrayDeque<>();

    private static boolean loaded = false;
    private static final List<ItemEntry> ALL_ITEMS = new ArrayList<>();
    private static final Map<String, ItemEntry> ITEM_BY_ID = new HashMap<>();
    private static final List<MobEntry> ALL_MOBS = new ArrayList<>();
    private static final List<NpcEntry> ALL_NPCS = new ArrayList<>();
    private static final List<PetEntry> ALL_PETS = new ArrayList<>();
    private static final List<ShardEntry> ALL_SHARDS = new ArrayList<>();
    private static final Map<String, ShardEntry> SHARD_BY_ID = new HashMap<>();
    private static final Map<String, ItemStack> ICON_CACHE = new HashMap<>();
    private static final List<int[]> CLICK_SLOTS = new ArrayList<>();
    private static final List<String> CLICK_IDS = new ArrayList<>();
    private EditBox searchBox;
    private final List<ItemEntry> itemRes = new ArrayList<>();
    private final List<MobEntry> mobRes = new ArrayList<>();
    private final List<NpcEntry> npcRes = new ArrayList<>();
    private final List<PetEntry> petRes = new ArrayList<>();
    private final List<ShardEntry> shardRes = new ArrayList<>();

    public WikiScreen() { super(Component.literal("DianaLite SkyBlock Wiki")); ensureLoaded(); }
    public static void setQueryAndOpen(String q) { lastSearch = q == null ? "" : q.trim(); selItem = null; selMob = null; selNpc = null; selPet = null; selShard = null; page = 0; detailScroll = 0; openNextTick = true; }
    private static String stripC(String s) { return s == null ? "" : s.replaceAll("§.", ""); }
    private static int rarityTint(String coloredName) {
        if (coloredName == null || coloredName.length() < 2 || coloredName.charAt(0) != '§') return 0xFF151923;
        return switch (coloredName.charAt(1)) {
            case 'a' -> 0x2655FF55; case '9' -> 0x265555FF; case '5' -> 0x26AA00AA;
            case '6' -> 0x26FFAA00; case 'd' -> 0x26FF55FF; case 'c' -> 0x26FF5555;
            case 'b' -> 0x2655FFFF; default -> 0xFF151923;
        };
    }

    private static synchronized void ensureLoaded() {
        if (loaded) return; loaded = true;
        try (InputStream in = WikiScreen.class.getResourceAsStream("/assets/dianalite/wiki_db.tsv")) {
            if (in == null) return;
            BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p[0].equals("ITEM") && p.length >= 8) {
                    ItemEntry e = new ItemEntry(p[1], p[2], stripC(p[2]), p[3], p[4].isEmpty() ? List.of() : Arrays.asList(p[4].split(";;")), p[5].isEmpty() ? new String[0] : p[5].split(",", -1), p[6].isEmpty() ? List.of() : Arrays.asList(p[6].split(",")), p[7]);
                    ALL_ITEMS.add(e); ITEM_BY_ID.put(p[1], e);
                } else if (p[0].equals("MOB") && p.length >= 6) {
                    List<MobDrop> drops = new ArrayList<>();
                    if (!p[4].isEmpty()) for (String d : p[4].split(";;")) { int c = d.indexOf(':'), b = d.indexOf('|'); if (c > 0 && b > c) drops.add(new MobDrop(d.substring(0, c), d.substring(c + 1, b), d.substring(b + 1))); }
                    ALL_MOBS.add(new MobEntry(p[1], p[2], stripC(p[2]), p[3], drops, p[5]));
                } else if (p[0].equals("NPC") && p.length >= 6) {
                    ALL_NPCS.add(new NpcEntry(p[1], p[2], stripC(p[2]), p[3], p[4].isEmpty() ? List.of() : Arrays.asList(p[4].split(";;")), p[5]));
                } else if (p[0].equals("PET") && p.length >= 6) {
                    ALL_PETS.add(new PetEntry(p[1], p[2], stripC(p[2]), p[3], p[4].isEmpty() ? List.of() : Arrays.asList(p[4].split(";;")), p[5]));
                } else if (p[0].equals("SHARD") && p.length >= 6) {
                    ShardEntry sh = new ShardEntry(p[1], p[2], stripC(p[2]), p[3], p[4].isEmpty() ? List.of() : Arrays.asList(p[4].split(";;")), p[5]);
                    ALL_SHARDS.add(sh); SHARD_BY_ID.put(p[1], sh);
                }
            }
        } catch (Exception ignored) {}
    }

    private static ItemStack getIcon(String spec) {
        if (spec == null || spec.isEmpty()) return new ItemStack(Items.PAPER);
        return ICON_CACHE.computeIfAbsent(spec, raw -> {
            try {
                String core = raw, pm = null; int caret = raw.indexOf('^'); if (caret > 0) { core = raw.substring(0, caret); pm = raw.substring(caret + 1); }
                String baseId = core, tex = null, dye = null; int pipe = core.indexOf('|'), hash = core.indexOf('#');
                if (pipe > 0) { baseId = core.substring(0, pipe); tex = core.substring(pipe + 1); } else if (hash > 0) { baseId = core.substring(0, hash); dye = core.substring(hash + 1); }
                Item item = BuiltInRegistries.ITEM.getValue(baseId.contains(":") ? Identifier.parse(baseId) : Identifier.withDefaultNamespace(baseId));
                ItemStack st = (item != null && item != Items.AIR) ? new ItemStack(item) : new ItemStack(Items.PAPER);
                if (tex != null && !tex.isEmpty()) { Multimap<String, Property> mm = HashMultimap.create(); mm.put("textures", new Property("textures", tex)); st.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(UUID.randomUUID(), "sb", new PropertyMap(mm)))); }
                else if (dye != null) st.set(DataComponents.DYED_COLOR, new DyedItemColor(Integer.parseInt(dye)));
                if (pm != null && !pm.isEmpty()) { Identifier mid = Identifier.parse(pm); if (Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(mid.getNamespace(), "items/" + mid.getPath() + ".json")).isPresent()) st.set(DataComponents.ITEM_MODEL, mid); }
                return st;
            } catch (Exception e) { return new ItemStack(Items.PAPER); }
        });
    }
    @Override
    protected void init() {
        int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12), px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        searchBox = new EditBox(this.font, px + 8, py + 46, 162, 16, Component.literal("Search"));
        searchBox.setMaxLength(64); searchBox.setValue(lastSearch);
        searchBox.setResponder(q -> { lastSearch = q; page = 0; refreshSearch(); });
        this.addRenderableWidget(searchBox);
        refreshSearch();
    }

    private void refreshSearch() {
        String q = lastSearch.trim().toLowerCase();
        itemRes.clear(); mobRes.clear(); npcRes.clear(); petRes.clear(); shardRes.clear();
        for (ItemEntry e : ALL_ITEMS) if (q.isEmpty() || e.plain().toLowerCase().contains(q) || e.id().toLowerCase().contains(q)) itemRes.add(e);
        for (MobEntry m : ALL_MOBS) if (q.isEmpty() || m.plain().toLowerCase().contains(q) || m.id().toLowerCase().contains(q)) mobRes.add(m);
        for (NpcEntry n : ALL_NPCS) if (q.isEmpty() || n.plain().toLowerCase().contains(q) || n.id().toLowerCase().contains(q)) npcRes.add(n);
        for (PetEntry p : ALL_PETS) if (q.isEmpty() || p.plain().toLowerCase().contains(q) || p.id().toLowerCase().contains(q)) petRes.add(p);
        for (ShardEntry s : ALL_SHARDS) if (q.isEmpty() || s.plain().toLowerCase().contains(q) || s.id().toLowerCase().contains(q)) shardRes.add(s);
        if (selItem == null && !itemRes.isEmpty()) selItem = itemRes.get(0);
        if (selMob == null && !mobRes.isEmpty()) selMob = mobRes.get(0);
        if (selNpc == null && !npcRes.isEmpty()) selNpc = npcRes.get(0);
        if (selPet == null && !petRes.isEmpty()) selPet = petRes.get(0);
        if (selShard == null && !shardRes.isEmpty()) selShard = shardRes.get(0);
    }

    private void regSlot(int x, int y, String id) { CLICK_SLOTS.add(new int[]{x, y}); CLICK_IDS.add(id); }
    private int currentTotal() { return switch (activeTab) { case "Mobs" -> mobRes.size(); case "NPCs" -> npcRes.size(); case "Pets" -> petRes.size(); case "Shards" -> shardRes.size(); default -> itemRes.size(); }; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        CLICK_SLOTS.clear(); CLICK_IDS.clear();
        int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12), px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xF20D1017); g.fill(px, py + 23, px + pw, py + 24, 0x22FFFFFF);
        g.text(this.font, "§d§lDianaLite SkyBlock Wiki §8(/dlwiki)", px + 10, py + 8, 0xFFFFFFFF, true);
        if (!HISTORY.isEmpty()) { g.fill(px + pw - 96, py + 5, px + pw - 54, py + 20, 0xFF1E2433); g.centeredText(this.font, "§e← Back", px + pw - 75, py + 9, 0xFFFFFFFF); }
        g.fill(px + pw - 50, py + 5, px + pw - 8, py + 20, 0x26FF80DF); g.centeredText(this.font, "§7Close", px + pw - 29, py + 9, 0xFFFFFFFF);

        String[] tabs = {"Items", "Mobs", "NPCs", "Pets", "Shards"};
        for (int i = 0; i < 5; i++) {
            int tx = px + 8 + i * 47; boolean act = tabs[i].equals(activeTab);
            g.fill(tx, py + 27, tx + 45, py + 42, act ? 0x33FF80DF : 0xFF181D2A);
            g.centeredText(this.font, (act ? "§d§l" : "§7") + tabs[i], tx + 23, py + 31, 0xFFFFFFFF);
        }

        int lx = px + 8, lw = 162, perPage = "Items".equals(activeTab) ? 72 : 10, total = currentTotal(), maxPage = Math.max(0, (total - 1) / perPage);
        if (page > maxPage) page = maxPage;
        g.text(this.font, "§7Page §f" + (page + 1) + "/" + (maxPage + 1) + " §8(" + total + ")", lx, py + 67, 0xFFFFFFFF, false);
        g.fill(lx + lw - 34, py + 65, lx + lw - 19, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7◀", lx + lw - 27, py + 67, 0xFFFFFFFF);
        g.fill(lx + lw - 17, py + 65, lx + lw - 2, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7▶", lx + lw - 10, py + 67, 0xFFFFFFFF);
        String hoverTip = null; int start = page * perPage;
        if ("Items".equals(activeTab)) {
            for (int i = 0; i < 72 && start + i < total; i++) {
                ItemEntry e = itemRes.get(start + i); int sx = lx + (i % 8) * 20, sy = py + 80 + (i / 8) * 20;
                boolean hov = mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18;
                g.fill(sx, sy, sx + 18, sy + 18, e == selItem ? 0x88FFD166 : (hov ? 0x55FFFFFF : rarityTint(e.name())));
                g.item(getIcon(e.iconSpec()), sx + 1, sy + 1); if (hov) hoverTip = e.name();
            }
        } else {
            for (int i = 0; i < 10 && start + i < total; i++) {
                int ry = py + 80 + i * 18; String nm = "", spec = ""; boolean sel = false;
                if ("Mobs".equals(activeTab)) { var m = mobRes.get(start + i); nm = m.name(); spec = m.iconSpec(); sel = m == selMob; }
                else if ("NPCs".equals(activeTab)) { var n = npcRes.get(start + i); nm = n.name(); spec = n.iconSpec(); sel = n == selNpc; }
                else if ("Pets".equals(activeTab)) { var p = petRes.get(start + i); nm = p.name(); spec = p.iconSpec(); sel = p == selPet; }
                else { var s = shardRes.get(start + i); nm = s.name(); spec = s.iconSpec(); sel = s == selShard; }
                g.fill(lx, ry, lx + lw, ry + 16, sel ? 0x6622C55E : 0xFF151923); g.item(getIcon(spec), lx + 1, ry);
                g.text(this.font, this.font.plainSubstrByWidth(nm, lw - 22), lx + 19, ry + 4, 0xFFFFFFFF, false);
            }
        }

        int rx = px + 178, rw = pw - 186; g.fill(rx - 4, py + 44, px + pw - 6, py + ph - 8, 0x16FFFFFF);
        if ("Items".equals(activeTab) && selItem != null) {
            g.item(getIcon(selItem.iconSpec()), rx, py + 47);
            g.text(this.font, this.font.plainSubstrByWidth(selItem.name(), rw - 68), rx + 20, py + 51, 0xFFFFFFFF, false);
            g.fill(rx + rw - 42, py + 47, rx + rw, py + 61, 0x2622C55E); g.centeredText(this.font, "§a+ Track", rx + rw - 21, py + 50, 0xFFFFFFFF);
            int cy = py + 68;
            if (selItem.recipeGrid().length == 9) {
                g.text(this.font, "§bCrafting Recipe:", rx, cy, 0xFFFFFFFF, false); cy += 11;
                for (int i = 0; i < 9; i++) {
                    int gx = rx + (i % 3) * 20, gy = cy + (i / 3) * 20; String sl = selItem.recipeGrid()[i];
                    ItemEntry ing = (sl != null && !sl.isEmpty()) ? ITEM_BY_ID.get(sl.split(":")[0]) : null;
                    g.fill(gx, gy, gx + 18, gy + 18, ing != null ? rarityTint(ing.name()) : 0xFF151923);
                    if (ing != null) {
                        String[] sp = sl.split(":"); g.item(getIcon(ing.iconSpec()), gx + 1, gy + 1);
                        if (sp.length > 1 && !sp[1].equals("1")) g.text(this.font, sp[1], gx + 11, gy + 10, 0xFFFFFFFF, true);
                        regSlot(gx, gy, sp[0]); if (mx >= gx && mx < gx + 18 && my >= gy && my < gy + 18) hoverTip = ing.name();
                    }
                }
                if (!selItem.lore().isEmpty()) {
                    int lx2 = rx + 66, ly2 = cy;
                    for (String ll : selItem.lore().split(" \\| ")) { if (ly2 > cy + 52) break; g.text(this.font, this.font.plainSubstrByWidth(ll, rw - 68), lx2, ly2, 0xFFFFFFFF, false); ly2 += 10; }
                }
                cy += 64;
            } else if (!selItem.lore().isEmpty()) {
                for (String ll : selItem.lore().split(" \\| ")) { if (cy > py + 124) break; g.text(this.font, this.font.plainSubstrByWidth(ll, rw - 4), rx, cy, 0xFFFFFFFF, false); cy += 10; }
                cy += 3;
            }
            if (!selItem.sources().isEmpty()) {
                g.text(this.font, "§aHow to Obtain / Sources:", rx, cy, 0xFFFFFFFF, false); cy += 11;
                for (int i = detailScroll; i < selItem.sources().size() && cy <= py + ph - 48; i++) { g.text(this.font, "§7• §f" + this.font.plainSubstrByWidth(selItem.sources().get(i), rw - 10), rx, cy, 0xFFFFFFFF, false); cy += 10; }
                cy += 3;
            }
            if (!selItem.usedIn().isEmpty() && cy < py + ph - 24) {
                g.text(this.font, "§eUsed In (" + selItem.usedIn().size() + "):", rx, cy, 0xFFFFFFFF, false); cy += 11;
                int cols = Math.max(1, rw / 20);
                for (int i = 0; i < selItem.usedIn().size() && i < cols * 2; i++) {
                    String uid = selItem.usedIn().get(i); ItemEntry ue = ITEM_BY_ID.get(uid); int ux = rx + (i % cols) * 20, uy = cy + (i / cols) * 20; if (uy + 18 > py + ph - 10) break;
                    g.fill(ux, uy, ux + 18, uy + 18, ue != null ? rarityTint(ue.name()) : 0xFF151923); g.item(getIcon(ue != null ? ue.iconSpec() : "minecraft:paper"), ux + 1, uy + 1); regSlot(ux, uy, uid);
                    if (mx >= ux && mx < ux + 18 && my >= uy && my < uy + 18 && ue != null) hoverTip = ue.name();
                }
            }
        } else if ("Mobs".equals(activeTab) && selMob != null) {
            g.item(getIcon(selMob.iconSpec()), rx, py + 47); g.text(this.font, this.font.plainSubstrByWidth(selMob.name(), rw - 24), rx + 20, py + 51, 0xFFFFFFFF, false);
            int cy = py + 68; if (!selMob.lore().isEmpty()) { g.text(this.font, this.font.plainSubstrByWidth(selMob.lore(), rw - 4), rx, cy, 0xFFFFFFFF, false); cy += 12; }
            g.text(this.font, "§eDrops (" + selMob.drops().size() + "):", rx, cy, 0xFFFFFFFF, false); cy += 12;
            int maxRows = Math.max(1, (py + ph - 14 - cy) / 17);
            if (detailScroll > Math.max(0, selMob.drops().size() - maxRows)) detailScroll = Math.max(0, selMob.drops().size() - maxRows);
            for (int i = 0; i < maxRows && detailScroll + i < selMob.drops().size(); i++) {
                MobDrop md = selMob.drops().get(detailScroll + i); ItemEntry di = ITEM_BY_ID.get(md.itemId()); ShardEntry ds = SHARD_BY_ID.get(md.itemId());
                String dName = di != null ? di.name() : (ds != null ? ds.name() : md.itemId()), dSpec = di != null ? di.iconSpec() : (ds != null ? ds.iconSpec() : "minecraft:paper");
                g.fill(rx, cy, rx + rw, cy + 15, 0xFF131824); g.item(getIcon(dSpec), rx + 2, cy - 1);
                g.text(this.font, this.font.plainSubstrByWidth(dName + " §7x" + md.count() + (md.chance().isEmpty() ? "" : " §b(" + md.chance() + ")"), rw - 22), rx + 20, cy + 3, 0xFFFFFFFF, false);
                regSlot(rx, cy, md.itemId()); if (mx >= rx && mx < rx + rw && my >= cy && my < cy + 15) hoverTip = dName; cy += 17;
            }
        } else if ("NPCs".equals(activeTab) && selNpc != null) {
            g.item(getIcon(selNpc.iconSpec()), rx, py + 47); g.text(this.font, this.font.plainSubstrByWidth(selNpc.name(), rw - 24), rx + 20, py + 51, 0xFFFFFFFF, false);
            int cy = py + 68; if (!selNpc.lore().isEmpty()) { g.text(this.font, this.font.plainSubstrByWidth(selNpc.lore(), rw - 4), rx, cy, 0xFFFFFFFF, false); cy += 12; }
            g.text(this.font, "§aSells / Trades (" + selNpc.sells().size() + "):", rx, cy, 0xFFFFFFFF, false); cy += 12;
            for (int i = detailScroll; i < selNpc.sells().size() && cy <= py + ph - 18; i++) {
                String[] sp = selNpc.sells().get(i).split(":", 2); ItemEntry si = ITEM_BY_ID.get(sp[0]);
                g.fill(rx, cy, rx + rw, cy + 15, 0xFF131824); g.item(getIcon(si != null ? si.iconSpec() : "minecraft:paper"), rx + 2, cy - 1);
                g.text(this.font, this.font.plainSubstrByWidth((si != null ? si.name() : sp[0]) + (sp.length > 1 ? " §7(" + sp[1] + ")" : ""), rw - 22), rx + 20, cy + 3, 0xFFFFFFFF, false);
                regSlot(rx, cy, sp[0]); cy += 17;
            }
        } else if (("Pets".equals(activeTab) && selPet != null) || ("Shards".equals(activeTab) && selShard != null)) {
            boolean isPet = "Pets".equals(activeTab); String nm = isPet ? selPet.name() + " §7Pet" : selShard.name(), spc = isPet ? selPet.iconSpec() : selShard.iconSpec(), lr = isPet ? selPet.lore() : selShard.lore();
            List<String> srcs = isPet ? selPet.sources() : selShard.sources();
            g.item(getIcon(spc), rx, py + 47); g.text(this.font, this.font.plainSubstrByWidth(nm, rw - 24), rx + 20, py + 51, 0xFFFFFFFF, false);
            int cy = py + 68;
            if (!srcs.isEmpty()) { g.text(this.font, "§aHow to Obtain:", rx, cy, 0xFFFFFFFF, false); cy += 11; for (String s : srcs) { g.text(this.font, "§7• §f" + this.font.plainSubstrByWidth(s, rw - 10), rx, cy, 0xFFFFFFFF, false); cy += 10; } cy += 4; }
            g.text(this.font, "§bPerks & Stats:", rx, cy, 0xFFFFFFFF, false); cy += 11;
            for (String pl : lr.split(" \\| ")) { if (cy > py + ph - 14) break; g.text(this.font, this.font.plainSubstrByWidth(pl, rw - 4), rx, cy, 0xFFFFFFFF, false); cy += 10; }
        }
        super.extractRenderState(g, mx, my, delta);
        if (hoverTip != null) { int tw = this.font.width(hoverTip) + 10, tx = Math.min(this.width - tw - 4, mx + 8), ty = Math.max(4, my - 14); g.fill(tx, ty, tx + tw, ty + 14, 0xEE090B10); g.text(this.font, hoverTip, tx + 5, ty + 3, 0xFFFFFFFF, false); }
    }
    private void pushHistory() { Object cur = switch (activeTab) { case "Mobs" -> selMob; case "NPCs" -> selNpc; case "Pets" -> selPet; case "Shards" -> selShard; default -> selItem; }; if (cur != null) HISTORY.push(new Object[]{activeTab, cur}); }
    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        double mx = ev.x(), my = ev.y(); int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12), px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        if (!HISTORY.isEmpty() && mx >= px + pw - 96 && mx <= px + pw - 54 && my >= py + 5 && my <= py + 20) { Object[] st = (Object[]) HISTORY.pop(); activeTab = (String) st[0]; Object v = st[1]; if (v instanceof ItemEntry e) selItem = e; else if (v instanceof MobEntry m) selMob = m; else if (v instanceof NpcEntry n) selNpc = n; else if (v instanceof PetEntry p) selPet = p; else if (v instanceof ShardEntry s) selShard = s; detailScroll = 0; return true; }
        if (mx >= px + pw - 50 && mx <= px + pw - 8 && my >= py + 5 && my <= py + 20) { this.onClose(); return true; }
        String[] tabs = {"Items", "Mobs", "NPCs", "Pets", "Shards"};
        for (int i = 0; i < 5; i++) { int tx = px + 8 + i * 47; if (mx >= tx && mx <= tx + 45 && my >= py + 27 && my <= py + 42) { activeTab = tabs[i]; page = 0; detailScroll = 0; return true; } }
        int lx = px + 8, lw = 162, perPage = "Items".equals(activeTab) ? 72 : 10, maxPage = Math.max(0, (currentTotal() - 1) / perPage);
        if (my >= py + 65 && my <= py + 77) { if (mx >= lx + lw - 34 && mx <= lx + lw - 19 && page > 0) { page--; return true; } if (mx >= lx + lw - 17 && mx <= lx + lw - 2 && page < maxPage) { page++; return true; } }
        if ("Items".equals(activeTab)) {
            for (int i = 0; i < 72 && page * 72 + i < itemRes.size(); i++) { int sx = lx + (i % 8) * 20, sy = py + 80 + (i / 8) * 20; if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) { pushHistory(); selItem = itemRes.get(page * 72 + i); detailScroll = 0; return true; } }
            int rx = px + 178, rw = pw - 186;
            if (selItem != null && mx >= rx + rw - 42 && mx <= rx + rw && my >= py + 47 && my <= py + 61 && Minecraft.getInstance().player != null) { Minecraft.getInstance().player.connection.sendCommand("dltrack " + selItem.id() + " " + selItem.plain()); this.onClose(); return true; }
        } else {
            for (int i = 0; i < 10 && page * 10 + i < currentTotal(); i++) { int ry = py + 80 + i * 18; if (mx >= lx && mx < lx + lw && my >= ry && my < ry + 16) { pushHistory(); int idx = page * 10 + i; if ("Mobs".equals(activeTab)) selMob = mobRes.get(idx); else if ("NPCs".equals(activeTab)) selNpc = npcRes.get(idx); else if ("Pets".equals(activeTab)) selPet = petRes.get(idx); else selShard = shardRes.get(idx); detailScroll = 0; return true; } }
        }
        for (int i = 0; i < CLICK_SLOTS.size(); i++) {
            int[] b = CLICK_SLOTS.get(i); if (mx >= b[0] && mx < b[0] + 18 && my >= b[1] && my < b[1] + 18) {
                String cid = CLICK_IDS.get(i); ItemEntry t = ITEM_BY_ID.get(cid); ShardEntry sh = SHARD_BY_ID.get(cid);
                if (t != null) { pushHistory(); activeTab = "Items"; selItem = t; detailScroll = 0; return true; }
                if (sh != null) { pushHistory(); activeTab = "Shards"; selShard = sh; detailScroll = 0; return true; }
            }
        }
        return super.mouseClicked(ev, dbl);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int pw = Math.min(486, this.width - 12), px = (this.width - pw) / 2;
        if (mx >= px + 174) { if (sy < 0) detailScroll++; else if (sy > 0 && detailScroll > 0) detailScroll--; return true; }
        if (sy > 0 && page > 0) { page--; return true; } if (sy < 0) { page++; return true; }
        return super.mouseScrolled(mx, my, sx, sy);
    }
    @Override public boolean isPauseScreen() { return false; }
}
