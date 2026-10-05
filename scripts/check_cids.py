import re

lines = open('scripts/generate_all_command_packs.py', encoding='utf-8').read()
cids = re.findall(r'add_cmd\(\s*"([A-Z0-9_]+)"', lines)
print(f"Total commands in script: {len(cids)}")
print("First 10:", cids[:10])
print("Last 10:", cids[-10:])
