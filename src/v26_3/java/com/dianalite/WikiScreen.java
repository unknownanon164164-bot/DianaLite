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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

public class WikiScreen extends Screen {
    public record ItemEntry(String id, String name, String iconSpec, List<String> sources, String[] recipeGrid, List<String> usedIn) {}
    public record MobDrop(String itemId, String count, String chance) {}
    public record MobEntry(String id, String name, String iconSpec, List<MobDrop> drops, String lore) {}
    public record PetEntry(String id, String name, String iconSpec, List<String> sources, String lore) {}

    private static boolean loaded = false;
    private static final List<ItemEntry> ALL_ITEMS = new ArrayList<>();
    private static final Map<String, ItemEntry> ITEM_BY_ID = new HashMap<>();
    private static final List<MobEntry> ALL_MOBS = new ArrayList<>();
    private static final List<PetEntry> ALL_PETS = new ArrayList<>();
    private static final Map<String, ItemStack> ICON_CACHE = new HashMap<>();
    private static final List<int[]> CLICK_SLOTS = new ArrayList<>();
    private static final List<String> CLICK_IDS = new ArrayList<>();
    private static String pendingTrackItem = null, pendingTrackLabel = null;
    private EditBox searchBox;
    private String activeTab = "Items", query = "";
    private final List<ItemEntry> itemResults = new ArrayList<>();
    private final List<MobEntry> mobResults = new ArrayList<>();
    private final List<PetEntry> petResults = new ArrayList<>();
    private ItemEntry selectedItem = null;
    private MobEntry selectedMob = null;
    private PetEntry selectedPet = null;
    private int page = 0, detailScroll = 0;

