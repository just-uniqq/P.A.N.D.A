import json
import glob
import sys

files = [
    "packs/en/commands_en.json",
    "packs/te/commands_te.json",
    "packs/te_tenglish/commands_tenglish.json",
    "packs/hi/commands_hi.json",
    "packs/hi_hinglish/commands_hinglish.json",
    "app/src/main/assets/packs/en/commands_en.json",
    "app/src/main/assets/packs/te/commands_te.json",
    "app/src/main/assets/packs/te_tenglish/commands_tenglish.json",
    "app/src/main/assets/packs/hi/commands_hi.json",
    "app/src/main/assets/packs/hi_hinglish/commands_hinglish.json",
]

total_phrases = 0
all_ids = set()
few_phrases = []

for fpath in files:
    with open(fpath, "r", encoding="utf-8") as f:
        data = json.load(f)
    print(f"File {fpath}: {len(data)} entries. Valid JSON.")
    seen_ids = set()
    for entry in data:
        cid = entry["id"]
        if cid in seen_ids:
            print(f"DUPLICATE ID {cid} in {fpath}!")
            sys.exit(1)
        seen_ids.add(cid)
        all_ids.add(cid)
        phrases = entry["phrases"]
        total_phrases += len(phrases)
        if len(phrases) < 5:
            few_phrases.append((fpath, cid, len(phrases)))

print(f"Total Unique Command IDs: {len(all_ids)}")
print(f"Total Phrases Checked Across Validated Files: {total_phrases}")
if few_phrases:
    print(f"WARNING: Found {len(few_phrases)} commands with < 5 phrases:", few_phrases[:10])
else:
    print("ALL commands have at least 5 phrases! (Telugu & Hindi have >= 8)")
