import sys
sys.path.append('scripts')
from test_parse_raw import commands

print("Total commands parsed:", len(commands))
unique_ids = set()
for c in commands:
    unique_ids.add(c['id'])
print("Unique IDs count:", len(unique_ids))

# Let's inspect the categories and count per category
cat_counts = {}
for c in commands:
    cat = c['category']
    cat_counts[cat] = cat_counts.get(cat, 0) + 1

for cat, cnt in sorted(cat_counts.items()):
    print(f"  {cat}: {cnt}")
