import zipfile, re, glob

packs = [
    "/home/stroke/.local/share/PrismLauncher/instances/Mod new/minecraft/resourcepacks/SkyBlock Legacy (Lite).zip"
] + glob.glob("/home/stroke/.local/share/PrismLauncher/instances/Mod new/minecraft/downloads/*/*.zip")

ROMAN = {"i":"1","ii":"2","iii":"3","iv":"4","v":"5","vi":"6","vii":"7","viii":"8","upgraded":"2"}
ALIASES = {
    "bouquetoflies": "bouqet_of_lies", "tessellatedenderpearl": "tessalated_ender_pearl",
    "magmafish": "magmafish_bronze", "bronzemagmafish": "magmafish_bronze",
    "necronblade": "necrons_blade", "necronsbladeunrefined": "necrons_blade",
    "necromancersword": "necromancers_sword", "lasreye": "lasr_eye",
}

def norm_roman(s):
    toks = [ROMAN.get(t, t) for t in re.findall(r"[a-z0-9]+", s.lower())]
    return toks

model_exact, model_tokens, model_joined = {}, {}, {}
for pth in packs:
    try:
        with zipfile.ZipFile(pth) as zf:
            for n in zf.namelist():
                m = re.search(r"assets/hypixel_skyblock/items/(.+)\.json$", n)
                if m:
                    rel = m.group(1)
                    base = rel.split("/")[-1].lower()
                    val = "hypixel_skyblock:" + rel
                    toks = norm_roman(base)
                    model_exact[base] = val
                    model_exact[re.sub(r"[^a-z0-9]", "", base)] = val
                    if toks:
                        model_tokens.setdefault(tuple(sorted(toks)), val)
                        model_joined.setdefault("".join(sorted(toks)), val)
    except Exception:
        pass

tsv_path = "/home/stroke/DianaLite/src/main/resources/assets/dianalite/wiki_db.tsv"
out, matched = [], 0
for line in open(tsv_path, encoding="utf-8"):
    p = line.rstrip("\n").split("\t")
    if p[0] == "ITEM" and len(p) >= 7:
        sb_id = p[1].lower().replace(";", "_")
        if sb_id.startswith("starred_"): sb_id_alt = sb_id[8:] + "_fragged"
        else: sb_id_alt = sb_id
        disp_slug = re.sub(r"[^a-z0-9]+", "_", p[2].lower()).strip("_")
        id_norm = re.sub(r"[^a-z0-9]", "", sb_id)
        disp_norm = re.sub(r"[^a-z0-9]", "", p[2].lower())
        t_id = norm_roman(sb_id_alt)
        t_disp = norm_roman(p[2])
        alias_key = ALIASES.get(id_norm) or ALIASES.get(disp_norm)
        hit = (
            (model_exact.get(alias_key) if alias_key else None)
            or model_exact.get(sb_id) or model_exact.get(sb_id_alt) or model_exact.get(disp_slug)
            or model_exact.get(id_norm) or model_exact.get(disp_norm)
            or model_tokens.get(tuple(sorted(t_id))) or model_tokens.get(tuple(sorted(t_disp)))
            or model_joined.get("".join(sorted(t_id))) or model_joined.get("".join(sorted(t_disp)))
        )
        parts = p[3].split("^")
        base_spec = parts[0]
        existing_model = parts[1] if len(parts) > 1 else None
        chosen = hit or existing_model
        if chosen:
            p[3] = base_spec + "^" + chosen
            matched += 1
        out.append("\t".join(p))
    else:
        out.append(line.rstrip("\n"))

open(tsv_path, "w", encoding="utf-8").write("\n".join(out) + "\n")
print(f"Mapped {matched} SkyBlock items to SkyBlock Legacy (Lite) + Hypixel pack models!")
