# -*- coding: utf-8 -*-
"""
Dry run classifier training script implementing the exact character n-gram + TF-IDF centroid model.
Reports:
1. Total number of command IDs
2. Total number of phrases across all languages
3. Any command IDs with fewer than 5 phrases
4. Top 10 closest centroid pairs (confusion risk)
"""

import json
import math
import os
import re
from collections import defaultdict

PACK_FILES = [
    "app/src/main/assets/packs/en/commands_en.json",
    "app/src/main/assets/packs/te/commands_te.json",
    "app/src/main/assets/packs/te_tenglish/commands_tenglish.json",
    "app/src/main/assets/packs/hi/commands_hi.json",
    "app/src/main/assets/packs/hi_hinglish/commands_hinglish.json",
]

all_commands_data = defaultdict(list)
total_phrases = 0
command_metadata = {}

for pfile in PACK_FILES:
    with open(pfile, "r", encoding="utf-8") as f:
        data = json.load(f)
    for entry in data:
        cid = entry["id"]
        command_metadata[cid] = {
            "category": entry.get("category", ""),
            "requires_accessibility": entry.get("requires_accessibility", False),
            "requires_internet": entry.get("requires_internet", False),
            "slot": entry.get("slot", None)
        }
        phrases = entry["phrases"]
        for p in phrases:
            # strip slot marker e.g. [app], [contact]
            clean_p = re.sub(r'\[[^\]]*\]', '', p).strip()
            if clean_p:
                all_commands_data[cid].append(clean_p)
                total_phrases += 1

print(f"=== DRY RUN CLASSIFIER REPORT ===")
print(f"Total Command IDs: {len(all_commands_data)}")
print(f"Total Phrases Across All 5 Packs: {total_phrases}")

# Check any command IDs with fewer than 5 phrases
few_phrases = {}
for cid, phrases in all_commands_data.items():
    if len(phrases) < 5:
        few_phrases[cid] = len(phrases)

if few_phrases:
    print(f"WARNING: Commands with < 5 phrases ({len(few_phrases)}): {few_phrases}")
else:
    print("ALL commands have at least 5 phrases across packs.")

# Feature extraction: Word tokens + Character n-grams (2 to 3)
def extract_features(text):
    text = text.lower().strip()
    words = text.split()
    feats = []
    for w in words:
        feats.append(f"W:{w}")
    padded = f"#{text}#"
    for n in (2, 3):
        if len(padded) >= n:
            for i in range(len(padded) - n + 1):
                feats.append(f"C:{padded[i:i+n]}")
    return feats

# Build IDF and Centroids
doc_freq = defaultdict(int)
all_docs = []
N = 0

for cid, phrases in all_commands_data.items():
    for p in phrases:
        feats = extract_features(p)
        tf = defaultdict(int)
        for f in feats:
            tf[f] += 1
        all_docs.append((cid, tf))
        for f in set(feats):
            doc_freq[f] += 1
        N += 1

# Calculate IDF
idf = {f: math.log((N + 1.0) / (df + 1.0)) + 1.0 for f, df in doc_freq.items()}

# Accumulate Centroids
centroids = defaultdict(lambda: defaultdict(float))
class_counts = defaultdict(int)

for cid, tf in all_docs:
    class_counts[cid] += 1
    # compute document vector norm
    norm_sq = sum((count * idf.get(f, 1.0)) ** 2 for f, count in tf.items())
    norm = math.sqrt(norm_sq) if norm_sq > 0 else 1.0
    for f, count in tf.items():
        centroids[cid][f] += (count * idf.get(f, 1.0)) / norm

# Normalize class centroids
normed_centroids = {}
for cid, vec in centroids.items():
    norm_sq = sum(v ** 2 for v in vec.values())
    norm = math.sqrt(norm_sq) if norm_sq > 0 else 1.0
    normed_centroids[cid] = {f: v / norm for f, v in vec.items()}

# Find pairwise cosine similarities (top confusion risks)
cids = sorted(list(normed_centroids.keys()))
pairs = []

for i in range(len(cids)):
    cid1 = cids[i]
    vec1 = normed_centroids[cid1]
    for j in range(i + 1, len(cids)):
        cid2 = cids[j]
        vec2 = normed_centroids[cid2]
        # dot product
        # iterate over smaller vec
        if len(vec1) > len(vec2):
            v_small, v_large = vec2, vec1
        else:
            v_small, v_large = vec1, vec2
        sim = sum(val * v_large.get(f, 0.0) for f, val in v_small.items())
        pairs.append((sim, cid1, cid2))

pairs.sort(reverse=True, key=lambda x: x[0])

print("\nTop 10 Centroid Confusion Risks:")
for rank, (sim, cid1, cid2) in enumerate(pairs[:10], 1):
    print(f"  {rank}. [{sim:.4f}] {cid1} <--> {cid2}")