    public WikiScreen(String initialQuery) { super(Component.literal("DianaLite SkyBlock Wiki")); if (initialQuery != null) this.query = initialQuery; }
    public static void open(String q) { ensureLoaded(); Minecraft.getInstance().setScreen(new WikiScreen(q)); }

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
        int pw = Math.min(486, this.width - 12), px = (this.width - pw) / 2, py = Math.max(8, (this.height - 236) / 2);
        searchBox = new EditBox(this.font, px + 8, py + 24, 160, 16, Component.literal("Search"));
        searchBox.setMaxLength(64); searchBox.setValue(query);
        searchBox.setResponder(q -> { this.query = q; this.page = 0; refreshSearch(); });
        this.addRenderableWidget(searchBox);
        refreshSearch();
    }

    private void refreshSearch() {
        String q = query.trim().toLowerCase();
        itemResults.clear(); mobResults.clear(); petResults.clear();
        for (ItemEntry e : ALL_ITEMS) if (q.isEmpty() || e.name().toLowerCase().contains(q) || e.id().toLowerCase().contains(q)) itemResults.add(e);
        for (MobEntry m : ALL_MOBS) if (q.isEmpty() || m.name().toLowerCase().contains(q) || m.id().toLowerCase().contains(q)) mobResults.add(m);
        for (PetEntry p : ALL_PETS) if (q.isEmpty() || p.name().toLowerCase().contains(q) || p.id().toLowerCase().contains(q)) petResults.add(p);
        if (selectedItem == null && !itemResults.isEmpty()) selectedItem = itemResults.get(0);
        if (selectedMob == null && !mobResults.isEmpty()) selectedMob = mobResults.get(0);
        if (selectedPet == null && !petResults.isEmpty()) selectedPet = petResults.get(0);
    }

    private void registerSlot(int x, int y, String id) { CLICK_SLOTS.add(new int[]{x, y}); CLICK_IDS.add(id); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        CLICK_SLOTS.clear(); CLICK_IDS.clear();
        int pw = Math.min(486, this.width - 12), px = (this.width - pw) / 2, py = Math.max(8, (this.height - 236) / 2);
        g.fill(px, py, px + pw, py + 236, 0xEC101218);
        g.fill(px, py, px + pw, py + 20, 0xFF1A1F2B);
        String[] tabs = {"Items", "Mobs", "Pets"};
        for (int i = 0; i < 3; i++) {
            int tx = px + 8 + i * 44;
            g.fill(tx, py + 3, tx + 41, py + 17, tabs[i].equals(activeTab) ? 0xFFD99B26 : 0xFF282E3D);
            g.drawString(this.font, tabs[i], tx + 6, py + 6, tabs[i].equals(activeTab) ? 0xFF101218 : 0xFFE6E8EE, false);
        }
        String cntStr = "Items".equals(activeTab) ? itemResults.size() + " items" : ("Mobs".equals(activeTab) ? mobResults.size() + " mobs" : petResults.size() + " pets");
        g.drawString(this.font, cntStr, px + pw - 96, py + 6, 0xFF9AA4B8, false);
        g.drawString(this.font, "X", px + pw - 14, py + 6, 0xFFFF6B6B, false);
        super.render(g, mx, my, pt);

        int lx = px + 8, ly = py + 44, perPage = "Items".equals(activeTab) ? 72 : 10;
        int total = "Items".equals(activeTab) ? itemResults.size() : ("Mobs".equals(activeTab) ? mobResults.size() : petResults.size());
        int maxPage = Math.max(0, (total - 1) / perPage);
        if (page > maxPage) page = maxPage;
        ItemEntry hoveredLeftItem = null;
        if ("Items".equals(activeTab)) {
            for (int i = 0; i < 72 && page * 72 + i < itemResults.size(); i++) {
                ItemEntry e = itemResults.get(page * 72 + i);
                int sx = lx + (i % 8) * 20, sy = ly + (i / 8) * 18;
                boolean hov = mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18;
                g.fill(sx, sy, sx + 18, sy + 18, e == selectedItem ? 0x66D99B26 : (hov ? 0x44FFFFFF : 0x22FFFFFF));
                g.renderItem(getIcon(e.iconSpec()), sx + 1, sy + 1);
                if (hov) hoveredLeftItem = e;
            }
        } else if ("Mobs".equals(activeTab)) {
            for (int i = 0; i < 10 && page * 10 + i < mobResults.size(); i++) {
                MobEntry m = mobResults.get(page * 10 + i);
                int ry = ly + i * 16;
                g.fill(lx, ry, lx + 160, ry + 15, m == selectedMob ? 0x66D99B26 : (mx >= lx && mx < lx + 160 && my >= ry && my < ry + 15 ? 0x33FFFFFF : 0x1AFFFFFF));
                g.renderItem(getIcon(m.iconSpec()), lx + 1, ry - 1);
                g.drawString(this.font, this.font.plainSubstrByWidth(m.name(), 138), lx + 19, ry + 4, 0xFFE6E8EE, false);
            }
        } else {
            for (int i = 0; i < 10 && page * 10 + i < petResults.size(); i++) {
                PetEntry p = petResults.get(page * 10 + i);
                int ry = ly + i * 16;
                g.fill(lx, ry, lx + 160, ry + 15, p == selectedPet ? 0x66D99B26 : (mx >= lx && mx < lx + 160 && my >= ry && my < ry + 15 ? 0x33FFFFFF : 0x1AFFFFFF));
                g.renderItem(getIcon(p.iconSpec()), lx + 1, ry - 1);
                g.drawString(this.font, this.font.plainSubstrByWidth(p.name(), 138), lx + 19, ry + 4, 0xFFE6E8EE, false);
            }
        }
        g.drawString(this.font, "< Prev", lx, py + 218, page > 0 ? 0xFFE6E8EE : 0xFF555E70, false);
        g.drawString(this.font, (page + 1) + "/" + (maxPage + 1), lx + 64, py + 218, 0xFF9AA4B8, false);
        g.drawString(this.font, "Next >", lx + 124, py + 218, page < maxPage ? 0xFFE6E8EE : 0xFF555E70, false);
        int rx = px + 176, ry = py + 26, rw = pw - 184;
        g.fill(rx - 4, py + 22, px + pw - 6, py + 230, 0x22FFFFFF);
        ItemEntry hoveredDetailItem = null;
        if ("Items".equals(activeTab) && selectedItem != null) {
            g.renderItem(getIcon(selectedItem.iconSpec()), rx, ry);
            g.drawString(this.font, this.font.plainSubstrByWidth(selectedItem.name(), rw - 64), rx + 20, ry + 4, 0xFFFFD166, false);
            g.fill(rx + rw - 42, ry + 1, rx + rw, ry + 15, 0xFF2E6F40);
            g.drawString(this.font, "+ Track", rx + rw - 39, ry + 4, 0xFFFFFFFF, false);
            int cy = ry + 20;
            if (selectedItem.recipeGrid().length == 9) {
                g.drawString(this.font, "Crafting Recipe:", rx, cy, 0xFF70D6FF, false); cy += 11;
                for (int i = 0; i < 9; i++) {
                    int gx = rx + (i % 3) * 20, gy = cy + (i / 3) * 18;
                    g.fill(gx, gy, gx + 18, gy + 18, 0x33FFFFFF);
                    String slot = selectedItem.recipeGrid()[i];
                    if (slot != null && !slot.isEmpty()) {
                        String[] sp = slot.split(":");
                        ItemEntry ing = ITEM_BY_ID.get(sp[0]);
                        g.renderItem(getIcon(ing != null ? ing.iconSpec() : "minecraft:paper"), gx + 1, gy + 1);
                        if (sp.length > 1 && !sp[1].equals("1")) g.drawString(this.font, sp[1], gx + 11, gy + 10, 0xFFFFFFFF, true);
                        registerSlot(gx, gy, sp[0]);
                        if (mx >= gx && mx < gx + 18 && my >= gy && my < gy + 18 && ing != null) hoveredDetailItem = ing;
                    }
                }
                cy += 58;
            }
            if (!selectedItem.sources().isEmpty()) {
                g.drawString(this.font, "How to Obtain / Sources:", rx, cy, 0xFF80ED99, false); cy += 11;
                List<String> wrapped = new ArrayList<>();
                for (String src : selectedItem.sources()) for (var seq : this.font.split(Component.literal("• " + src), rw - 4)) wrapped.add(seq.toString());
                for (String src : selectedItem.sources()) {
                    if (cy > py + 178) break;
                    g.drawString(this.font, this.font.plainSubstrByWidth("• " + src, rw - 4), rx, cy, 0xFFE6E8EE, false); cy += 10;
                }
                cy += 4;
            }
            if (!selectedItem.usedIn().isEmpty() && cy < py + 206) {
                g.drawString(this.font, "Used In (" + selectedItem.usedIn().size() + "):", rx, cy, 0xFFFF9F1C, false); cy += 11;
                int cols = Math.max(1, rw / 20);
                for (int i = 0; i < selectedItem.usedIn().size() && i < cols * 2; i++) {
                    String uid = selectedItem.usedIn().get(i);
                    ItemEntry ue = ITEM_BY_ID.get(uid);
                    int ux = rx + (i % cols) * 20, uy = cy + (i / cols) * 18;
                    if (uy + 18 > py + 228) break;
                    g.fill(ux, uy, ux + 18, uy + 18, 0x33FFFFFF);
                    g.renderItem(getIcon(ue != null ? ue.iconSpec() : "minecraft:paper"), ux + 1, uy + 1);
                    registerSlot(ux, uy, uid);
                    if (mx >= ux && mx < ux + 18 && my >= uy && my < uy + 18 && ue != null) hoveredDetailItem = ue;
                }
            }
        } else if ("Mobs".equals(activeTab) && selectedMob != null) {
            g.renderItem(getIcon(selectedMob.iconSpec()), rx, ry);
            g.drawString(this.font, this.font.plainSubstrByWidth(selectedMob.name(), rw - 24), rx + 20, ry + 4, 0xFFFF6B6B, false);
            int cy = ry + 20;
            if (!selectedMob.lore().isEmpty()) { g.drawString(this.font, this.font.plainSubstrByWidth(selectedMob.lore(), rw - 4), rx, cy, 0xFF9AA4B8, false); cy += 12; }
            g.drawString(this.font, "Drops (" + selectedMob.drops().size() + "):", rx, cy, 0xFF80ED99, false); cy += 12;
            int maxRows = (py + 226 - cy) / 18;
            if (detailScroll > Math.max(0, selectedMob.drops().size() - maxRows)) detailScroll = Math.max(0, selectedMob.drops().size() - maxRows);
            for (int i = 0; i < maxRows && detailScroll + i < selectedMob.drops().size(); i++) {
                MobDrop d = selectedMob.drops().get(detailScroll + i);
                ItemEntry di = ITEM_BY_ID.get(d.itemId());
                g.renderItem(getIcon(di != null ? di.iconSpec() : "minecraft:paper"), rx, cy - 2);
                String line = (di != null ? di.name() : d.itemId()) + " x" + d.count() + (d.chance().isEmpty() ? "" : " (" + d.chance() + ")");
                g.drawString(this.font, this.font.plainSubstrByWidth(line, rw - 22), rx + 20, cy + 3, 0xFFE6E8EE, false);
                registerSlot(rx, cy - 2, d.itemId());
                if (mx >= rx && mx < rx + rw && my >= cy - 2 && my < cy + 16 && di != null) hoveredDetailItem = di;
                cy += 18;
            }
        } else if ("Pets".equals(activeTab) && selectedPet != null) {
            g.renderItem(getIcon(selectedPet.iconSpec()), rx, ry);
            g.drawString(this.font, this.font.plainSubstrByWidth(selectedPet.name() + " Pet", rw - 24), rx + 20, ry + 4, 0xFFFFD166, false);
            int cy = ry + 22;
            if (!selectedPet.sources().isEmpty()) {
                g.drawString(this.font, "How to Obtain:", rx, cy, 0xFF80ED99, false); cy += 11;
                for (String src : selectedPet.sources()) { g.drawString(this.font, this.font.plainSubstrByWidth("• " + src, rw - 4), rx, cy, 0xFFE6E8EE, false); cy += 10; }
                cy += 4;
            }
            g.drawString(this.font, "Perks & Stats (Max Tier):", rx, cy, 0xFF70D6FF, false); cy += 11;
            for (String pl : selectedPet.lore().split(" \\| ")) {
                if (cy > py + 220) break;
                g.drawString(this.font, this.font.plainSubstrByWidth(pl, rw - 4), rx, cy, 0xFFCED4DA, false); cy += 10;
            }
        }
        ItemEntry hov = hoveredDetailItem != null ? hoveredDetailItem : hoveredLeftItem;
        if (hov != null) g.setTooltipForNextRenderOverride(Component.literal(hov.name()));
    }
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent ev, boolean dbl) {
        double mx = ev.x(), my = ev.y();
        int pw = Math.min(486, this.width - 12), px = (this.width - pw) / 2, py = Math.max(8, (this.height - 236) / 2);
        if (mx >= px + pw - 18 && mx <= px + pw - 4 && my >= py + 2 && my <= py + 18) { this.onClose(); return true; }
        String[] tabs = {"Items", "Mobs", "Pets"};
        for (int i = 0; i < 3; i++) {
            int tx = px + 8 + i * 44;
            if (mx >= tx && mx <= tx + 41 && my >= py + 3 && my <= py + 17) { activeTab = tabs[i]; page = 0; detailScroll = 0; return true; }
        }
        int lx = px + 8, ly = py + 44, perPage = "Items".equals(activeTab) ? 72 : 10;
        int total = "Items".equals(activeTab) ? itemResults.size() : ("Mobs".equals(activeTab) ? mobResults.size() : petResults.size());
        int maxPage = Math.max(0, (total - 1) / perPage);
        if (my >= py + 214 && my <= py + 228) {
            if (mx >= lx && mx <= lx + 44 && page > 0) { page--; return true; }
            if (mx >= lx + 120 && mx <= lx + 164 && page < maxPage) { page++; return true; }
        }
        if ("Items".equals(activeTab)) {
            for (int i = 0; i < 72 && page * 72 + i < itemResults.size(); i++) {
                int sx = lx + (i % 8) * 20, sy = ly + (i / 8) * 18;
                if (mx >= sx && mx < sx + 18 && my >= sy && my < sy + 18) { selectedItem = itemResults.get(page * 72 + i); detailScroll = 0; return true; }
            }
            int rx = px + 176, ry = py + 26, rw = pw - 184;
            if (selectedItem != null && mx >= rx + rw - 42 && mx <= rx + rw && my >= ry + 1 && my <= ry + 15) {
                pendingTrackItem = selectedItem.id(); pendingTrackLabel = selectedItem.name(); this.onClose(); return true;
            }
        } else if ("Mobs".equals(activeTab)) {
            for (int i = 0; i < 10 && page * 10 + i < mobResults.size(); i++) {
                int ry = ly + i * 16;
                if (mx >= lx && mx < lx + 160 && my >= ry && my < ry + 15) { selectedMob = mobResults.get(page * 10 + i); detailScroll = 0; return true; }
            }
        } else {
            for (int i = 0; i < 10 && page * 10 + i < petResults.size(); i++) {
                int ry = ly + i * 16;
                if (mx >= lx && mx < lx + 160 && my >= ry && my < ry + 15) { selectedPet = petResults.get(page * 10 + i); detailScroll = 0; return true; }
            }
        }
        for (int i = 0; i < CLICK_SLOTS.size(); i++) {
            int[] b = CLICK_SLOTS.get(i);
            if (mx >= b[0] && mx < b[0] + 18 && my >= b[1] && my < b[1] + 18) {
                ItemEntry target = ITEM_BY_ID.get(CLICK_IDS.get(i));
                if (target != null) { activeTab = "Items"; selectedItem = target; detailScroll = 0; return true; }
            }
        }
        return super.mouseClicked(ev, dbl);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int pw = Math.min(486, this.width - 12), px = (this.width - pw) / 2;
        if (mx >= px + 174) { if (sy < 0) detailScroll++; else if (sy > 0 && detailScroll > 0) detailScroll--; return true; }
        int perPage = "Items".equals(activeTab) ? 72 : 10;
        int total = "Items".equals(activeTab) ? itemResults.size() : ("Mobs".equals(activeTab) ? mobResults.size() : petResults.size());
        int maxPage = Math.max(0, (total - 1) / perPage);
        if (sy < 0 && page < maxPage) { page++; return true; }
        if (sy > 0 && page > 0) { page--; return true; }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    public static void tickPendingTrack(Minecraft mc) {
        if (pendingTrackItem != null && mc.screen == null) {
            String id = pendingTrackItem, lbl = pendingTrackLabel; pendingTrackItem = null; pendingTrackLabel = null;
            if (mc.player != null && mc.player.connection != null) mc.player.connection.sendCommand("dltrack " + id + " " + lbl);
        }
    }
    @Override public boolean isPauseScreen() { return false; }
}
