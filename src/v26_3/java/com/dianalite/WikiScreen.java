package com.dianalite;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

public class WikiScreen extends Screen {
    public static boolean openNextTick = false;
    public static void setQueryAndOpen(String q) { lastSearch = q == null ? "" : q.trim(); selectedItem = null; selectedMob = null; listScroll = 0; detailScroll = 0; openNextTick = true; }
    private static String activeTab = "Items";
    private static String lastSearch = "";
    private static int listScroll = 0, detailScroll = 0;
    private static WikiCatalog.ItemEntry selectedItem = null;
    private static WikiCatalog.MobEntry selectedMob = null;
    private static final Deque<Object> HISTORY = new ArrayDeque<>();

    private EditBox searchBox;
    private List<WikiCatalog.ItemEntry> itemResults = List.of();
    private List<WikiCatalog.MobEntry> mobResults = List.of();

    public WikiScreen() { super(Component.literal("DianaLite Wiki & Recipes")); }

    private Button invisibleBtn(int x, int y, int w, int h, Runnable action) {
        return Button.builder(Component.empty(), b -> action.run()).bounds(x, y, w, h)
                .createNarration(s -> Component.empty()).build();
    }

    private void refreshSearch() {
        String q = searchBox != null ? searchBox.getValue() : lastSearch;
        lastSearch = q;
        if ("Items".equals(activeTab)) {
            itemResults = WikiCatalog.searchItems(q);
            if (selectedItem == null && !itemResults.isEmpty()) selectedItem = itemResults.get(0);
        } else {
            mobResults = WikiCatalog.searchMobs(q);
            if (selectedMob == null && !mobResults.isEmpty()) selectedMob = mobResults.get(0);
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
        int pw = Math.min(480, this.width - 14), ph = Math.min(280, this.height - 14);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;

        addRenderableWidget(invisibleBtn(px + pw - 50, py + 5, 42, 15, this::onClose));
        addRenderableWidget(invisibleBtn(px + 8, py + 27, 56, 15, () -> { activeTab = "Items"; listScroll = 0; detailScroll = 0; init(); }));
        addRenderableWidget(invisibleBtn(px + 68, py + 27, 56, 15, () -> { activeTab = "Mobs"; listScroll = 0; detailScroll = 0; init(); }));
        if (!HISTORY.isEmpty()) {
            addRenderableWidget(invisibleBtn(px + pw - 58, py + 27, 50, 15, () -> {
                Object prev = HISTORY.pop();
                if (prev instanceof WikiCatalog.ItemEntry ie) { activeTab = "Items"; selectedItem = ie; }
                else if (prev instanceof WikiCatalog.MobEntry me) { activeTab = "Mobs"; selectedMob = me; }
                detailScroll = 0; init();
            }));
        }

        int lx = px + 8, lw = 158;
        this.searchBox = new EditBox(this.font, lx, py + 46, lw, 15, Component.literal("Search"));
        this.searchBox.setValue(lastSearch);
        this.searchBox.setResponder(s -> { listScroll = 0; refreshSearch(); init(); });
        addRenderableWidget(this.searchBox);
        refreshSearch();

        int rows = Math.max(4, (ph - 84) / 18);
        int total = "Items".equals(activeTab) ? itemResults.size() : mobResults.size();
        addRenderableWidget(invisibleBtn(lx + lw - 34, py + 65, 15, 12, () -> { if (listScroll > 0) { listScroll--; init(); } }));
        addRenderableWidget(invisibleBtn(lx + lw - 17, py + 65, 15, 12, () -> { if (listScroll + rows < total) { listScroll++; init(); } }));
        for (int i = 0; i < rows && listScroll + i < total; i++) {
            final int idx = listScroll + i;
            int ry = py + 80 + i * 18;
            addRenderableWidget(invisibleBtn(lx, ry, lw, 16, () -> {
                if ("Items".equals(activeTab)) selectedItem = itemResults.get(idx);
                else selectedMob = mobResults.get(idx);
                detailScroll = 0; init();
            }));
        }
        int rx = px + 174, rw = pw - 182;
        addRenderableWidget(invisibleBtn(rx + rw - 34, py + 47, 15, 12, () -> { if (detailScroll > 0) { detailScroll--; init(); } }));
        addRenderableWidget(invisibleBtn(rx + rw - 17, py + 47, 15, 12, () -> { detailScroll++; init(); }));

        if ("Items".equals(activeTab) && selectedItem != null) {
            if (selectedItem.grid().length == 9) {
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        String cell = selectedItem.grid()[r * 3 + c];
                        if (!cell.isEmpty()) {
                            final String targetId = cell.split(":")[0];
                            addRenderableWidget(invisibleBtn(rx + c * 96, py + 126 + r * 16, 94, 14, () -> jumpToItem(targetId)));
                        }
                    }
                }
            }
            for (int i = 0; i < 4 && detailScroll + i < selectedItem.usedIn().length; i++) {
                final String targetId = selectedItem.usedIn()[detailScroll + i];
                addRenderableWidget(invisibleBtn(rx, py + 190 + i * 16, rw, 14, () -> jumpToItem(targetId)));
            }
        } else if ("Mobs".equals(activeTab) && selectedMob != null) {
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
        int pw = Math.min(480, this.width - 14), ph = Math.min(280, this.height - 14);
        int px = (this.width - pw) / 2, py = (this.height - ph) / 2;
        g.fill(px, py, px + pw, py + ph, 0xF00D1017);
        g.fill(px, py + 23, px + pw, py + 24, 0x22FFFFFF);
        g.text(this.font, "§d§lDianaLite SkyBlock Wiki & Recipes §8(/dlcraft)", px + 10, py + 8, 0xFFFFFFFF, true);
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

        int lx = px + 8, lw = 158;
        int total = itTab ? itemResults.size() : mobResults.size();
        g.text(this.font, "§7Results: §f" + total, lx, py + 67, 0xFFFFFFFF, false);
        g.fill(lx + lw - 34, py + 65, lx + lw - 19, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7▲", lx + lw - 27, py + 67, 0xFFFFFFFF);
        g.fill(lx + lw - 17, py + 65, lx + lw - 2, py + 77, 0xFF181D2A); g.centeredText(this.font, "§7▼", lx + lw - 10, py + 67, 0xFFFFFFFF);

        int rows = Math.max(4, (ph - 84) / 18);
        for (int i = 0; i < rows && listScroll + i < total; i++) {
            int ry = py + 80 + i * 18;
            String name = itTab ? itemResults.get(listScroll + i).name() : mobResults.get(listScroll + i).name();
            boolean sel = itTab ? (itemResults.get(listScroll + i) == selectedItem) : (mobResults.get(listScroll + i) == selectedMob);
            g.fill(lx, ry, lx + lw, ry + 16, sel ? 0x33FF80DF : 0xFF131824);
            String shortN = name.length() > 23 ? name.substring(0, 22) + "…" : name;
            g.text(this.font, (sel ? "§d" : "§f") + shortN, lx + 4, ry + 4, 0xFFFFFFFF, false);
        }

        int rx = px + 174, rw = pw - 182;
        g.fill(rx + rw - 34, py + 47, rx + rw - 19, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▲", rx + rw - 27, py + 49, 0xFFFFFFFF);
        g.fill(rx + rw - 17, py + 47, rx + rw - 2, py + 59, 0xFF181D2A); g.centeredText(this.font, "§7▼", rx + rw - 10, py + 49, 0xFFFFFFFF);
        if (itTab && selectedItem != null) {
            g.text(this.font, "§d§l" + selectedItem.name(), rx, py + 49, 0xFFFFFFFF, false);
            g.text(this.font, "§eHow to Obtain / Sources:", rx, py + 62, 0xFFFFFFFF, false);
            int sy = py + 73;
            if (selectedItem.sources().length == 0) {
                g.text(this.font, "§7Check Crafting Grid or Bazaar / AH", rx + 4, sy, 0xFFFFFFFF, false);
            } else {
                for (int i = 0; i < 3 && i < selectedItem.sources().length; i++) {
                    String src = selectedItem.sources()[i];
                    if (src.length() > 46) src = src.substring(0, 45) + "…";
                    g.text(this.font, "§f• " + src, rx + 2, sy + i * 11, 0xFFFFFFFF, false);
                }
            }
            g.text(this.font, "§bCrafting Recipe (Click slot):", rx, py + 114, 0xFFFFFFFF, false);
            if (selectedItem.grid().length == 9) {
                for (int r = 0; r < 3; r++) {
                    for (int c = 0; c < 3; c++) {
                        String cell = selectedItem.grid()[r * 3 + c];
                        int sx = rx + c * 96, cy = py + 126 + r * 16;
                        g.fill(sx, cy, sx + 94, cy + 14, cell.isEmpty() ? 0xFF111520 : 0xFF192234);
                        if (!cell.isEmpty()) {
                            String[] cp = cell.split(":");
                            String iname = WikiCatalog.resolveItemName(cp[0]);
                            if (iname.length() > 11) iname = iname.substring(0, 10) + "…";
                            g.text(this.font, "§f" + iname + " §7x" + (cp.length > 1 ? cp[1] : "1"), sx + 3, cy + 3, 0xFFFFFFFF, false);
                        }
                    }
                }
            } else {
                g.text(this.font, "§7No 3x3 crafting grid recipe.", rx + 4, py + 130, 0xFFFFFFFF, false);
            }
            g.text(this.font, "§aUsed In (" + selectedItem.usedIn().length + " recipes):", rx, py + 178, 0xFFFFFFFF, false);
            for (int i = 0; i < 4 && detailScroll + i < selectedItem.usedIn().length; i++) {
                int uy = py + 190 + i * 16;
                g.fill(rx, uy, rx + rw, uy + 14, 0xFF131824);
                String uname = WikiCatalog.resolveItemName(selectedItem.usedIn()[detailScroll + i]);
                if (uname.length() > 42) uname = uname.substring(0, 41) + "…";
                g.text(this.font, "§f→ " + uname, rx + 4, uy + 3, 0xFFFFFFFF, false);
            }
        } else if (!itTab && selectedMob != null) {
            g.text(this.font, "§a§l" + selectedMob.name(), rx, py + 49, 0xFFFFFFFF, false);
            g.fill(rx + rw - 76, py + 45, rx + rw - 36, py + 60, 0x2622C55E);
            g.centeredText(this.font, "§a+ Track", rx + rw - 56, py + 49, 0xFFFFFFFF);
            for (int i = 0; i < 3 && i < selectedMob.lore().length; i++) {
                String l = selectedMob.lore()[i];
                if (l.length() > 46) l = l.substring(0, 45) + "…";
                g.text(this.font, "§7" + l, rx + 2, py + 63 + i * 11, 0xFFFFFFFF, false);
            }
            g.text(this.font, "§eDrops (" + selectedMob.drops().size() + " — Click to view item):", rx, py + 101, 0xFFFFFFFF, false);
            for (int i = 0; i < 7 && detailScroll + i < selectedMob.drops().size(); i++) {
                WikiCatalog.MobDrop md = selectedMob.drops().get(detailScroll + i);
                int dy = py + 114 + i * 16;
                g.fill(rx, dy, rx + rw, dy + 14, 0xFF131824);
                String dname = WikiCatalog.resolveItemName(md.itemId());
                if (dname.length() > 28) dname = dname.substring(0, 27) + "…";
                String ch = md.chance().isEmpty() ? "" : " §b(" + md.chance() + ")";
                g.text(this.font, "§f• " + dname + " §7x" + md.count() + ch, rx + 4, dy + 3, 0xFFFFFFFF, false);
            }
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
