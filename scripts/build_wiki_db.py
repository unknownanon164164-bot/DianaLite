import subprocess, json, re, zipfile, glob

def gh_json(name):
    raw = subprocess.check_output(["gh", "api", "-H", "Accept: application/vnd.github.raw+json", f"repos/SkyblockAPI/Repo/contents/cloudflare/1_21_5/{name}"])
    return json.loads(raw.decode("utf-8"))

items_list = gh_json("items.min.json")
recipes_list = gh_json("recipes.min.json")
mobs_dict = gh_json("mobs.min.json")
pets_dict = gh_json("pets.min.json")
overlays_list = gh_json("id_overlays.min.json")

def strip_c(s): return re.sub(r"§.", "", str(s)).replace("\t", " ").replace("\n", " ").strip()

def extract_tex(comp):
    prof = comp.get("minecraft:profile")
    if isinstance(prof, dict):
        for p in prof.get("properties", []):
            if p.get("name") == "textures" and p.get("value"): return p["value"]
    return None

def build_spec(entry):
    mc_id = entry.get("id", "minecraft:paper")
    comp = entry.get("components") or {}
    tex = extract_tex(comp)
    dye = comp.get("minecraft:dyed_color")
    im = comp.get("minecraft:item_model")
    spec = mc_id
    if tex: spec += "|" + tex
    elif isinstance(dye, int): spec += "#" + str(dye)
    if isinstance(im, str) and im: spec += "^" + im
    return spec

items_by_id = {}
for it in items_list:
    comp = it.get("components") or {}
    cd = comp.get("minecraft:custom_data") or {}
    sb_id = str(cd.get("id", "")).strip()
    if not sb_id: continue
    cn = comp.get("minecraft:custom_name")
    raw_name = cn.get("text", sb_id) if isinstance(cn, dict) else str(cn or sb_id)
    disp = re.sub(r"^\[Lv\d+\]\s*", "", strip_c(raw_name)).strip() or sb_id
    lores = [strip_c(x.get("text", x) if isinstance(x, dict) else x) for x in comp.get("minecraft:lore", [])]
    if disp == "Enchanted Book":
        for l in lores[:4]:
            if l and not l.startswith(("Combinable", "Requires", "Applies", "Use this")):
                disp = l + " Book"; break
    items_by_id[sb_id] = {"id": sb_id, "name": disp, "spec": build_spec(it), "lore": [l for l in lores if l]}
craft_grids, used_in, sources = {}, {}, {}
def add_src(iid, s):
    if iid and s and s not in sources.setdefault(iid, []) and len(sources[iid]) < 14: sources[iid].append(s)
def lbl(iid): return items_by_id[iid]["name"] if iid in items_by_id else iid.replace("_", " ").title()

for r in recipes_list:
    rt = r.get("type", "")
    res = r.get("result") or {}
    rid = res.get("id", "")
    if not rid: continue
    if rt == "crafting" and "pattern" in r and "keys" in r:
        keys = r["keys"]
        grid = []
        for idx in r["pattern"][:9]:
            if isinstance(idx, int) and 0 <= idx < len(keys) and keys[idx]:
                kid = keys[idx].get("id", "")
                cnt = int(keys[idx].get("count") or 1)
                if kid:
                    used_in.setdefault(kid, set()).add(rid)
                    grid.append(f"{kid}:{cnt}")
                else: grid.append("")
            else: grid.append("")
        if any(grid) and rid not in craft_grids: craft_grids[rid] = ",".join(grid)
    elif rt == "forge":
        ins = r.get("inputs") or []
        for x in ins:
            if x.get("id"): used_in.setdefault(x["id"], set()).add(rid)
        add_src(rid, f"Forge ({r.get('duration', '')}s): " + ", ".join(f"{lbl(x['id'])} x{x.get('count',1)}" for x in ins if x.get("id")))
    elif rt == "kat":
        ins = r.get("items") or []
        add_src(rid, f"Kat: {int(r.get('coins',0)):,} coins" + (" + " + ", ".join(f"{lbl(x['id'])} x{x.get('count',1)}" for x in ins if x.get("id")) if ins else ""))
    elif rt in ("npc", "trade"):
        cost = r.get("cost") or []
        add_src(rid, f"NPC ({strip_c(r.get('npc','Shop'))}): " + ", ".join(f"{lbl(x['id'])} x{x.get('count',1)}" for x in cost if x.get("id")))

