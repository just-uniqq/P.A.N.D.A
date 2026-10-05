# -*- coding: utf-8 -*-
import re
from raw_prompt import RAW_PROMPT

lines = RAW_PROMPT.strip().split("\n")

current_category = None
current_id = None
current_cmd_category = None
current_phrases = []

commands = []

for line in lines:
    line_str = line.strip()
    if not line_str:
        continue
    if line_str.startswith("CATEGORY:"):
        current_category = line_str.replace("CATEGORY:", "").strip()
        continue
    if line_str.startswith("═══"):
        continue
    
    # Check if command header like FLASHLIGHT_ON:
    m = re.match(r"^([A-Z0-9_]+):(.*)", line_str)
    if m:
        if current_id and current_phrases:
            commands.append({
                "id": current_id,
                "category": current_cmd_category,
                "phrases": current_phrases
            })
            current_phrases = []
        current_id = m.group(1)
        current_cmd_category = current_category
        rest = m.group(2).strip()
        if rest:
            phrases = [p.strip() for p in rest.split(",") if p.strip()]
            current_phrases.extend(phrases)
    else:
        cleaned = re.sub(r'\(NOTE:[^)]*\)', '', line_str).strip()
        if cleaned:
            phrases = [p.strip() for p in cleaned.split(",") if p.strip()]
            current_phrases.extend(phrases)

if current_id and current_phrases:
    commands.append({
        "id": current_id,
        "category": current_cmd_category,
        "phrases": current_phrases
    })

print(f"Parsed {len(commands)} commands.")
cat_counts = {}
for c in commands:
    cat = c['category']
    cat_counts[cat] = cat_counts.get(cat, 0) + 1

for cat, cnt in sorted(cat_counts.items()):
    print(f"  {cat}: {cnt}")
