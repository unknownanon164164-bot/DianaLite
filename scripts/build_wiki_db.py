import subprocess, zipfile, io, json, re

data = subprocess.check_output(["gh", "api", "repos/NotEnoughUpdates/NotEnoughUpdates-REPO/zipball/master"])
zf = zipfile.ZipFile(io.BytesIO(data))
raw_items = {}
for name in zf.namelist():
    if "/items/" in name and name.endswith(".json"):
        try:
            obj = json.loads(zf.read(name).decode("utf-8", "ignore"))
            iid = obj.get("internalname", "").strip()
            disp = re.sub(r"§.", "", obj.get("displayname", "")).strip()
            if iid and disp: raw_items[iid] = obj
        except Exception: pass

LEGACY_MAP = {
    "minecraft:skull:3": "minecraft:player_head", "minecraft:skull:0": "minecraft:skeleton_skull",
    "minecraft:skull:1": "minecraft:wither_skeleton_skull", "minecraft:skull:2": "minecraft:zombie_head",
    "minecraft:skull:4": "minecraft:creeper_head", "minecraft:skull:5": "minecraft:dragon_head",
    "minecraft:reeds": "minecraft:sugar_cane", "minecraft:waterlily": "minecraft:lily_pad",
    "minecraft:firework_charge": "minecraft:firework_star", "minecraft:fireworks": "minecraft:firework_rocket",
    "minecraft:speckled_melon": "minecraft:glistering_melon_slice", "minecraft:melon": "minecraft:melon_slice",
    "minecraft:melon_block": "minecraft:melon", "minecraft:lit_pumpkin": "minecraft:jack_o_lantern",
    "minecraft:red_flower": "minecraft:poppy", "minecraft:yellow_flower": "minecraft:dandelion",
    "minecraft:tallgrass": "minecraft:short_grass", "minecraft:double_plant": "minecraft:sunflower",
    "minecraft:web": "minecraft:cobweb", "minecraft:deadbush": "minecraft:dead_bush",
    "minecraft:banner": "minecraft:white_banner", "minecraft:noteblock": "minecraft:note_block",
    "minecraft:mob_spawner": "minecraft:spawner", "minecraft:nether_brick_item": "minecraft:nether_brick",
    "minecraft:brick_block": "minecraft:bricks", "minecraft:fence_gate": "minecraft:oak_fence_gate",
    "minecraft:golden_rail": "minecraft:powered_rail", "minecraft:grass": "minecraft:grass_block",
    "minecraft:leaves2": "minecraft:acacia_leaves", "minecraft:leaves2:1": "minecraft:dark_oak_leaves",
    "minecraft:log2": "minecraft:acacia_log", "minecraft:log2:1": "minecraft:dark_oak_log",
    "minecraft:monster_egg": "minecraft:infested_stone", "minecraft:netherbrick": "minecraft:nether_bricks",
    "minecraft:quartz_ore": "minecraft:nether_quartz_ore", "minecraft:slime": "minecraft:slime_block",
    "minecraft:snow_layer": "minecraft:snow", "minecraft:stone_slab2": "minecraft:red_sandstone_slab",
    "minecraft:stonebrick": "minecraft:stone_bricks", "minecraft:wooden_button": "minecraft:oak_button",
    "minecraft:wooden_pressure_plate": "minecraft:oak_pressure_plate",
    "minecraft:stained_glass_pane": "minecraft:magenta_stained_glass_pane", "minecraft:stained_glass": "minecraft:magenta_stained_glass",
    "minecraft:stained_hardened_clay": "minecraft:terracotta", "minecraft:hardened_clay": "minecraft:terracotta",
    "minecraft:wool": "minecraft:white_wool", "minecraft:carpet": "minecraft:white_carpet",
    "minecraft:log": "minecraft:oak_log", "minecraft:planks": "minecraft:oak_planks",
    "minecraft:leaves": "minecraft:oak_leaves", "minecraft:sapling": "minecraft:oak_sapling",
    "minecraft:wooden_slab": "minecraft:oak_slab", "minecraft:stone_slab": "minecraft:smooth_stone_slab",
    "minecraft:fence": "minecraft:oak_fence", "minecraft:wooden_door": "minecraft:oak_door",
    "minecraft:trapdoor": "minecraft:oak_trapdoor", "minecraft:boat": "minecraft:oak_boat",
    "minecraft:bed": "minecraft:red_bed", "minecraft:sign": "minecraft:oak_sign",
    "minecraft:spawn_egg": "minecraft:prismarine_shard",
    "minecraft:fish": "minecraft:cod", "minecraft:fish:0": "minecraft:cod", "minecraft:fish:1": "minecraft:salmon",
    "minecraft:fish:2": "minecraft:tropical_fish", "minecraft:fish:3": "minecraft:pufferfish",
    "minecraft:cooked_fish": "minecraft:cooked_cod", "minecraft:cooked_fish:0": "minecraft:cooked_cod", "minecraft:cooked_fish:1": "minecraft:cooked_salmon",
    "minecraft:record_13": "minecraft:music_disc_13", "minecraft:record_cat": "minecraft:music_disc_cat",
    "minecraft:record_blocks": "minecraft:music_disc_blocks", "minecraft:record_chirp": "minecraft:music_disc_chirp",
    "minecraft:record_far": "minecraft:music_disc_far", "minecraft:record_mall": "minecraft:music_disc_mall",
    "minecraft:record_mellohi": "minecraft:music_disc_mellohi", "minecraft:record_stal": "minecraft:music_disc_stal",
    "minecraft:record_strad": "minecraft:music_disc_strad", "minecraft:record_ward": "minecraft:music_disc_ward",
    "minecraft:record_11": "minecraft:music_disc_11", "minecraft:record_wait": "minecraft:music_disc_wait",
    "minecraft:gold_sword": "minecraft:golden_sword", "minecraft:gold_axe": "minecraft:golden_axe",
    "minecraft:gold_pickaxe": "minecraft:golden_pickaxe", "minecraft:gold_shovel": "minecraft:golden_shovel",
    "minecraft:gold_hoe": "minecraft:golden_hoe", "minecraft:gold_helmet": "minecraft:golden_helmet",
    "minecraft:gold_chestplate": "minecraft:golden_chestplate", "minecraft:gold_leggings": "minecraft:golden_leggings",
    "minecraft:gold_boots": "minecraft:golden_boots", "minecraft:wood_sword": "minecraft:wooden_sword",
    "minecraft:wood_axe": "minecraft:wooden_axe", "minecraft:wood_pickaxe": "minecraft:wooden_pickaxe",
    "minecraft:wood_shovel": "minecraft:wooden_shovel", "minecraft:wood_hoe": "minecraft:wooden_hoe",
    "minecraft:dye:0": "minecraft:ink_sac", "minecraft:dye:1": "minecraft:red_dye", "minecraft:dye:2": "minecraft:green_dye",
    "minecraft:dye:3": "minecraft:cocoa_beans", "minecraft:dye:4": "minecraft:lapis_lazuli", "minecraft:dye:5": "minecraft:purple_dye",
    "minecraft:dye:6": "minecraft:cyan_dye", "minecraft:dye:8": "minecraft:gray_dye", "minecraft:dye:9": "minecraft:pink_dye",
    "minecraft:dye:10": "minecraft:lime_dye", "minecraft:dye:11": "minecraft:yellow_dye", "minecraft:dye:12": "minecraft:light_blue_dye",
    "minecraft:dye:13": "minecraft:magenta_dye", "minecraft:dye:14": "minecraft:orange_dye", "minecraft:dye:15": "minecraft:bone_meal"
}
COLORS_16 = ["white","orange","magenta","light_blue","yellow","lime","pink","gray","light_gray","cyan","purple","blue","brown","green","red","black"]
BANNER_16 = ["black","red","green","brown","blue","purple","cyan","light_gray","gray","pink","lime","yellow","light_blue","magenta","orange","white"]

