import subprocess, json, re

def gh_json(path):
    raw = subprocess.check_output(["gh", "api", "-H", "Accept: application/vnd.github.raw+json", f"repos/SkyblockAPI/Repo/contents/cloudflare/{path}"])
    return json.loads(raw.decode("utf-8"))

items_list = gh_json("1_21_5/items.min.json")
recipes_list = gh_json("1_21_5/recipes.min.json")
mobs_dict = gh_json("1_21_5/mobs.min.json")
pets_dict = gh_json("1_21_5/pets.min.json")
attrs_raw = gh_json("1_21_5/attributes.min.json")
runes_raw = gh_json("1_21_5/runes.min.json")
potions_raw = gh_json("1_21_5/potions.min.json")
overlays_list = gh_json("1_21_5/id_overlays.min.json")
consts = gh_json("constants.min.json")
reforge_stones = consts.get("reforge_stones") or {}

def strip_c(s): return re.sub(r"§.", "", str(s)).replace("\t", " ").replace("\n", " ").strip()
def clean_keep_c(s): return str(s).replace("\t", " ").replace("\n", " ").strip()

def extract_tex(comp):
    prof = comp.get("minecraft:profile")
    if isinstance(prof, dict):
        for p in prof.get("properties", []):
            if p.get("name") == "textures" and p.get("value"): return p["value"]
    return None

def build_spec(entry):
    mc_id = entry.get("id", "minecraft:paper")
    comp = entry.get("components") or {}
    tex, dye, im = extract_tex(comp), comp.get("minecraft:dyed_color"), comp.get("minecraft:item_model")
    spec = mc_id
    if tex: spec += "|" + tex
    elif isinstance(dye, int): spec += "#" + str(dye)
    if isinstance(im, str) and im: spec += "^" + im
    return spec

items_by_id = {}
def reg_item(sb_id, raw_name, spec, lores):
    if not sb_id or sb_id in items_by_id: return
    cname = re.sub(r"^\[Lv\d+\]\s*", "", clean_keep_c(raw_name)).strip() or sb_id
    if strip_c(cname) == "Enchanted Book":
        for l in lores[:4]:
            sl = strip_c(l)
            if sl and not sl.startswith(("Combinable", "Requires", "Applies", "Use this")):
                cname = clean_keep_c(l) + " §7Book"; break
    items_by_id[sb_id] = {"id": sb_id, "cname": cname, "plain": strip_c(cname), "spec": spec, "lore": [clean_keep_c(l) for l in lores if strip_c(l)][:12]}

for it in items_list:
    comp = it.get("components") or {}
    sb_id = str((comp.get("minecraft:custom_data") or {}).get("id", "")).strip()
    cn = comp.get("minecraft:custom_name")
    rn = cn.get("text", sb_id) if isinstance(cn, dict) else str(cn or sb_id)
    lores = [x.get("text", x) if isinstance(x, dict) else x for x in comp.get("minecraft:lore", [])]
    reg_item(sb_id, rn, build_spec(it), lores)
for src_dict in (runes_raw, potions_raw):
    if isinstance(src_dict, dict):
        for k, v in src_dict.items():
            if isinstance(v, dict):
                tiers = v.get("tiers") or {k: v}
                for tk, tv in tiers.items():
                    if isinstance(tv, dict) and isinstance(tv.get("item"), dict):
                        it = tv["item"]
                        comp = it.get("components") or {}
                        cn = comp.get("minecraft:custom_name")
                        rn = cn.get("text", tk) if isinstance(cn, dict) else str(cn or tk)
                        lores = [x.get("text", x) if isinstance(x, dict) else x for x in comp.get("minecraft:lore", [])]
                        reg_item(tk, rn, build_spec(it), lores)

if isinstance(reforge_stones, dict):
    for rk, rv in reforge_stones.items():
        if rk in items_by_id and isinstance(rv, dict):
            rname = rv.get("reforgeName", "")
            if rname: items_by_id[rk]["lore"].insert(0, f"§6Reforge: §a{rname}")

craft_grids, used_in, sources, npc_sells = {}, {}, {}, {}
def add_src(iid, s):
    if iid and s and s not in sources.setdefault(iid, []) and len(sources[iid]) < 16: sources[iid].append(s)
def lbl(iid): return items_by_id[iid]["plain"] if iid in items_by_id else iid.replace("_", " ").title()

for ov in overlays_list:
    if isinstance(ov, dict) and ov.get("id"):
        for req in ov.get("requirements", []):
            if isinstance(req, dict) and req.get("rawString"): add_src(ov["id"], f"Req: {req['rawString']}")

