package com.dianalite;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

public class WikiScreen extends Screen {
    public record ItemEntry(String id, String name, String iconSpec, List<String> sources, String[] recipeGrid, List<String> usedIn) {}
    public record MobDrop(String itemId, String count, String chance) {}
    public record MobEntry(String id, String name, String iconSpec, List<MobDrop> drops, String lore) {}
    public record PetEntry(String id, String name, String iconSpec, List<String> sources, String lore) {}

    public static boolean openNextTick = false;
    private static String lastSearch = "", activeTab = "Items";
    private static int page = 0, detailScroll = 0;
    private static ItemEntry selectedItem = null;
    private static MobEntry selectedMob = null;
    private static PetEntry selectedPet = null;

    private static boolean loaded = false;
    private static final List<ItemEntry> ALL_ITEMS = new ArrayList<>();
    private static final Map<String, ItemEntry> ITEM_BY_ID = new HashMap<>();
    private static final List<MobEntry> ALL_MOBS = new ArrayList<>();
    private static final List<PetEntry> ALL_PETS = new ArrayList<>();
    private static final Map<String, ItemStack> ICON_CACHE = new HashMap<>();
    private static final List<int[]> CLICK_SLOTS = new ArrayList<>();
    private static final List<String> CLICK_IDS = new ArrayList<>();

    private EditBox searchBox;
    private final List<ItemEntry> itemResults = new ArrayList<>();
    private final List<MobEntry> mobResults = new ArrayList<>();
    private final List<PetEntry> petResults = new ArrayList<>();

    public WikiScreen() { super(Component.literal("DianaLite Wiki & Recipes")); ensureLoaded(); }
    public static void setQueryAndOpen(String q) {
        lastSearch = q == null ? "" : q.trim();
        selectedItem = null; selectedMob = null; selectedPet = null; page = 0; detailScroll = 0; openNextTick = true;
    }