def map_mc_id(obj):
    raw = str(obj.get("itemid", "minecraft:paper")).strip().lower()
    dmg = int(obj.get("damage", 0) or 0)
    c16 = COLORS_16[dmg] if 0 <= dmg < 16 else "white"
    b16 = BANNER_16[dmg] if 0 <= dmg < 16 else "white"
    if raw == "minecraft:wool": base = f"minecraft:{c16}_wool"
    elif raw == "minecraft:carpet": base = f"minecraft:{c16}_carpet"
    elif raw == "minecraft:stained_glass": base = f"minecraft:{c16}_stained_glass"
    elif raw == "minecraft:stained_glass_pane": base = f"minecraft:{c16}_stained_glass_pane"
    elif raw in ("minecraft:stained_hardened_clay", "minecraft:hardened_clay"): base = f"minecraft:{c16}_terracotta"
    elif raw == "minecraft:banner": base = f"minecraft:{b16}_banner"
    elif raw == "minecraft:concrete": base = f"minecraft:{c16}_concrete"
    elif raw == "minecraft:concrete_powder": base = f"minecraft:{c16}_concrete_powder"
    else: base = LEGACY_MAP.get(f"{raw}:{dmg}", LEGACY_MAP.get(raw, "minecraft:player_head" if raw == "minecraft:skull" else ("minecraft:purple_dye" if raw == "minecraft:dye" else raw)))
    nbt = str(obj.get("nbttag", ""))
    if base == "minecraft:player_head":
        m = re.search(r'Value:"([A-Za-z0-9+/=]+)"', nbt)
        if m: return base + "|" + m.group(1)
    elif base.startswith("minecraft:leather_"):
        m = re.search(r'color:(\d+)', nbt)
        if m: return base + "#" + m.group(1)
    if base == "minecraft:paper":
        dn = strip_c(obj.get("displayname", "")).lower()
        if "vinyl" in dn: return "minecraft:music_disc_cat"
        if "travel scroll" in dn or "map" in dn: return "minecraft:filled_map"
        if "power scroll" in dn or "scroll" in dn: return "minecraft:globe_banner_pattern"
        if "abiphone" in dn: return "minecraft:recovery_compass"
        if "trap" in dn or "key" in dn or "pass" in dn: return "minecraft:trial_key"
        if "booster" in dn or "exp" in dn or "wisdom" in dn: return "minecraft:experience_bottle"
        if "bait" in dn: return "minecraft:cod"
        if "pet" in dn or "skin" in dn or "tag" in dn or "ticket" in dn: return "minecraft:name_tag"
        if "book" in dn or "guide" in dn or "codex" in dn or "manual" in dn or "recipe" in dn: return "minecraft:writable_book"
        if "voucher" in dn or "note" in dn or "coupon" in dn or "certificate" in dn or "contract" in dn or "permit" in dn or "license" in dn: return "minecraft:map"
        if any(k in dn for k in ("belt", "cloak", "necklace", "bracelet", "gloves", "gauntlet")): return "minecraft:leather_chestplate"
        if any(k in dn for k in ("talisman", "ring", "artifact", "relic")): return "minecraft:nether_star"
        if any(k in dn for k in ("crystal", "shard", "prism", "fragment", "gem", "stone")): return "minecraft:amethyst_shard"
        if any(k in dn for k in ("essence", "powder", "dust", "soul", "spark")): return "minecraft:blaze_powder"
        if any(k in dn for k in ("trophy", "medal", "badge", "crown", "emblem", "prize")): return "minecraft:gold_ingot"
    im = re.search(r'ItemModel:"(hypixel_skyblock:[^"]+)"', nbt)
    if im and "^" not in base:
        base = base + "^" + im.group(1)
    return base

