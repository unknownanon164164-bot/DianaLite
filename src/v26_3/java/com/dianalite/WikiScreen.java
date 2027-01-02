package com.dianalite;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import java.util.*;

public class WikiScreen extends Screen {
    public static boolean openNextTick = false;
    public static void setQueryAndOpen(String q) {
        lastSearch = q == null ? "" : q.trim();
        selectedItem = null; selectedMob = null; page = 0; detailScroll = 0; usedPage = 0; openNextTick = true;
    }

    private static String activeTab = "Items", lastSearch = "";
    private static int page = 0, detailScroll = 0, usedPage = 0;
    private static WikiCatalog.ItemEntry selectedItem = null;
    private static WikiCatalog.MobEntry selectedMob = null;
    private static final Deque<Object> HISTORY = new ArrayDeque<>();
    private static final Map<String, ItemStack> ICON_CACHE = new HashMap<>();

    private EditBox searchBox;
    private List<WikiCatalog.ItemEntry> itemResults = List.of();
    private List<WikiCatalog.MobEntry> mobResults = List.of();

    public WikiScreen() { super(Component.literal("DianaLite Wiki & Recipes")); }

    private static ItemStack getIcon(String spec) { return getIcon(spec, null, null); }

    private static ItemStack getIcon(String spec, String sbId, String sbName) {
        if (spec == null || spec.isEmpty()) return new ItemStack(Items.PAPER);
        String cacheKey = (sbId != null ? sbId + "@" : "") + spec;
        return ICON_CACHE.computeIfAbsent(cacheKey, rawKey -> {
            try {
                String coreSpec = spec, packModel = null;
                int caret = spec.indexOf('^');
                if (caret > 0) { coreSpec = spec.substring(0, caret); packModel = spec.substring(caret + 1); }
                String baseId = coreSpec, tex = null, dye = null;
                int pipe = coreSpec.indexOf('|'), hash = coreSpec.indexOf('#');
                if (pipe > 0) { baseId = coreSpec.substring(0, pipe); tex = coreSpec.substring(pipe + 1); }
                else if (hash > 0) { baseId = coreSpec.substring(0, hash); dye = coreSpec.substring(hash + 1); }
                Identifier id = baseId.contains(":") ? Identifier.parse(baseId) : Identifier.withDefaultNamespace(baseId);
                Item item = BuiltInRegistries.ITEM.getValue(id);
                ItemStack st = (item != null && item != Items.AIR) ? new ItemStack(item) : new ItemStack(Items.PAPER);
                if (tex != null && !tex.isEmpty()) {
                    Multimap<String, Property> mm = HashMultimap.create();
                    mm.put("textures", new Property("textures", tex));
                    st.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(UUID.randomUUID(), "sb", new PropertyMap(mm))));
                } else if (dye != null) {
                    st.set(DataComponents.DYED_COLOR, new DyedItemColor(Integer.parseInt(dye)));
                }
                if (packModel != null && !packModel.isEmpty()) {
                    Identifier mid = Identifier.parse(packModel);
                    Identifier resLoc = Identifier.fromNamespaceAndPath(mid.getNamespace(), "items/" + mid.getPath() + ".json");
                    if (net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(resLoc).isPresent()) {
                        st.set(DataComponents.ITEM_MODEL, mid);
                    }
                }
                if (sbName != null && !sbName.isEmpty()) st.set(DataComponents.CUSTOM_NAME, Component.literal(sbName));
                if (sbId != null && !sbId.isEmpty()) {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("id", sbId);
                    CompoundTag ea = new CompoundTag();
                    ea.putString("id", sbId);
                    tag.put("ExtraAttributes", ea);
                    st.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                }
                return st;
            } catch (Exception e) { return new ItemStack(Items.PAPER); }
        });
    }

    private static ItemStack getItemIconBySkyblockId(String sbId) {
        WikiCatalog.ItemEntry ie = WikiCatalog.ITEMS_BY_ID.get(sbId);
        return ie != null ? getIcon(ie.mcId(), ie.id(), ie.name()) : getIcon("minecraft:paper", sbId, null);
    }

    private void refreshSearch(boolean autoSelect) {
        String q = searchBox != null ? searchBox.getValue() : lastSearch;
        lastSearch = q;
        if ("Items".equals(activeTab)) {
            itemResults = WikiCatalog.searchItems(q);
            if (autoSelect || selectedItem == null) selectedItem = itemResults.isEmpty() ? null : itemResults.get(0);
        } else {
            mobResults = WikiCatalog.searchMobs(q);
            if (autoSelect || selectedMob == null) selectedMob = mobResults.isEmpty() ? null : mobResults.get(0);
        }
    }

    private void jumpToItem(String itemId) {
        WikiCatalog.ensureLoaded();
        WikiCatalog.ItemEntry target = WikiCatalog.ITEMS_BY_ID.get(itemId);
        if (target == null) return;
        if (selectedItem != null) HISTORY.push(selectedItem);
        else if (selectedMob != null) HISTORY.push(selectedMob);
        activeTab = "Items"; selectedItem = target; detailScroll = 0; usedPage = 0;
    }

    @Override
    protected void init() {
        super.init();
        WikiCatalog.ensureLoaded();
        int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        if (this.searchBox == null) {
            this.searchBox = new EditBox(this.font, px + 8, py + 46, 162, 15, Component.literal("Search"));
            this.searchBox.setValue(lastSearch);
            this.searchBox.setResponder(s -> { page = 0; detailScroll = 0; usedPage = 0; refreshSearch(true); });
            addRenderableWidget(this.searchBox);
            this.setFocused(this.searchBox);
        } else {
            this.searchBox.setPosition(px + 8, py + 46);
            if (!this.children().contains(this.searchBox)) addRenderableWidget(this.searchBox);
        }
        refreshSearch(false);
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (super.mouseClicked(e, dbl)) return true;
        if (e.button() != 0) return false;
        double mx = e.x(), my = e.y();
        int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        if (hit(mx, my, px + pw - 50, py + 5, 42, 15)) { onClose(); return true; }
        if (hit(mx, my, px + 8, py + 27, 56, 15)) { activeTab = "Items"; page = 0; detailScroll = 0; usedPage = 0; refreshSearch(false); return true; }
        if (hit(mx, my, px + 68, py + 27, 56, 15)) { activeTab = "Mobs"; page = 0; detailScroll = 0; usedPage = 0; refreshSearch(false); return true; }
        if (!HISTORY.isEmpty() && hit(mx, my, px + pw - 58, py + 27, 50, 15)) {
            Object prev = HISTORY.pop();
            if (prev instanceof WikiCatalog.ItemEntry ie) { activeTab = "Items"; selectedItem = ie; }
            else if (prev instanceof WikiCatalog.MobEntry me) { activeTab = "Mobs"; selectedMob = me; }
            detailScroll = 0; usedPage = 0; return true;
        }
        int lx = px + 8, lw = 162, rx = px + 178, rw = pw - 186;
        boolean itTab = "Items".equals(activeTab);
        int perPage = itTab ? 72 : 10, total = itTab ? itemResults.size() : mobResults.size();
        int maxPage = Math.max(0, (total - 1) / perPage);
        if (hit(mx, my, lx + lw - 34, py + 65, 15, 12) && page > 0) { page--; return true; }
        if (hit(mx, my, lx + lw - 17, py + 65, 15, 12) && page < maxPage) { page++; return true; }
        if (hit(mx, my, rx + rw - 34, py + 47, 15, 12) && detailScroll > 0) { detailScroll--; return true; }
        if (hit(mx, my, rx + rw - 17, py + 47, 15, 12)) { detailScroll++; return true; }

        int start = page * perPage;
        if (itTab) {
            for (int i = 0; i < perPage && start + i < total; i++) {
                if (hit(mx, my, lx + (i % 8) * 20, py + 80 + (i / 8) * 20, 18, 18)) {
                    selectedItem = itemResults.get(start + i); detailScroll = 0; usedPage = 0; return true;
                }
            }
            if (selectedItem != null) {
                List<String> gridList = Arrays.asList(selectedItem.grid());
                if (gridList.size() == 9) {
                    for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
                        String cell = gridList.get(r * 3 + c);
                        if (!cell.isEmpty() && hit(mx, my, rx + 4 + c * 20, py + 124 + r * 20, 18, 18)) {
                            jumpToItem(Arrays.asList(cell.split(":")).get(0)); return true;
                        }
                    }
                }
                List<String> usedList = Arrays.asList(selectedItem.usedIn());
                int usedY = gridList.size() == 9 ? py + 206 : py + 146;
                for (int i = 0; i < 24 && detailScroll * 12 + i < usedList.size(); i++) {
                    if (hit(mx, my, rx + 4 + (i % 12) * 20, usedY + (i / 12) * 20, 18, 18)) {
                        jumpToItem(usedList.get(detailScroll * 12 + i)); return true;
                    }
                }
            }
        } else {
            for (int i = 0; i < perPage && start + i < total; i++) {
                if (hit(mx, my, lx, py + 80 + i * 18, lw, 16)) { selectedMob = mobResults.get(start + i); detailScroll = 0; usedPage = 0; return true; }
            }
            if (selectedMob != null) {
                if (hit(mx, my, rx + rw - 76, py + 45, 40, 15)) {
                    MobTrackConfig.load();
                    List<MobTrackConfig.TrackedMob> list = MobTrackConfig.getActiveList();
                    String mName = selectedMob.name();
                    if (list.stream().noneMatch(tm -> tm.name.equalsIgnoreCase(mName))) {
                        list.add(new MobTrackConfig.TrackedMob(mName, true, true, true, list.size())); MobTrackConfig.save();
                    }
                    if (this.minecraft != null && this.minecraft.player != null) {
                        this.minecraft.player.sendSystemMessage(Component.literal("§a[DianaLite] Added §f" + mName + " §ato /dltrack!"));
                    }
                    return true;
                }
                for (int i = 0; i < 7 && detailScroll + i < selectedMob.drops().size(); i++) {
                    if (hit(mx, my, rx, py + 114 + i * 16, rw, 14)) {
                        jumpToItem(selectedMob.drops().get(detailScroll + i).itemId()); return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int pw = Math.min(486, this.width - 12), px = (this.width - pw) / 2;
        if (mx >= px + 174) { if (sy < 0) detailScroll++; else if (sy > 0 && detailScroll > 0) detailScroll--; return true; }
        if (sy > 0 && page > 0) { page--; return true; }
        if (sy < 0) { page++; return true; }
        return super.mouseScrolled(mx, my, sx, sy);
    }
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xF20D1017);
        g.fill(px, py + 23, px + pw, py + 24, 0x22FFFFFF);
        g.text(this.font, "§d§lDianaLite JEI & Wiki §8(/dlcraft)", px + 10, py + 8, 0xFFFFFFFF, true);
        g.fill(px + pw - 50, py + 5, px + pw - 8, py + 20, 0x26FF80DF);
        g.centeredText(this.font, "§7Close", px + pw - 29, py + 9, 0xFFFFFFFF);

        boolean itTab = "Items".equals(activeTab);
        g.fill(px + 8, py + 27, px + 64, py + 42, itTab ? 0x33FF80DF : 0xFF181D2A);
        g.centeredText(this.font, (itTab ? "§d§l" : "§7") + "Items", px + 36, py + 31, 0xFFFFFFFF);
        g.fill(px + 68, py + 27, px + 124, py + 42, !itTab ? 0x3322C55E : 0xFF181D2A);
        g.centeredText(this.font, (!itTab ? "§a§l" : "§7") + "Mobs", px + 96, py + 31, 0xFFFFFFFF);
        if (!HISTORY.isEmpty()) {
            g.fill(px + pw - 58, py + 27, px + pw - 8, py + 42, 0xFF181D2A);
            g.centeredText(this.font, "§e← Back", px + pw - 33, py + 31, 0xFFFFFFFF);
        }

        int lx = px + 8, lw = 162;
        int perPage = itTab ? 72 : 10, total = itTab ? itemResults.size() : mobResults.size();
        int maxPage = Math.max(0, (total - 1) / perPage);
        if (page > maxPage) page = maxPage;
        g.text(this.font, "§7Page §f" + (page + 1) + "/" + (maxPage + 1) + " §8(" + total + ")", lx, py + 67, 0xFFFFFFFF, false);
        g.fill(lx + lw - 34, py + 65, lx + lw - 19, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7◀", lx + lw - 27, py + 67, 0xFFFFFFFF);
        g.fill(lx + lw - 17, py + 65, lx + lw - 2, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7▶", lx + lw - 10, py + 67, 0xFFFFFFFF);

        String hoverTip = null;
        int start = page * perPage;
        if (itTab) {
            for (int i = 0; i < perPage && start + i < total; i++) {
                WikiCatalog.ItemEntry ie = itemResults.get(start + i);
                int sx = lx + (i % 8) * 20, sy = py + 80 + (i / 8) * 20;
                boolean hov = hit(mouseX, mouseY, sx, sy, 18, 18);
                g.fill(sx, sy, sx + 18, sy + 18, ie == selectedItem ? 0x55FF80DF : (hov ? 0x33FFFFFF : 0xFF161B26));
                g.item(getIcon(ie.mcId(), ie.id(), ie.name()), sx + 1, sy + 1);
                if (hov) hoverTip = "§d" + ie.name();
            }
        } else {
            for (int i = 0; i < perPage && start + i < total; i++) {
                int ry = py + 80 + i * 18;
                String name = mobResults.get(start + i).name();
                boolean sel = mobResults.get(start + i) == selectedMob;
                g.fill(lx, ry, lx + lw, ry + 16, sel ? 0x3322C55E : 0xFF131824);
                g.text(this.font, (sel ? "§a" : "§f") + (name.length() > 23 ? name.substring(0, 22) + "…" : name), lx + 4, ry + 4, 0xFFFFFFFF, false);
            }
        }

        int rx = px + 178, rw = pw - 186;
        g.fill(rx + rw - 34, py + 47, rx + rw - 19, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▲", rx + rw - 27, py + 49, 0xFFFFFFFF);
        g.fill(rx + rw - 17, py + 47, rx + rw - 2, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▼", rx + rw - 10, py + 49, 0xFFFFFFFF);

        if (itTab && selectedItem != null) {
            g.item(getIcon(selectedItem.mcId(), selectedItem.id(), selectedItem.name()), rx, py + 45);
            g.text(this.font, "§d§l" + selectedItem.name(), rx + 20, py + 49, 0xFFFFFFFF, false);
            g.text(this.font, "§eHow to Obtain / Sources:", rx, py + 65, 0xFFFFFFFF, false);
            List<String> srcList = Arrays.asList(selectedItem.sources());
            List<String> gridList = Arrays.asList(selectedItem.grid());
            boolean hasCraft = gridList.size() == 9;
            int maxSrc = hasCraft ? 3 : 5;
            List<String> wrappedSrc = new ArrayList<>();
            if (srcList.isEmpty()) {
                wrappedSrc.add(hasCraft ? "§7Crafted in Crafting Table" : "§7Special / Event / Auction House");
            } else {
                for (String rawS : srcList) {
                    String rem = "• " + rawS;
                    while (rem.length() > 48) {
                        int sp = rem.lastIndexOf(' ', 48);
                        if (sp < 20) sp = 48;
                        wrappedSrc.add("§f" + rem.substring(0, sp));
                        rem = "  " + rem.substring(sp).trim();
                    }
                    wrappedSrc.add("§f" + rem);
                }
            }
            for (int i = 0; i < maxSrc && detailScroll + i < wrappedSrc.size(); i++) {
                g.text(this.font, wrappedSrc.get(detailScroll + i), rx + 2, py + 76 + i * 10, 0xFFFFFFFF, false);
            }
            if (hasCraft) {
                g.text(this.font, "§bCrafting Table (Click ingredient):", rx, py + 112, 0xFFFFFFFF, false);
                for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
                    int sx = rx + 4 + c * 20, sy = py + 124 + r * 20;
                    g.fill(sx, sy, sx + 18, sy + 18, 0xFF1B2232);
                    String cell = gridList.get(r * 3 + c);
                    if (!cell.isEmpty()) {
                        List<String> cp = Arrays.asList(cell.split(":"));
                        String ingId = cp.get(0), cnt = cp.size() > 1 ? cp.get(1) : "1";
                        g.item(getItemIconBySkyblockId(ingId), sx + 1, sy + 1);
                        if (!"1".equals(cnt)) g.text(this.font, "§f" + cnt, sx + 10, sy + 10, 0xFFFFFFFF, true);
                        if (hit(mouseX, mouseY, sx, sy, 18, 18)) hoverTip = "§b" + WikiCatalog.resolveItemName(ingId) + " §7x" + cnt;
                    }
                }
                g.text(this.font, "§7➡", rx + 72, py + 150, 0xFFFFFFFF, false);
                g.fill(rx + 88, py + 144, rx + 108, py + 164, 0x33FF80DF);
                g.item(getIcon(selectedItem.mcId(), selectedItem.id(), selectedItem.name()), rx + 90, py + 146);
            }
            List<String> usedList = Arrays.asList(selectedItem.usedIn());
            if (!usedList.isEmpty()) {
                int usedTitleY = hasCraft ? py + 190 : py + 132;
                int usedGridY = usedTitleY + 12;
                int maxUsedPage = Math.max(0, (usedList.size() - 1) / 42);
                if (usedPage > maxUsedPage) usedPage = maxUsedPage;
                g.text(this.font, "§aUsed In (" + usedList.size() + " — p." + (usedPage + 1) + "/" + (maxUsedPage + 1) + "):", rx, usedTitleY, 0xFFFFFFFF, false);
                g.fill(rx + rw - 34, usedTitleY - 2, rx + rw - 19, usedTitleY + 9, 0xFF181D2A); g.centeredText(this.font, "§7◀", rx + rw - 27, usedTitleY - 1, 0xFFFFFFFF);
                g.fill(rx + rw - 17, usedTitleY - 2, rx + rw - 2, usedTitleY + 9, 0xFF181D2A); g.centeredText(this.font, "§7▶", rx + rw - 10, usedTitleY - 1, 0xFFFFFFFF);
                for (int i = 0; i < 42 && usedPage * 42 + i < usedList.size(); i++) {
                    String uid = usedList.get(usedPage * 42 + i);
                    int sx = rx + 2 + (i % 14) * 20, sy = usedGridY + (i / 14) * 20;
                    boolean hov = hit(mouseX, mouseY, sx, sy, 18, 18);
                    g.fill(sx, sy, sx + 18, sy + 18, hov ? 0x3322C55E : 0xFF161B26);
                    g.item(getItemIconBySkyblockId(uid), sx + 1, sy + 1);
                    if (hov) hoverTip = "§a→ " + WikiCatalog.resolveItemName(uid);
                }
            }
        } else if (!itTab && selectedMob != null) {
            g.text(this.font, "§a§l" + selectedMob.name(), rx, py + 49, 0xFFFFFFFF, false);
            g.fill(rx + rw - 76, py + 45, rx + rw - 36, py + 60, 0x2622C55E);
            g.centeredText(this.font, "§a+ Track", rx + rw - 56, py + 49, 0xFFFFFFFF);
            List<String> loreList = Arrays.asList(selectedMob.lore());
            for (int i = 0; i < 3 && i < loreList.size(); i++) {
                String l = loreList.get(i);
                if (l.length() > 46) l = l.substring(0, 45) + "…";
                g.text(this.font, "§7" + l, rx + 2, py + 63 + i * 11, 0xFFFFFFFF, false);
            }
            g.text(this.font, "§eDrops (" + selectedMob.drops().size() + " — Click to view item):", rx, py + 101, 0xFFFFFFFF, false);
            for (int i = 0; i < 7 && detailScroll + i < selectedMob.drops().size(); i++) {
                WikiCatalog.MobDrop md = selectedMob.drops().get(detailScroll + i);
                int dy = py + 114 + i * 16;
                g.fill(rx, dy, rx + rw, dy + 14, 0xFF131824);
                g.item(getItemIconBySkyblockId(md.itemId()), rx + 2, dy - 1);
                String dname = WikiCatalog.resolveItemName(md.itemId());
                if (dname.length() > 26) dname = dname.substring(0, 25) + "…";
                String ch = md.chance().isEmpty() ? "" : " §b(" + md.chance() + ")";
                g.text(this.font, "§f" + dname + " §7x" + md.count() + ch, rx + 20, dy + 3, 0xFFFFFFFF, false);
            }
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (hoverTip != null) {
            int tw = this.font.width(hoverTip) + 10;
            int tx = Math.min(this.width - tw - 4, mouseX + 8), ty = Math.max(4, mouseY - 14);
            g.fill(tx, ty, tx + tw, ty + 14, 0xEE090B10);
            g.text(this.font, hoverTip, tx + 5, ty + 3, 0xFFFFFFFF, false);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
