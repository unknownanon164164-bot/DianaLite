package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import java.util.*;

public class WikiScreen extends Screen {
    public static boolean openNextTick = false;
    public static void setQueryAndOpen(String q) {
        lastSearch = q == null ? "" : q.trim();
        selectedItem = null; selectedMob = null; page = 0; detailScroll = 0; openNextTick = true;
    }

    private static String activeTab = "Items", lastSearch = "";
    private static int page = 0, detailScroll = 0;
    private static WikiCatalog.ItemEntry selectedItem = null;
    private static WikiCatalog.MobEntry selectedMob = null;
    private static final Deque<Object> HISTORY = new ArrayDeque<>();
    private static final Map<String, ItemStack> ICON_CACHE = new HashMap<>();

    private EditBox searchBox;
    private List<WikiCatalog.ItemEntry> itemResults = List.of();
    private List<WikiCatalog.MobEntry> mobResults = List.of();

    public WikiScreen() { super(Component.literal("DianaLite Wiki & Recipes")); }

    private static ItemStack getIcon(String mcId) {
        if (mcId == null || mcId.isEmpty()) return new ItemStack(Items.PAPER);
        return ICON_CACHE.computeIfAbsent(mcId, k -> {
            try {
                Identifier id = k.contains(":") ? Identifier.parse(k) : Identifier.withDefaultNamespace(k);
                Item item = BuiltInRegistries.ITEM.getValue(id);
                return (item != null && item != Items.AIR) ? new ItemStack(item) : new ItemStack(Items.PAPER);
            } catch (Exception e) { return new ItemStack(Items.PAPER); }
        });
    }

    private static ItemStack getItemIconBySkyblockId(String sbId) {
        WikiCatalog.ItemEntry ie = WikiCatalog.ITEMS_BY_ID.get(sbId);
        return getIcon(ie != null ? ie.mcId() : "minecraft:paper");
    }