def strip_c(s): return re.sub(r"§.", "", str(s)).replace("\t", " ").replace("\n", " ").strip()

def item_label(iid):
    if iid in raw_items:
        d = re.sub(r"^\[Lv\d+\]\s*", "", strip_c(raw_items[iid].get("displayname", iid))).strip()
        if d == "Enchanted Book" and raw_items[iid].get("lore"):
            for rl in raw_items[iid]["lore"][:4]:
                fl = strip_c(rl)
                if fl and not fl.startswith(("Combinable", "Requires", "Applies", "Use this")): d = fl + " Book"; break
        return d if d else iid
    return iid.replace("_", " ").title()

def norm_mob_key(raw_name):
    t = re.sub(r"^\[Lv\d+\]\s*", "", strip_c(raw_name)).strip()
    t = re.sub(r"\((Sea Creature|Bestiary|Boss|Miniboss)\)$", "", t, flags=re.I).strip()
    return re.sub(r"\s+", " ", re.sub(r"[^A-Za-z0-9 '\-]", " ", t)).strip()

def clean_mob_name(iid): return norm_mob_key(item_label(iid))

def parse_slot(val):
    if not val or ":" not in str(val): return None
    p = str(val).split(":")
    try: cnt = int(float(p[1]))
    except Exception: cnt = 1
    return (p[0].strip(), cnt) if p[0].strip() else None

