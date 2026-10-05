# -*- coding: utf-8 -*-
"""
Generates docs/COMMAND_CATALOGUE.md listing every command ID, its category, tier,
requires_accessibility, requires_internet, and phrase counts per language pack.
"""

import json
import os

packs = {
    "en": "app/src/main/assets/packs/en/commands_en.json",
    "te": "app/src/main/assets/packs/te/commands_te.json",
    "te_tenglish": "app/src/main/assets/packs/te_tenglish/commands_tenglish.json",
    "hi": "app/src/main/assets/packs/hi/commands_hi.json",
    "hi_hinglish": "app/src/main/assets/packs/hi_hinglish/commands_hinglish.json",
}

pack_data = {}
for lang, path in packs.items():
    with open(path, "r", encoding="utf-8") as f:
        pack_data[lang] = {entry["id"]: entry for entry in json.load(f)}

def determine_tier(cid, category, req_acc, req_net):
    if cid in ["UNPIN_APP", "FACTORY_RESET_CONFIRM"]:
        return "TIER 5 (TODO_IMPL Stub)"
    if category == "SETTINGS PAGES":
        return "TIER 4 (Settings Intent)"
    if category == "GOOGLE ASSISTANT ONLINE COMMANDS":
        return "TIER 4 (External App/Browser Intent)"
    if req_acc:
        return "TIER 3 (Accessibility)"
    if cid in ["WIFI_ON", "WIFI_OFF", "WIFI_TOGGLE", "MOBILE_DATA_ON", "MOBILE_DATA_OFF", "MOBILE_DATA_TOGGLE", "NFC_ON", "NFC_OFF", "NFC_TOGGLE"]:
        return "TIER 2 (Settings Panel)"
    return "TIER 1 (Direct Android API)"

all_cids = sorted(list(pack_data["en"].keys()))

tier_counts = {}

rows = []
for cid in all_cids:
    en_entry = pack_data["en"][cid]
    category = en_entry.get("category", "")
    req_acc = en_entry.get("requires_accessibility", False)
    req_net = en_entry.get("requires_internet", False)
    slot = en_entry.get("slot") or "None"
    tier = determine_tier(cid, category, req_acc, req_net)
    tier_counts[tier] = tier_counts.get(tier, 0) + 1

    cnt_en = len(pack_data["en"][cid]["phrases"])
    cnt_te = len(pack_data["te"][cid]["phrases"])
    cnt_teng = len(pack_data["te_tenglish"][cid]["phrases"])
    cnt_hi = len(pack_data["hi"][cid]["phrases"])
    cnt_hing = len(pack_data["hi_hinglish"][cid]["phrases"])

    rows.append(
        f"| `{cid}` | {category} | {tier} | {req_acc} | {req_net} | {cnt_en} | {cnt_te} | {cnt_teng} | {cnt_hi} | {cnt_hing} |"
    )

md = []
md.append("# P.A.N.D.A Complete Command Catalogue")
md.append("")
md.append(f"Total Command IDs: **{len(all_cids)}**")
md.append("")
md.append("## Tier Breakdown")
for t, c in sorted(tier_counts.items()):
    md.append(f"- **{t}**: {c} commands")
md.append("")
md.append("## Command Specifications")
md.append("")
md.append("| Command ID | Category | Tier | Requires Accessibility | Requires Internet | EN | TE | TE-ENG | HI | HI-ENG |")
md.append("|:---|:---|:---|:---:|:---:|:---:|:---:|:---:|:---:|:---:|")
md.extend(rows)
md.append("")

catalogue_path = "docs/COMMAND_CATALOGUE.md"
with open(catalogue_path, "w", encoding="utf-8") as f:
    f.write("\n".join(md))

print(f"Generated {catalogue_path} with {len(all_cids)} commands.")
for t, c in sorted(tier_counts.items()):
    print(f"  {t}: {c}")