def fmt_pct(c):
    if c is None: return ""
    p = float(c) * 100.0
    return f"{p:g}%" if p >= 1 else f"{p:.6f}".rstrip("0").rstrip(".") + "%"

mob_rows = []
for mid, mv in sorted(mobs_dict.items(), key=lambda kv: strip_c(kv[1].get("name", kv[0])).lower()):
    mn = re.sub(r"\s*\([^)]+\)\s*$", "", strip_c(mv.get("name", mid))).strip()
    if not mn or len(mn) < 2: continue
    mspec = build_spec(mv["item"]) if isinstance(mv.get("item"), dict) else ("minecraft:player_head|" + mv["texture"] if mv.get("texture") else "minecraft:zombie_head")
    lores = [strip_c(x.get("text", x) if isinstance(x, dict) else x) for x in (mv.get("item", {}).get("components", {}).get("minecraft:lore", [])) if strip_c(x.get("text", x) if isinstance(x, dict) else x)]
    drops = []
    for lt in mv.get("lootTables", []):
        for dr in lt.get("drops", []):
            if dr.get("type") in ("currency", "attribute"): continue
            did = str(dr.get("id", "")).strip()
            if not did: continue
            mn_a, mx_a = int(dr.get("minAmount") or 1), int(dr.get("maxAmount") or 1)
            cnt_s = f"{mn_a}-{mx_a}" if mx_a > mn_a else str(mx_a)
            ch = fmt_pct(dr.get("chance"))
            drops.append(f"{did}:{cnt_s}|{ch}")
            add_src(did, f"Drop: {mn}" + (f" ({ch})" if ch else ""))
    mob_rows.append(f"MOB\t{mid}\t{mn}\t{mspec}\t{';;'.join(drops[:40])}\t{' | '.join(lores[:5])}")

pet_rows = []
TIER_ORDER = ["MYTHIC", "LEGENDARY", "EPIC", "RARE", "UNCOMMON", "COMMON"]
for pid, pv in sorted(pets_dict.items(), key=lambda kv: strip_c(kv[1].get("name", kv[0])).lower()):
    pn = strip_c(pv.get("name", pid))
    tiers = pv.get("tiers") or {}
    best = next((tiers[t] for t in TIER_ORDER if t in tiers), next(iter(tiers.values()), {}))
    pspec = build_spec(best["item"]) if isinstance(best.get("item"), dict) else ("minecraft:player_head|" + best["texture"] if best.get("texture") else "minecraft:bone")
    plore = [strip_c(l) for l in best.get("lore", []) if strip_c(l)][:8]
    psrc = ";;".join(sources.get(pid, []) + sources.get(f"{pid};4", []))
    pet_rows.append(f"PET\t{pid}\t{pn}\t{pspec}\t{psrc}\t{' | '.join(plore)}")

item_rows = [f"ITEM\t{iid}\t{v['name']}\t{v['spec']}\t{';;'.join(sources.get(iid, []))}\t{craft_grids.get(iid, '')}\t{','.join(sorted(used_in.get(iid, set()), key=lambda x: lbl(x).lower())[:36])}"
             for iid, v in sorted(items_by_id.items(), key=lambda kv: kv[1]["name"].lower()) if not iid.endswith(("_NPC", "_BESTIARY", "_MAYOR", "_RECIPE"))]

out_path = "/home/stroke/DianaLite/src/main/resources/assets/dianalite/wiki_db.tsv"
open(out_path, "w", encoding="utf-8").write("\n".join(item_rows + mob_rows + pet_rows) + "\n")
print(f"Built clean wiki_db.tsv: {len(item_rows)} items, {len(mob_rows)} mobs, {len(pet_rows)} pets!")