    private static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try (InputStream in = WikiScreen.class.getResourceAsStream("/assets/dianalite/wiki_db.tsv")) {
            if (in == null) return;
            BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p[0].equals("ITEM") && p.length >= 7) {
                    List<String> srcs = p[4].isEmpty() ? List.of() : Arrays.asList(p[4].split(";;"));
                    String[] grid = p[5].isEmpty() ? new String[0] : p[5].split(",", -1);
                    List<String> used = p[6].isEmpty() ? List.of() : Arrays.asList(p[6].split(","));
                    ItemEntry e = new ItemEntry(p[1], p[2], p[3], srcs, grid, used);
                    ALL_ITEMS.add(e); ITEM_BY_ID.put(p[1], e);
                } else if (p[0].equals("MOB") && p.length >= 6) {
                    List<MobDrop> drops = new ArrayList<>();
                    if (!p[4].isEmpty()) for (String d : p[4].split(";;")) {
                        int c = d.indexOf(':'), b = d.indexOf('|');
                        if (c > 0 && b > c) drops.add(new MobDrop(d.substring(0, c), d.substring(c + 1, b), d.substring(b + 1)));
                    }
                    ALL_MOBS.add(new MobEntry(p[1], p[2], p[3], drops, p[5]));
                } else if (p[0].equals("PET") && p.length >= 6) {
                    List<String> srcs = p[4].isEmpty() ? List.of() : Arrays.asList(p[4].split(";;"));
                    ALL_PETS.add(new PetEntry(p[1], p[2], p[3], srcs, p[5]));
                }
            }
        } catch (Exception ignored) {}
    }

    private static ItemStack getIcon(String spec) {
        if (spec == null || spec.isEmpty()) return new ItemStack(Items.PAPER);
        return ICON_CACHE.computeIfAbsent(spec, raw -> {
            try {
                String core = raw, packModel = null;
                int caret = raw.indexOf('^');
                if (caret > 0) { core = raw.substring(0, caret); packModel = raw.substring(caret + 1); }
                String baseId = core, tex = null, dye = null;
                int pipe = core.indexOf('|'), hash = core.indexOf('#');
                if (pipe > 0) { baseId = core.substring(0, pipe); tex = core.substring(pipe + 1); }
                else if (hash > 0) { baseId = core.substring(0, hash); dye = core.substring(hash + 1); }
                Item item = BuiltInRegistries.ITEM.getValue(baseId.contains(":") ? Identifier.parse(baseId) : Identifier.withDefaultNamespace(baseId));
                ItemStack st = (item != null && item != Items.AIR) ? new ItemStack(item) : new ItemStack(Items.PAPER);
                if (tex != null && !tex.isEmpty()) {
                    Multimap<String, Property> mm = HashMultimap.create();
                    mm.put("textures", new Property("textures", tex));
                    st.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(UUID.randomUUID(), "sb", new PropertyMap(mm))));
                } else if (dye != null) st.set(DataComponents.DYED_COLOR, new DyedItemColor(Integer.parseInt(dye)));
                if (packModel != null && !packModel.isEmpty()) {
                    Identifier mid = Identifier.parse(packModel);
                    if (Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(mid.getNamespace(), "items/" + mid.getPath() + ".json")).isPresent()) {
                        st.set(DataComponents.ITEM_MODEL, mid);
                    }
                }
                return st;
            } catch (Exception e) { return new ItemStack(Items.PAPER); }
        });
    }
    @Override
    protected void init() {
        int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        searchBox = new EditBox(this.font, px + 8, py + 46, 162, 16, Component.literal("Search"));
        searchBox.setMaxLength(64); searchBox.setValue(lastSearch);
        searchBox.setResponder(q -> { lastSearch = q; page = 0; refreshSearch(); });
        this.addRenderableWidget(searchBox);
        refreshSearch();
    }

    private void refreshSearch() {
        String q = lastSearch.trim().toLowerCase();
        itemResults.clear(); mobResults.clear(); petResults.clear();
        for (ItemEntry e : ALL_ITEMS) if (q.isEmpty() || e.name().toLowerCase().contains(q) || e.id().toLowerCase().contains(q)) itemResults.add(e);
        for (MobEntry m : ALL_MOBS) if (q.isEmpty() || m.name().toLowerCase().contains(q) || m.id().toLowerCase().contains(q)) mobResults.add(m);
        for (PetEntry p : ALL_PETS) if (q.isEmpty() || p.name().toLowerCase().contains(q) || p.id().toLowerCase().contains(q)) petResults.add(p);
        if (selectedItem == null && !itemResults.isEmpty()) selectedItem = itemResults.get(0);
        if (selectedMob == null && !mobResults.isEmpty()) selectedMob = mobResults.get(0);
        if (selectedPet == null && !petResults.isEmpty()) selectedPet = petResults.get(0);
    }

    private void regSlot(int x, int y, String id) { CLICK_SLOTS.add(new int[]{x, y}); CLICK_IDS.add(id); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        CLICK_SLOTS.clear(); CLICK_IDS.clear();
        int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xF20D1017);
        g.fill(px, py + 23, px + pw, py + 24, 0x22FFFFFF);
        g.text(this.font, "§d§lDianaLite SkyBlock Wiki §8(/dlwiki)", px + 10, py + 8, 0xFFFFFFFF, true);
        g.fill(px + pw - 50, py + 5, px + pw - 8, py + 20, 0x26FF80DF);
        g.centeredText(this.font, "§7Close", px + pw - 29, py + 9, 0xFFFFFFFF);

        String[] tabs = {"Items", "Mobs", "Pets"};
        for (int i = 0; i < 3; i++) {
            int tx = px + 8 + i * 52;
            boolean act = tabs[i].equals(activeTab);
            g.fill(tx, py + 27, tx + 49, py + 42, act ? 0x33FF80DF : 0xFF181D2A);
            g.centeredText(this.font, (act ? "§d§l" : "§7") + tabs[i], tx + 25, py + 31, 0xFFFFFFFF);
        }

        int lx = px + 8, lw = 162, perPage = "Items".equals(activeTab) ? 72 : 10;
        int total = "Items".equals(activeTab) ? itemResults.size() : ("Mobs".equals(activeTab) ? mobResults.size() : petResults.size());
        int maxPage = Math.max(0, (total - 1) / perPage);
        if (page > maxPage) page = maxPage;
        g.text(this.font, "§7Page §f" + (page + 1) + "/" + (maxPage + 1) + " §8(" + total + ")", lx, py + 67, 0xFFFFFFFF, false);
        g.fill(lx + lw - 34, py + 65, lx + lw - 19, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7◀", lx + lw - 27, py + 67, 0xFFFFFFFF);
        g.fill(lx + lw - 17, py + 65, lx + lw - 2, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7▶", lx + lw - 10, py + 67, 0xFFFFFFFF);
        String hoverTip = null;
        int start = page * perPage;
        if ("Items".equals(activeTab)) {
            for (int i = 0; i < 72 && start + i < total; i++) {
                ItemEntry e = itemResults.get(start + i);
                int sx = lx + (i % 8) * 20, sy = py + 80 + (i / 8) * 20;
                boolean hov = mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18;
                g.fill(sx, sy, sx + 18, sy + 18, e == selectedItem ? 0x66D99B26 : (hov ? 0x44FFFFFF : 0xFF151923));
                g.item(getIcon(e.iconSpec()), sx + 1, sy + 1);
                if (hov) hoverTip = e.name();
            }
        } else if ("Mobs".equals(activeTab)) {
            for (int i = 0; i < 10 && start + i < total; i++) {
                MobEntry m = mobResults.get(start + i);
                int ry = py + 80 + i * 18;
                g.fill(lx, ry, lx + lw, ry + 16, m == selectedMob ? 0x6622C55E : 0xFF151923);
                g.item(getIcon(m.iconSpec()), lx + 1, ry);
                g.text(this.font, this.font.plainSubstrByWidth(m.name(), lw - 22), lx + 19, ry + 4, 0xFFE6E8EE, false);
            }
        } else {
            for (int i = 0; i < 10 && start + i < total; i++) {
                PetEntry p = petResults.get(start + i);
                int ry = py + 80 + i * 18;
                g.fill(lx, ry, lx + lw, ry + 16, p == selectedPet ? 0x66D99B26 : 0xFF151923);
                g.item(getIcon(p.iconSpec()), lx + 1, ry);
                g.text(this.font, this.font.plainSubstrByWidth(p.name(), lw - 22), lx + 19, ry + 4, 0xFFE6E8EE, false);
            }
        }

        int rx = px + 178, rw = pw - 186;
        g.fill(rx - 4, py + 44, px + pw - 6, py + ph - 8, 0x16FFFFFF);
        if ("Items".equals(activeTab) && selectedItem != null) {
            g.item(getIcon(selectedItem.iconSpec()), rx, py + 47);
            g.text(this.font, "§6§l" + this.font.plainSubstrByWidth(selectedItem.name(), rw - 68), rx + 20, py + 51, 0xFFFFFFFF, false);
            g.fill(rx + rw - 42, py + 47, rx + rw, py + 61, 0x2622C55E);
            g.centeredText(this.font, "§a+ Track", rx + rw - 21, py + 50, 0xFFFFFFFF);
            int cy = py + 68;
            if (selectedItem.recipeGrid().length == 9) {
                g.text(this.font, "§bCrafting Recipe:", rx, cy, 0xFFFFFFFF, false); cy += 11;
                for (int i = 0; i < 9; i++) {
                    int gx = rx + (i % 3) * 20, gy = cy + (i / 3) * 20;
                    g.fill(gx, gy, gx + 18, gy + 18, 0xFF151923);
                    String sl = selectedItem.recipeGrid()[i];
                    if (sl != null && !sl.isEmpty()) {
                        String[] sp = sl.split(":");
                        ItemEntry ing = ITEM_BY_ID.get(sp[0]);
                        g.item(getIcon(ing != null ? ing.iconSpec() : "minecraft:paper"), gx + 1, gy + 1);
                        if (sp.length > 1 && !sp[1].equals("1")) g.text(this.font, sp[1], gx + 11, gy + 10, 0xFFFFFFFF, true);
                        regSlot(gx, gy, sp[0]);
                        if (mx >= gx && mx < gx + 18 && my >= gy && my < gy + 18 && ing != null) hoverTip = ing.name();
                    }
                }
                cy += 64;
            }
            if (!selectedItem.sources().isEmpty()) {
                g.text(this.font, "§aHow to Obtain / Sources:", rx, cy, 0xFFFFFFFF, false); cy += 11;
                for (String src : selectedItem.sources()) { if (cy > py + ph - 48) break; g.text(this.font, "§7• §f" + this.font.plainSubstrByWidth(src, rw - 10), rx, cy, 0xFFFFFFFF, false); cy += 10; }
                cy += 3;
            }
            if (!selectedItem.usedIn().isEmpty() && cy < py + ph - 24) {
                g.text(this.font, "§eUsed In (" + selectedItem.usedIn().size() + "):", rx, cy, 0xFFFFFFFF, false); cy += 11;
                int cols = Math.max(1, rw / 20);
                for (int i = 0; i < selectedItem.usedIn().size() && i < cols * 2; i++) {
                    String uid = selectedItem.usedIn().get(i); ItemEntry ue = ITEM_BY_ID.get(uid);
                    int ux = rx + (i % cols) * 20, uy = cy + (i / cols) * 20; if (uy + 18 > py + ph - 10) break;
                    g.fill(ux, uy, ux + 18, uy + 18, 0xFF151923); g.item(getIcon(ue != null ? ue.iconSpec() : "minecraft:paper"), ux + 1, uy + 1); regSlot(ux, uy, uid);
                    if (mx >= ux && mx < ux + 18 && my >= uy && my < uy + 18 && ue != null) hoverTip = ue.name();
                }
            }
        } else if ("Mobs".equals(activeTab) && selectedMob != null) {
            g.item(getIcon(selectedMob.iconSpec()), rx, py + 47); g.text(this.font, "§a§l" + this.font.plainSubstrByWidth(selectedMob.name(), rw - 24), rx + 20, py + 51, 0xFFFFFFFF, false);
            int cy = py + 68; if (!selectedMob.lore().isEmpty()) { g.text(this.font, "§7" + this.font.plainSubstrByWidth(selectedMob.lore(), rw - 4), rx, cy, 0xFFFFFFFF, false); cy += 12; }
            g.text(this.font, "§eDrops (" + selectedMob.drops().size() + "):", rx, cy, 0xFFFFFFFF, false); cy += 12;
            int maxRows = Math.max(1, (py + ph - 14 - cy) / 17);
            if (detailScroll > Math.max(0, selectedMob.drops().size() - maxRows)) detailScroll = Math.max(0, selectedMob.drops().size() - maxRows);
            for (int i = 0; i < maxRows && detailScroll + i < selectedMob.drops().size(); i++) {
                MobDrop md = selectedMob.drops().get(detailScroll + i); ItemEntry di = ITEM_BY_ID.get(md.itemId());
                g.fill(rx, cy, rx + rw, cy + 15, 0xFF131824); g.item(getIcon(di != null ? di.iconSpec() : "minecraft:paper"), rx + 2, cy - 1);
                String line = (di != null ? di.name() : md.itemId()) + " §7x" + md.count() + (md.chance().isEmpty() ? "" : " §b(" + md.chance() + ")");
                g.text(this.font, "§f" + this.font.plainSubstrByWidth(line, rw - 22), rx + 20, cy + 3, 0xFFFFFFFF, false); regSlot(rx, cy, md.itemId());
                if (mx >= rx && mx < rx + rw && my >= cy && my < cy + 15 && di != null) hoverTip = di.name();
                cy += 17;
            }
        } else if ("Pets".equals(activeTab) && selectedPet != null) {
            g.item(getIcon(selectedPet.iconSpec()), rx, py + 47); g.text(this.font, "§6§l" + this.font.plainSubstrByWidth(selectedPet.name() + " Pet", rw - 24), rx + 20, py + 51, 0xFFFFFFFF, false);
            int cy = py + 68;
            if (!selectedPet.sources().isEmpty()) { g.text(this.font, "§aHow to Obtain:", rx, cy, 0xFFFFFFFF, false); cy += 11; for (String src : selectedPet.sources()) { g.text(this.font, "§7• §f" + this.font.plainSubstrByWidth(src, rw - 10), rx, cy, 0xFFFFFFFF, false); cy += 10; } cy += 4; }
            g.text(this.font, "§bPerks & Stats:", rx, cy, 0xFFFFFFFF, false); cy += 11;
            for (String pl : selectedPet.lore().split(" \\| ")) { if (cy > py + ph - 14) break; g.text(this.font, "§7" + this.font.plainSubstrByWidth(pl, rw - 4), rx, cy, 0xFFFFFFFF, false); cy += 10; }
        }
        super.extractRenderState(g, mx, my, delta);
        if (hoverTip != null) { int tw = this.font.width(hoverTip) + 10, tx = Math.min(this.width - tw - 4, mx + 8), ty = Math.max(4, my - 14); g.fill(tx, ty, tx + tw, ty + 14, 0xEE090B10); g.text(this.font, hoverTip, tx + 5, ty + 3, 0xFFFFFFFF, false); }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        double mx = ev.x(), my = ev.y(); int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12), px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        if (mx >= px + pw - 50 && mx <= px + pw - 8 && my >= py + 5 && my <= py + 20) { this.onClose(); return true; }
        String[] tabs = {"Items", "Mobs", "Pets"};
        for (int i = 0; i < 3; i++) { int tx = px + 8 + i * 52; if (mx >= tx && mx <= tx + 49 && my >= py + 27 && my <= py + 42) { activeTab = tabs[i]; page = 0; detailScroll = 0; return true; } }
        int lx = px + 8, lw = 162, perPage = "Items".equals(activeTab) ? 72 : 10, total = "Items".equals(activeTab) ? itemResults.size() : ("Mobs".equals(activeTab) ? mobResults.size() : petResults.size()), maxPage = Math.max(0, (total - 1) / perPage);
        if (my >= py + 65 && my <= py + 77) { if (mx >= lx + lw - 34 && mx <= lx + lw - 19 && page > 0) { page--; return true; } if (mx >= lx + lw - 17 && mx <= lx + lw - 2 && page < maxPage) { page++; return true; } }
        if ("Items".equals(activeTab)) {
            for (int i = 0; i < 72 && page * 72 + i < itemResults.size(); i++) { int sx = lx + (i % 8) * 20, sy = py + 80 + (i / 8) * 20; if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) { selectedItem = itemResults.get(page * 72 + i); detailScroll = 0; return true; } }
            int rx = px + 178, rw = pw - 186;
            if (selectedItem != null && mx >= rx + rw - 42 && mx <= rx + rw && my >= py + 47 && my <= py + 61 && Minecraft.getInstance().player != null) { Minecraft.getInstance().player.connection.sendCommand("dltrack " + selectedItem.id() + " " + selectedItem.name()); this.onClose(); return true; }
        } else if ("Mobs".equals(activeTab)) {
            for (int i = 0; i < 10 && page * 10 + i < mobResults.size(); i++) { int ry = py + 80 + i * 18; if (mx >= lx && mx < lx + lw && my >= ry && my < ry + 16) { selectedMob = mobResults.get(page * 10 + i); detailScroll = 0; return true; } }
        } else {
            for (int i = 0; i < 10 && page * 10 + i < petResults.size(); i++) { int ry = py + 80 + i * 18; if (mx >= lx && mx < lx + lw && my >= ry && my < ry + 16) { selectedPet = petResults.get(page * 10 + i); detailScroll = 0; return true; } }
        }
        for (int i = 0; i < CLICK_SLOTS.size(); i++) { int[] b = CLICK_SLOTS.get(i); if (mx >= b[0] && mx < b[0] + 18 && my >= b[1] && my < b[1] + 18) { ItemEntry t = ITEM_BY_ID.get(CLICK_IDS.get(i)); if (t != null) { activeTab = "Items"; selectedItem = t; detailScroll = 0; return true; } } }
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