is_mob = {iid: iid.endswith(("_MONSTER", "_MINIBOSS", "_BOSS", "_SC")) for iid in raw_items}
mob_by_lower = {clean_mob_name(i).lower(): clean_mob_name(i) for i in raw_items if is_mob[i] and len(clean_mob_name(i)) >= 3 and "_" not in clean_mob_name(i)}
craft_grids, used_in, item_sources, mob_drops, mob_lore = {}, {}, {}, {}, {}

def add_src(iid, t):
    if t and t not in item_sources.setdefault(iid, []) and len(item_sources[iid]) < 12: item_sources[iid].append(t)

def add_drop(ml, did, cnt, ch):
    if ml and did and not any(x[0] == did and x[1] == cnt for x in mob_drops.setdefault(ml, [])): mob_drops[ml].append((did, cnt, ch))

for iid, obj in raw_items.items():
    req = strip_c(obj.get("crafttext", ""))
    if req: add_src(iid, req)
    if is_mob[iid]:
        mn = clean_mob_name(iid)
        lores = [strip_c(l) for l in obj.get("lore", [])[:5] if strip_c(l)]
        if len(mn) >= 3 and "_" not in mn and lores: mob_lore.setdefault(mn.lower(), lores)
    rec = obj.get("recipe")
    if isinstance(rec, dict) and rec:
        grid = [f"{ps[0]}:{ps[1]}" if (ps := parse_slot(rec.get(s, ""))) else "" for s in ["A1","A2","A3","B1","B2","B3","C1","C2","C3"]]
        for g in grid:
            if g: used_in.setdefault(g.split(":")[0], set()).add(iid)
        if any(grid): craft_grids[iid] = ",".join(grid)
    for r in obj.get("recipes", []):
        if not isinstance(r, dict): continue
        rt = str(r.get("type", "")).lower()
        if rt == "drops":
            if is_mob[iid]:
                mn = clean_mob_name(iid)
                for d in r.get("drops", []):
                    if isinstance(d, dict) and (ps := parse_slot(d.get("id", ""))):
                        ch = strip_c(d.get("chance", "")); add_drop(mn.lower(), ps[0], ps[1], ch); add_src(ps[0], f"Drop: {mn}" + (f" ({ch})" if ch else ""))
            else:
                sm = norm_mob_key(r.get("name", r.get("mob", "")))
                ch = strip_c(r.get("chance", ""))
                if sm: add_src(iid, f"Drop: {sm}" + (f" ({ch})" if ch else "")); add_drop(sm.lower(), iid, 1, ch); mob_by_lower.setdefault(sm.lower(), sm)
        elif rt in ("crafting", "") and "A1" in r and iid not in craft_grids:
            grid = [f"{ps[0]}:{ps[1]}" if (ps := parse_slot(r.get(s, ""))) else "" for s in ["A1","A2","A3","B1","B2","B3","C1","C2","C3"]]
            for g in grid:
                if g: used_in.setdefault(g.split(":")[0], set()).add(iid)
            if any(grid): craft_grids[iid] = ",".join(grid)
        elif rt in ("npc_shop", "trade"): add_src(iid, f"NPC ({strip_c(r.get('npc', 'NPC'))}): " + ", ".join(strip_c(x) for x in r.get("cost", [])))
        elif rt == "forge":
            ins = [f"{item_label(p[0])} x{p[1]}" for x in r.get("inputs", []) if (p := parse_slot(x))]
            for x in r.get("inputs", []):
                if (p := parse_slot(x)): used_in.setdefault(p[0], set()).add(iid)
            add_src(iid, f"Forge ({r.get('duration', '')}s): " + ", ".join(ins))
        elif rt == "katgrade":
            ins = [f"{item_label(p[0])} x{p[1]}" for x in r.get("items", []) if (p := parse_slot(x))]
            add_src(iid, f"Kat: {r.get('coins', 0):,} coins" + (" + " + ", ".join(ins) if ins else ""))
    if not is_mob[iid]:
        for raw_l in obj.get("lore", []):
            cl = strip_c(raw_l)
            if any(k in cl for k in ("Obtained", "Dropped by", "dropped from", "Syphon", "Fusion", "Hunting", "Sold by", "Reward from", "Found in")):
                add_src(iid, cl)
                dm = re.search(r"(?:Dropped by|dropped from)\s+(?:\[Lv\d+\]\s*)?([A-Za-z][A-Za-z0-9 '\-]{2,32})", cl)
                if dm:
                    mname = norm_mob_key(re.sub(r"\s+(?:in|on|at|with|during|while|from|for)$", "", dm.group(1).strip()))
                    if len(mname) >= 3: add_drop(mname.lower(), iid, 1, ""); mob_by_lower.setdefault(mname.lower(), mname)

