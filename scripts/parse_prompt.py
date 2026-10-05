# -*- coding: utf-8 -*-
"""
Helper to extract all command blocks and phrases from USER prompt or reference text.
"""
import re

prompt_file = "scripts/commands_en_prompt.txt"
with open(prompt_file, "r", encoding="utf-8") as f:
    text = f.read()

# Pattern for CATEGORY
categories = re.split(r'═══════════════════════════\s*CATEGORY:\s*([^\n═]+)\s*═══════════════════════════', text)
print(f"Found {len(categories)} chunks")
