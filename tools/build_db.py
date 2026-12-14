#!/usr/bin/env python3
"""Build app/src/main/assets/databases/library.db and tools/content/quotes.json
from tools/content/*.txt.  Line format: lang|kind|author|source|tags|conf|text|meaning
('//' = line break; conf: high | medium | para).  Run from the repo root."""
import json, os, sqlite3, sys, glob, time
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TAGS = {"hope","love","loss","discipline","calm","courage","gratitude","focus","patience","wisdom","humility","devotion"}
KINDS = {"motivation","shayari","poem","doha"}
V = {"अ":"a","आ":"a","इ":"i","ई":"ee","उ":"u","ऊ":"oo","ऋ":"ri","ए":"e","ऐ":"ai","ओ":"o","औ":"au"}
M = {"ा":"a","ि":"i","ी":"ee","ु":"u","ू":"oo","ृ":"ri","े":"e","ै":"ai","ो":"o","ौ":"au"}
C = {"क":"k","ख":"kh","ग":"g","घ":"gh","ङ":"n","च":"ch","छ":"chh","ज":"j","झ":"jh","ञ":"n","ट":"t","ठ":"th","ड":"d","ढ":"dh","ण":"n",
     "त":"t","थ":"th","द":"d","ध":"dh","न":"n","प":"p","फ":"f","ब":"b","भ":"bh","म":"m","य":"y","र":"r","ल":"l","व":"v","श":"sh","ष":"sh","स":"s","ह":"h"}
NUKTA = {"क":"q","ख":"kh","ग":"g","ज":"z","ड":"d","ढ":"dh","फ":"f"}
def translit_word(w):
    # tokens: (consonant-roman, vowel or None=inherent)
    toks = []; i = 0
    while i < len(w):
        ch = w[i]
        if ch in V: toks.append(["", V[ch], False]); i += 1
        elif ch in C:
            r = C[ch]; i += 1
            if i < len(w) and w[i] == "़": r = NUKTA.get(ch, r); i += 1
            if i < len(w) and w[i] in M: toks.append([r, M[w[i]], False]); i += 1
            elif i < len(w) and w[i] == "्": toks.append([r, "", False]); i += 1
            else: toks.append([r, "a", True])
        elif ch in ("ं","ँ"): toks.append(["n", "", False]); i += 1
        elif ch == "ः": toks.append(["h", "", False]); i += 1
        else: toks.append([ch, "", False]); i += 1
    # schwa deletion: drop inherent 'a' of final consonant and of medial one between vowel-bearing syllables
    n = len(toks)
    for k in range(n - 1, -1, -1):
        if toks[k][2]:
            if k == n - 1 and n > 1: toks[k][1] = ""
            elif k > 0 and k < n - 1 and toks[k-1][1] != "" and toks[k+1][1] not in ("",) and not toks[k-1][2] is None:
                if toks[k+1][1] != "" and toks[k-1][1] != "" and k - 1 >= 0 and not toks[k-1][2]:
                    toks[k][1] = ""
    return "".join(a + b for a, b, _ in toks)
def translit(s):
    out = []; word = ""
    for ch in s + " ":
        if "ऀ" <= ch <= "ॿ" and ch not in "।॥": word += ch
        else:
            if word: out.append(translit_word(word)); word = ""
            out.append("." if ch == "।" else "." if ch == "॥" else ch)
    return "".join(out).strip()
def load():
    rows = []; seen = set(); bad = 0
    for f in sorted(glob.glob(os.path.join(ROOT, "tools/content/*.txt"))):
        for n, line in enumerate(open(f, encoding="utf-8"), 1):
            line = line.rstrip("\n")
            if not line.strip() or line.startswith("#"): continue
            p = line.split("|")
            if len(p) != 8: print("BAD fields", f, n, len(p)); bad += 1; continue
            lang, kind, author, source, tags, conf, text, meaning = [x.strip() for x in p]
            tg = [t for t in tags.split(",") if t]
            if lang not in ("en", "hi") or kind not in KINDS or conf not in ("high","medium","para") or not text or not set(tg) <= TAGS:
                print("BAD value", f, n, lang, kind, conf, tg); bad += 1; continue
            if any("؀" <= c <= "ۿ" for c in text): print("URDU SCRIPT", f, n); bad += 1; continue
            text = text.replace("//", "\n")
            if not (lang == "en" and kind == "motivation"): continue  # v2: English motivation only
            if text in seen: print("dup", f, n); continue
            seen.add(text)
            lic = "Public domain" if conf != "para" else "Own plain-English wording of a public-domain source"
            if meaning: lic += "; meaning written for Echo"
            rows.append(dict(text=text, transliteration=translit(text) if lang == "hi" else None, meaning=meaning or None,
                             author=author, language=lang, kind=kind, tags="," + ",".join(tg) + "," if tg else ",",
                             source=source or None, licenseNote=lic, confidence=conf))
    if bad: sys.exit("fix errors above")
    return rows
def main():
    rows = load()
    sdir = os.path.join(ROOT, "app/schemas/com.echo.app.data.EchoDatabase")
    ver = max(int(f[:-5]) for f in os.listdir(sdir) if f.endswith(".json"))
    schema = json.load(open(os.path.join(sdir, f"{ver}.json")))["database"]
    out = os.path.join(ROOT, "app/src/main/assets/databases/library.db")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    if os.path.exists(out): os.remove(out)
    db = sqlite3.connect(out)
    for e in schema["entities"]:
        db.execute(e["createSql"].replace("${TABLE_NAME}", e["tableName"]))
        for ix in e.get("indices", []): db.execute(ix["createSql"].replace("${TABLE_NAME}", e["tableName"]))
    for q in schema["setupQueries"]: db.execute(q)
    now = int(time.time() * 1000)
    for r in rows:
        db.execute("INSERT INTO quotes (text,transliteration,meaning,author,language,kind,tags,source,licenseNote,confidence,isUserAdded,aiWritten,createdAt) VALUES (?,?,?,?,?,?,?,?,?,?,0,0,?)",
                   (r["text"], r["transliteration"], r["meaning"], r["author"], r["language"], r["kind"], r["tags"], r["source"], r["licenseNote"], r["confidence"], now))
    db.execute(f"PRAGMA user_version = {ver}"); db.commit(); db.execute("VACUUM"); db.close()
    json.dump(rows, open(os.path.join(ROOT, "tools/content/quotes.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    from collections import Counter
    print(len(rows), "items", Counter((r["language"], r["kind"]) for r in rows))
    for r in rows:
        if r["language"] == "hi": print(r["transliteration"].replace("\n", " / ")); break
main()