for r in recipes_list:
    rt = r.get("type", "")
    res = r.get("result") or r.get("output") or {}
    rid = res.get("id") or (f"PET_{res['pet']}" if res.get("pet") else "")
    if not rid: continue
    if rt == "crafting" and "pattern" in r and "keys" in r:
        keys, grid = r["keys"], []
        for idx in r["pattern"][:9]:
            if isinstance(idx, int) and 0 <= idx < len(keys) and keys[idx]:
                kid, cnt = keys[idx].get("id", ""), int(keys[idx].get("count") or 1)
                if kid: used_in.setdefault(kid, set()).add(rid); grid.append(f"{kid}:{cnt}")
                else: grid.append("")
            else: grid.append("")
        if any(grid) and rid not in craft_grids: craft_grids[rid] = ",".join(grid)
    elif rt == "shop":
        npc_id = str(r.get("npc", "")).strip()
        npc_name = strip_c(mobs_dict.get(npc_id, {}).get("name", npc_id.replace("_NPC", "").replace("_", " ").title()))
        ins = r.get("inputs") or []
        cost_str = ", ".join(f"{lbl(x['id'])} x{x.get('count',1)}" for x in ins if x.get("id")) or "Coins"
        add_src(rid, f"NPC ({npc_name}): {cost_str}")
        if npc_id: npc_sells.setdefault(npc_id, []).append(f"{rid}:{cost_str}")
    elif rt == "forge":
        ins = r.get("inputs") or []
        for x in ins:
            if x.get("id"): used_in.setdefault(x["id"], set()).add(rid)
        add_src(rid, f"Forge ({r.get('duration', '')}s): " + ", ".join(f"{lbl(x['id'])} x{x.get('count',1)}" for x in ins if x.get("id")))
    elif rt == "kat":
        ins = r.get("items") or []
        add_src(rid, f"Kat: {int(r.get('coins',0)):,} coins" + (" + " + ", ".join(f"{lbl(x['id'])} x{x.get('count',1)}" for x in ins if x.get("id")) if ins else ""))
    elif rt == "anvil":
        b, a = (r.get("base") or {}).get("id", ""), (r.get("addition") or {}).get("id", "")
        if b and a: add_src(rid, f"Anvil: {lbl(b)} + {lbl(a)}")
    elif rt == "brewing":
        b, ing = (r.get("base") or {}).get("id", ""), (r.get("ingredient") or {}).get("id", "")
        if b and ing: add_src(rid, f"Brewing: {lbl(b)} + {lbl(ing)}")
shard_rows, shard_by_attr = [], {}
attrs_iter = attrs_raw.values() if isinstance(attrs_raw, dict) else attrs_raw
for av in attrs_iter:
    if not isinstance(av, dict): continue
    sid = str(av.get("shard_id") or av.get("id", "")).strip()
    aid = str(av.get("id", "")).strip()
    sname = clean_keep_c(av.get("shard_name") or av.get("name") or sid)
    if not sname.startswith("§"): sname = "§9" + sname
    sspec = build_spec(av["itemStack"]) if isinstance(av.get("itemStack"), dict) else ("minecraft:player_head|" + av["texture"] if av.get("texture") else "minecraft:prismarine_shard")
    slore = " | ".join(clean_keep_c(l) for l in av.get("lore", []) if strip_c(l))
    shard_by_attr[aid] = sid
    shard_rows.append((sid, sname, sspec, slore))

def fmt_pct(c):
    if c is None: return ""
    p = float(c) * 100.0
    return f"{p:g}%" if p >= 1 else f"{p:.6f}".rstrip("0").rstrip(".") + "%"

