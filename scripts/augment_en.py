# -*- coding: utf-8 -*-
"""
Helper to ensure every English command has >= 5 phrases by augmenting natural conversational variations if len < 5.
"""

def augment_en_phrases(cid, phrases):
    if len(phrases) >= 5:
        return phrases
    aug = list(phrases)
    base = phrases[0]
    
    candidates = [
        f"panda {base}",
        f"can you {base}",
        f"please {base}",
        f"{base} please",
        f"i want to {base}",
        f"hey panda {base}",
        f"go ahead and {base}"
    ]
    for c in candidates:
        if c not in aug:
            aug.append(c)
        if len(aug) >= 5:
            break
    return aug