import urllib.request, urllib.parse
item_by_lower = {item_label(i).lower(): i for i in raw_items if not is_mob[i]}
def fetch_official_wiki_drops():
    titles = set()
    for cat in ("Category:Mobs", "Category:Sea_Creatures", "Category:Bosses", "Category:Minibosses", "Category:Slayer_Bosses"):
        cm = ""
        while True:
            u = f"https://minecraft.wiki{cat}&cmlimit=500&format=json" + (f"&cmcontinue={urllib.parse.quote(cm)}" if cm else "")
            try:
                req = urllib.request.Request(u, headers={"User-Agent": "DianaLiteWikiBuilder/1.0"})
                js = json.loads(subprocess.check_output(["curl", "-s", "-A", "Mozilla/5.0", u], timeout=20).decode())
                for m in js.get("query", {}).get("categorymembers", []):
                    if m.get("ns") == 0 and not m["title"].startswith(("Category:", "Template:")): titles.add(m["title"])
                cm = js.get("continue", {}).get("cmcontinue", "")
                if not cm: break
            except Exception: break
    tlist = sorted(titles)
    print(f"Fetching official wiki drop tables for {len(tlist)} mobs...")
    for idx in range(0, len(tlist), 50):
        batch = "|".join(tlist[idx:idx+50])
        u = f"https://minecraft.wiki{urllib.parse.quote(batch)}&format=json"
        try:
            req = urllib.request.Request(u, headers={"User-Agent": "DianaLiteWikiBuilder/1.0"})
            pages = json.loads(subprocess.check_output(["curl", "-s", "-A", "Mozilla/5.0", u], timeout=25).decode()).get("query", {}).get("pages", {})
            for pg in pages.values():
                mn = norm_mob_key(pg.get("title", ""))
                txt = pg.get("revisions", [{}])[0].get("slots", {}).get("main", {}).get("*", "")
                if not mn or "{{Drops" not in txt: continue
                mob_by_lower.setdefault(mn.lower(), mn)
                for row in re.findall(r"\{\{Drops Table/Row\|([^}]+)\}\}", txt):
                    cols = [c.strip() for c in row.split("|")]
                    if not cols: continue
                    iname = re.sub(r"\[\[([^|\]]+)(?:\|[^\]]+)?\]\]", r"\1", cols[0]).strip()
                    did = item_by_lower.get(iname.lower())
                    if not did: continue
                    cnt_m = re.search(r"(\d+)", cols[1]) if len(cols) > 1 else None
                    cnt = int(cnt_m.group(1)) if cnt_m else 1
                    ch = re.sub(r"<[^>]+>|\{\{[^}]+\}\}", "", cols[2]).strip() if len(cols) > 2 else ""
                    add_drop(mn.lower(), did, cnt, ch)
                    add_src(did, f"Drop: {mn}" + (f" ({ch})" if ch else ""))
        except Exception: pass
fetch_official_wiki_drops()

lines = [f"ITEM\t{iid}\t{item_label(iid)}\t{map_mc_id(obj)}\t{';;'.join(item_sources.get(iid, []))}\t{craft_grids.get(iid, '')}\t{','.join(sorted(used_in.get(iid, set()), key=lambda x: item_label(x).lower())[:36])}"
         for iid, obj in sorted(raw_items.items(), key=lambda kv: item_label(kv[0]).lower()) if not is_mob[iid] and not iid.endswith(("_NPC", "_BESTIARY", "_MAYOR", "_RECIPE")) and "_" not in item_label(iid) and '"' not in item_label(iid) and "(Sea Creature)" not in item_label(iid) and "(Bestiary)" not in item_label(iid)]
for ml, mn in sorted(mob_by_lower.items(), key=lambda kv: kv[1].lower()):
    if not re.search(r"\d+$", mn): lines.append(f"MOB\t{ml}\t{mn}\t{';;'.join(f'{d}:{c}|{ch}' for d, c, ch in mob_drops.get(ml, [])[:35])}\t{' | '.join(mob_lore.get(ml, []))}")
open("/home/stroke/DianaLite/src/main/resources/assets/dianalite/wiki_db.tsv", "w", encoding="utf-8").write("\n".join(lines) + "\n")
print("Rebuilt wiki_db.tsv:", len(lines), "records!")