mob_rows, npc_rows, shard_srcs = [], [], {}
for mid, mv in sorted(mobs_dict.items(), key=lambda kv: strip_c(kv[1].get("name", kv[0])).lower()):
    raw_mn = clean_keep_c(mv.get("name", mid))
    mn = re.sub(r"\s*\([^)]+\)\s*$", "", raw_mn).strip()
    if not strip_c(mn) or len(strip_c(mn)) < 2: continue
    mspec = build_spec(mv["item"]) if isinstance(mv.get("item"), dict) else ("minecraft:player_head|" + mv["texture"] if mv.get("texture") else "minecraft:zombie_head")
    lores = [clean_keep_c(x.get("text", x) if isinstance(x, dict) else x) for x in (mv.get("item", {}).get("components", {}).get("minecraft:lore", [])) if strip_c(x.get("text", x) if isinstance(x, dict) else x)]
    is_npc = mid.endswith("_NPC") or "npc" in str(mv.get("type", "")).lower() or "npc" in strip_c(raw_mn).lower()
    if is_npc:
        npc_rows.append(f"NPC\t{mid}\t{mn}\t{mspec}\t{';;'.join(npc_sells.get(mid, [])[:36])}\t{' | '.join(lores[:6])}")
        continue
    drops = []
    for lt in mv.get("lootTables", []):
        for dr in lt.get("drops", []):
            dtype = dr.get("type", "")
            if dtype == "currency": continue
            raw_id = str(dr.get("id", "")).strip()
            if not raw_id: continue
            if dtype == "enchantment":
                lvl = int(dr.get("level") or dr.get("tier") or 1)
                did = f"ENCHANTMENT_{raw_id}_{lvl}"
            elif dtype == "attribute":
                did = shard_by_attr.get(raw_id, f"SHARD_{raw_id}")
                for el in dr.get("extraLore", []):
                    sel = clean_keep_c(el).lstrip("§7 -")
                    if sel and sel not in shard_srcs.setdefault(did, []): shard_srcs[did].append(sel)
                ch = fmt_pct(dr.get("chance"))
                s_note = f"Charm / Drop: {strip_c(mn)}" + (f" ({ch})" if ch else "")
                if s_note not in shard_srcs.setdefault(did, []): shard_srcs[did].append(s_note)
            else: did = raw_id
            mn_a, mx_a = int(dr.get("minAmount") or 1), int(dr.get("maxAmount") or 1)
            cnt_s = f"{mn_a}-{mx_a}" if mx_a > mn_a else str(mx_a)
            ch = fmt_pct(dr.get("chance"))
            drops.append(f"{did}:{cnt_s}|{ch}")
            add_src(did, f"Drop: {strip_c(mn)}" + (f" ({ch})" if ch else ""))
    if drops: mob_rows.append(f"MOB\t{mid}\t{mn}\t{mspec}\t{';;'.join(drops[:40])}\t{' | '.join(lores[:6])}")

pet_rows = []
for pid, pv in sorted(pets_dict.items(), key=lambda kv: strip_c(kv[1].get("name", kv[0])).lower()):
    tiers = pv.get("tiers") or {}
    best_t = next((t for t in ("MYTHIC", "LEGENDARY", "EPIC", "RARE", "UNCOMMON", "COMMON") if t in tiers), next(iter(tiers.keys()), ""))
    best = tiers.get(best_t, {})
    tcol = {"MYTHIC":"§d","LEGENDARY":"§6","EPIC":"§5","RARE":"§9","UNCOMMON":"§a","COMMON":"§f"}.get(best_t, "§6")
    pn = tcol + strip_c(pv.get("name", pid))
    pspec = build_spec(best["item"]) if isinstance(best.get("item"), dict) else ("minecraft:player_head|" + best["texture"] if best.get("texture") else "minecraft:bone")
    psrc = ";;".join(sources.get(pid, []) + sources.get(f"PET_{pid}", []))
    pet_rows.append(f"PET\t{pid}\t{pn}\t{pspec}\t{psrc}\t{' | '.join(clean_keep_c(l) for l in best.get('lore', []) if strip_c(l))[:10]}")

final_shards = [f"SHARD\t{sid}\t{sn}\t{sp}\t{';;'.join(shard_srcs.get(sid, [])[:10])}\t{sl}" for sid, sn, sp, sl in sorted(shard_rows, key=lambda x: strip_c(x[1]).lower())]
item_rows = [f"ITEM\t{iid}\t{v['cname']}\t{v['spec']}\t{';;'.join(sources.get(iid, []))}\t{craft_grids.get(iid, '')}\t{','.join(sorted(used_in.get(iid, set()), key=lambda x: lbl(x).lower())[:36])}\t{' | '.join(v['lore'])}"
             for iid, v in sorted(items_by_id.items(), key=lambda kv: kv[1]["plain"].lower()) if not iid.endswith(("_NPC", "_BESTIARY", "_MAYOR", "_RECIPE"))]

out_path = "/home/stroke/DianaLite/src/main/resources/assets/dianalite/wiki_db.tsv"
open(out_path, "w", encoding="utf-8").write("\n".join(item_rows + mob_rows + npc_rows + pet_rows + final_shards) + "\n")
print(f"Built 5-tab wiki_db.tsv: {len(item_rows)} items, {len(mob_rows)} mobs, {len(npc_rows)} NPCs, {len(pet_rows)} pets, {len(final_shards)} shards!")
