import zipfile, re, glob

legacy_packs = ["/home/stroke/.local/share/PrismLauncher/instances/Mod new/minecraft/resourcepacks/SkyBlock Legacy (Lite).zip"]
official_packs = glob.glob("/home/stroke/.local/share/PrismLauncher/instances/Mod new/minecraft/config/packdisabler/*.zip")

ROMAN = {"i":"1","ii":"2","iii":"3","iv":"4","v":"5","vi":"6","vii":"7","viii":"8","upgraded":"2"}
ALIASES = {
    "bouquetoflies": "bouqet_of_lies", "tessellatedenderpearl": "tessalated_ender_pearl",
    "magmafish": "magmafish_bronze", "bronzemagmafish": "magmafish_bronze",
    "necronblade": "necrons_blade", "necronsbladeunrefined": "necrons_blade",
    "necromancersword": "necromancers_sword", "lasreye": "lasr_eye",
}

def norm_roman(s): return [ROMAN.get(t, t) for t in re.findall(r"[a-z0-9]+", s.lower())]

def build_index(pack_list):
    ex, tk, jn = {}, {}, {}
    for pth in pack_list:
        try:
            with zipfile.ZipFile(pth) as zf:
                for n in zf.namelist():
                    m = re.search(r"assets/hypixel_skyblock/items/(.+)\.json$", n)
                    if m:
                        rel = m.group(1)
                        base = rel.split("/")[-1].lower()
                        val = "hypixel_skyblock:" + rel
                        toks = norm_roman(base)
                        ex.setdefault(base, val)
                        ex.setdefault(re.sub(r"[^a-z0-9]", "", base), val)
                        if toks:
                            tk.setdefault(tuple(sorted(toks)), val)
                            jn.setdefault("".join(sorted(toks)), val)
        except Exception: pass
    return ex, tk, jn

def lookup(idx, sb_id, disp):
    ex, tk, jn = idx
    sb_id_alt = (sb_id[8:] + "_fragged") if sb_id.startswith("starred_") else sb_id
    disp_slug = re.sub(r"[^a-z0-9]+", "_", disp.lower()).strip("_")
    id_norm = re.sub(r"[^a-z0-9]", "", sb_id)
    disp_norm = re.sub(r"[^a-z0-9]", "", disp.lower())
    t_id, t_disp = norm_roman(sb_id_alt), norm_roman(disp)
    ak = ALIASES.get(id_norm) or ALIASES.get(disp_norm)
    return ((ex.get(ak) if ak else None) or ex.get(sb_id) or ex.get(sb_id_alt) or ex.get(disp_slug)
            or ex.get(id_norm) or ex.get(disp_norm) or tk.get(tuple(sorted(t_id))) or tk.get(tuple(sorted(t_disp)))
            or jn.get("".join(sorted(t_id))) or jn.get("".join(sorted(t_disp))))

leg_idx = build_index(legacy_packs)
off_idx = build_index(official_packs)
tsv_path = "/home/stroke/DianaLite/src/main/resources/assets/dianalite/wiki_db.tsv"
out, m_leg, m_off = [], 0, 0
for line in open(tsv_path, encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if p[0] == "ITEM" and len(p) >= 7:
        parts = p[3].split("^")
        base_spec = parts[0]
        existing = parts[1] if len(parts) > 1 else None
        sb_id = p[1].lower().replace(";", "_")
        h1 = lookup(leg_idx, sb_id, p[2])
        h2 = None if h1 else (existing or lookup(off_idx, sb_id, p[2]))
        chosen = h1 or h2
        if h1: m_leg += 1
        elif h2: m_off += 1
        p[3] = (base_spec + "^" + chosen) if chosen else base_spec
        out.append("\t".join(p))
    else: out.append(line.rstrip("\n"))
open(tsv_path, "w", encoding="utf-8").write("\n".join(out) + "\n")
print(f"Mapped {m_leg} Legacy models + {m_off} Official Hypixel fallback models!")