    private AbstractWidget invisibleBtn(int x, int y, int w, int h, Runnable action) {
        return new AbstractWidget(x, y, w, h, Component.empty()) {
            @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float d) {}
            @Override public void onClick(MouseButtonEvent e, boolean dbl) { action.run(); }
            @Override protected void updateWidgetNarration(NarrationElementOutput o) {}
        };
    }
    private void refreshSearch() {
        String q = searchBox != null ? searchBox.getValue() : lastSearch;
        lastSearch = q;
        if ("Items".equals(activeTab)) {
            itemResults = WikiCatalog.searchItems(q);
            selectedItem = itemResults.isEmpty() ? null : itemResults.get(0);
        } else {
            mobResults = WikiCatalog.searchMobs(q);
            selectedMob = mobResults.isEmpty() ? null : mobResults.get(0);
        }
    }

    private void jumpToItem(String itemId) {
        WikiCatalog.ensureLoaded();
        WikiCatalog.ItemEntry target = WikiCatalog.ITEMS_BY_ID.get(itemId);
        if (target == null) return;
        if (selectedItem != null) HISTORY.push(selectedItem);
        else if (selectedMob != null) HISTORY.push(selectedMob);
        activeTab = "Items";
        selectedItem = target;
        detailScroll = 0;
        init();
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        WikiCatalog.ensureLoaded();
        int pw = Math.min(486, this.width - 12), ph = Math.min(284, this.height - 12);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;

        addRenderableWidget(invisibleBtn(px + pw - 50, py + 5, 42, 15, this::onClose));
        addRenderableWidget(invisibleBtn(px + 8, py + 27, 56, 15, () -> { activeTab = "Items"; page = 0; detailScroll = 0; init(); }));
        addRenderableWidget(invisibleBtn(px + 68, py + 27, 56, 15, () -> { activeTab = "Mobs"; page = 0; detailScroll = 0; init(); }));
        if (!HISTORY.isEmpty()) {
            addRenderableWidget(invisibleBtn(px + pw - 58, py + 27, 50, 15, () -> {
                Object prev = HISTORY.pop();
                if (prev instanceof WikiCatalog.ItemEntry ie) { activeTab = "Items"; selectedItem = ie; }
                else if (prev instanceof WikiCatalog.MobEntry me) { activeTab = "Mobs"; selectedMob = me; }
                detailScroll = 0; init();
            }));
        }

        int lx = px + 8, lw = 162;
        this.searchBox = new EditBox(this.font, lx, py + 46, lw, 15, Component.literal("Search"));
        this.searchBox.setValue(lastSearch);
        boolean wasFocused = this.getFocused() == this.searchBox;
        this.searchBox.setResponder(s -> { page = 0; detailScroll = 0; refreshSearch(); this.setFocused(this.searchBox); init(); });
        addRenderableWidget(this.searchBox);
        if (wasFocused) this.setFocused(this.searchBox);
        refreshSearch();

        boolean itTab = "Items".equals(activeTab);
        int perPage = itTab ? 72 : 10;
        int total = itTab ? itemResults.size() : mobResults.size();
        int maxPage = Math.max(0, (total - 1) / perPage);
        if (page > maxPage) page = maxPage;

        addRenderableWidget(invisibleBtn(lx + lw - 34, py + 65, 15, 12, () -> { if (page > 0) { page--; init(); } }));
        addRenderableWidget(invisibleBtn(lx + lw - 17, py + 65, 15, 12, () -> { if (page < maxPage) { page++; init(); } }));

        int start = page * perPage;
        if (itTab) {
            for (int i = 0; i < perPage && start + i < total; i++) {
                final int idx = start + i;
                addRenderableWidget(invisibleBtn(lx + (i % 8) * 20, py + 80 + (i / 8) * 20, 18, 18, () -> { selectedItem = itemResults.get(idx); detailScroll = 0; init(); }));
            }
        } else {
            for (int i = 0; i < perPage && start + i < total; i++) {
                final int idx = start + i;
                addRenderableWidget(invisibleBtn(lx, py + 80 + i * 18, lw, 16, () -> { selectedMob = mobResults.get(idx); detailScroll = 0; init(); }));
            }
        }

        int rx = px + 178, rw = pw - 186;
        addRenderableWidget(invisibleBtn(rx + rw - 34, py + 47, 15, 12, () -> { if (detailScroll > 0) { detailScroll--; init(); } }));
        addRenderableWidget(invisibleBtn(rx + rw - 17, py + 47, 15, 12, () -> { detailScroll++; init(); }));

        if (itTab && selectedItem != null) {
            List<String> gridList = Arrays.asList(selectedItem.grid());
            if (gridList.size() == 9) {
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        String cell = gridList.get(r * 3 + c);
                        if (!cell.isEmpty()) {
                            final String targetId = Arrays.asList(cell.split(":")).get(0);
                            addRenderableWidget(invisibleBtn(rx + 4 + c * 20, py + 124 + r * 20, 18, 18, () -> jumpToItem(targetId)));
                        }
                    }
                }
            }
            List<String> usedList = Arrays.asList(selectedItem.usedIn());
            for (int i = 0; i < 12 && detailScroll * 12 + i < usedList.size(); i++) {
                final String targetId = usedList.get(detailScroll * 12 + i);
                addRenderableWidget(invisibleBtn(rx + 4 + i * 20, py + 206, 18, 18, () -> jumpToItem(targetId)));
            }
        } else if (!itTab && selectedMob != null) {
            final String mName = selectedMob.name();
            addRenderableWidget(invisibleBtn(rx + rw - 76, py + 45, 40, 15, () -> {
                MobTrackConfig.load();
                List<MobTrackConfig.TrackedMob> list = MobTrackConfig.getActiveList();
                boolean exists = false;
                for (MobTrackConfig.TrackedMob tm : list) if (tm.name.equalsIgnoreCase(mName)) exists = true;
                if (!exists) { list.add(new MobTrackConfig.TrackedMob(mName, true, true, true, list.size())); MobTrackConfig.save(); }
                if (this.minecraft != null && this.minecraft.player != null) {
                    this.minecraft.player.sendSystemMessage(Component.literal("§a[DianaLite] Added §f" + mName + " §ato /dltrack!"));
                }
            }));
            for (int i = 0; i < 7 && detailScroll + i < selectedMob.drops().size(); i++) {
                final String targetId = selectedMob.drops().get(detailScroll + i).itemId();
                addRenderableWidget(invisibleBtn(rx, py + 114 + i * 16, rw, 14, () -> jumpToItem(targetId)));
            }
        }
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
        int perPage = itTab ? 72 : 10;
        int total = itTab ? itemResults.size() : mobResults.size();
        int maxPage = Math.max(0, (total - 1) / perPage);
        g.text(this.font, "§7Page §f" + (page + 1) + "/" + (maxPage + 1) + " §8(" + total + ")", lx, py + 67, 0xFFFFFFFF, false);
        g.fill(lx + lw - 34, py + 65, lx + lw - 19, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7◀", lx + lw - 27, py + 67, 0xFFFFFFFF);
        g.fill(lx + lw - 17, py + 65, lx + lw - 2, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7▶", lx + lw - 10, py + 67, 0xFFFFFFFF);

        String hoverTip = null;
        int start = page * perPage;
        if (itTab) {
            for (int i = 0; i < perPage && start + i < total; i++) {
                WikiCatalog.ItemEntry ie = itemResults.get(start + i);
                int sx = lx + (i % 8) * 20, sy = py + 80 + (i / 8) * 20;
                boolean hov = mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18;
                g.fill(sx, sy, sx + 18, sy + 18, ie == selectedItem ? 0x55FF80DF : (hov ? 0x33FFFFFF : 0xFF161B26));
                g.item(getIcon(ie.mcId()), sx + 1, sy + 1);
                if (hov) hoverTip = "§d" + ie.name();
            }
        } else {
            for (int i = 0; i < perPage && start + i < total; i++) {
                int ry = py + 80 + i * 18;
                String name = mobResults.get(start + i).name();
                boolean sel = mobResults.get(start + i) == selectedMob;
                g.fill(lx, ry, lx + lw, ry + 16, sel ? 0x3322C55E : 0xFF131824);
                String shortN = name.length() > 23 ? name.substring(0, 22) + "…" : name;
                g.text(this.font, (sel ? "§a" : "§f") + shortN, lx + 4, ry + 4, 0xFFFFFFFF, false);
            }
        }

        int rx = px + 178, rw = pw - 186;
        g.fill(rx + rw - 34, py + 47, rx + rw - 19, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▲", rx + rw - 27, py + 49, 0xFFFFFFFF);
        g.fill(rx + rw - 17, py + 47, rx + rw - 2, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▼", rx + rw - 10, py + 49, 0xFFFFFFFF);

        if (itTab && selectedItem != null) {
            g.item(getIcon(selectedItem.mcId()), rx, py + 45);
            g.text(this.font, "§d§l" + selectedItem.name(), rx + 20, py + 49, 0xFFFFFFFF, false);
            g.text(this.font, "§eHow to Obtain / Sources:", rx, py + 65, 0xFFFFFFFF, false);
            List<String> srcList = Arrays.asList(selectedItem.sources());
            if (srcList.isEmpty()) {
                g.text(this.font, "§7Crafting Table or Bazaar / AH", rx + 4, py + 76, 0xFFFFFFFF, false);
            } else {
                for (int i = 0; i < 3 && i < srcList.size(); i++) {
                    String src = srcList.get(i);
                    if (src.length() > 46) src = src.substring(0, 45) + "…";
                    g.text(this.font, "§f• " + src, rx + 2, py + 76 + i * 11, 0xFFFFFFFF, false);
                }
            }

            g.text(this.font, "§bCrafting Table (Click ingredient):", rx, py + 112, 0xFFFFFFFF, false);
            List<String> gridList = Arrays.asList(selectedItem.grid());
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    int sx = rx + 4 + c * 20, sy = py + 124 + r * 20;
                    g.fill(sx, sy, sx + 18, sy + 18, 0xFF1B2232);
                    if (gridList.size() == 9) {
                        String cell = gridList.get(r * 3 + c);
                        if (!cell.isEmpty()) {
                            List<String> cp = Arrays.asList(cell.split(":"));
                            String ingId = cp.get(0);
                            String cnt = cp.size() > 1 ? cp.get(1) : "1";
                            g.item(getItemIconBySkyblockId(ingId), sx + 1, sy + 1);
                            if (!"1".equals(cnt)) g.text(this.font, "§f" + cnt, sx + 10, sy + 10, 0xFFFFFFFF, true);
                            if (mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18) {
                                hoverTip = "§b" + WikiCatalog.resolveItemName(ingId) + " §7x" + cnt;
                            }
                        }
                    }
                }
            }
            g.text(this.font, "§7➡", rx + 72, py + 150, 0xFFFFFFFF, false);
            g.fill(rx + 88, py + 144, rx + 108, py + 164, 0x33FF80DF);
            g.item(getIcon(selectedItem.mcId()), rx + 90, py + 146);

            List<String> usedList = Arrays.asList(selectedItem.usedIn());
            g.text(this.font, "§aUsed In (" + usedList.size() + " recipes — Hover/Click):", rx, py + 194, 0xFFFFFFFF, false);
            for (int i = 0; i < 12 && detailScroll * 12 + i < usedList.size(); i++) {
                String uid = usedList.get(detailScroll * 12 + i);
                int sx = rx + 4 + i * 20, sy = py + 206;
                boolean hov = mouseX >= sx && mouseX < sx + 18 && mouseY >= sy && mouseY < sy + 18;
                g.fill(sx, sy, sx + 18, sy + 18, hov ? 0x3322C55E : 0xFF161B26);
                g.item(getItemIconBySkyblockId(uid), sx + 1, sy + 1);
                if (hov) hoverTip = "§a→ " + WikiCatalog.resolveItemName(uid);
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
            int tx = Math.min(this.width - tw - 4, mouseX + 8);
            int ty = Math.max(4, mouseY - 14);
            g.fill(tx, ty, tx + tw, ty + 14, 0xEE090B10);
            g.text(this.font, hoverTip, tx + 5, ty + 3, 0xFFFFFFFF, false);
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy > 0 && page > 0) { page--; init(); return true; }
        if (sy < 0) { page++; init(); return true; }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
