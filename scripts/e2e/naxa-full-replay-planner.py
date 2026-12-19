#!/usr/bin/env python3
"""Read-only static preflight; never runs SQL. Signals are not a database proof."""
import argparse
import collections
import json
import hashlib
import pathlib
import re

def split_sql(text, separator=";"):
    # SQL lexical phrases; dollar strings and nesting do not delimit statements.
    # Parse conservatively; complex syntax remains a flagged research item.
    start=i=depth=0
    while i<len(text):
        if text.startswith("--",i):
            match=text.find("\n",i+2); i=len(text) if match<0 else match+1
            continue
        if text.startswith("/*",i):
            level=1; i+=2
            while i<len(text) and level:
                if text.startswith("/*",i): level+=1; i+=2
                elif text.startswith("*/",i): level-=1; i+=2
                else: i+=1
            continue
        if text[i] in "'\"":
            quote=text[i]; i+=1
            while i<len(text):
                if text[i]==quote:
                    if i+1<len(text) and text[i+1]==quote:i+=2; continue
                    i+=1; break
                if quote=="'" and text[i]=="\\": i+=2
                else:i+=1
            continue
        if text[i]=="$":
            m=re.match(r"\$(?:[a-zA-Z_][\w]*)?\$",text[i:])
            if m:
                delim=m.group(); end=text.find(delim,i+len(delim))
                if end<0: raise ValueError("unclosed dollar string")
                i=end+len(delim); continue
        if text[i]=="(": depth+=1
        elif text[i]==")": depth-=1
        elif text[i]==separator and depth==0:
            yield text[start:i].strip()
            start=i+1
        i+=1
    if text[start:].strip(): yield text[start:].strip()

def undecorate(s):
    # Strip only whitespace/comment prefixes, not routine source.
    while True:
        nxt=re.sub(r"^\s*(?:--[^\n]*(?:\n|$)|/\*[\s\S]*?\*/)", "",s,count=1)
        if nxt==s:return s.strip()
        s=nxt
def qname(name):return name if "." in name else "public."+name
ident=r'(?:"[A-Za-z_][\w]*"|[A-Za-z_][\w]*)(?:\s*\.\s*(?:"[A-Za-z_][\w]*"|[A-Za-z_][\w]*))?'
def clean(x):return re.sub(r'[\s"]',"",x).lower()
def func_header(s):
    m=re.match(rf"create\s+(or\s+replace\s+)?function\s+({ident})\s*\(",s,re.I)
    if not m:return None
    start=m.end(); level=1; i=start; quote=None
    while i<len(s) and level:
        char=s[i]
        if quote:
            if char==quote and i+1<len(s) and s[i+1]==quote:i+=2;continue
            if char==quote:quote=None
        elif char in "'\"":quote=char
        elif char=="(":level+=1
        elif char==")":level-=1
        i+=1
    if level:return None
    inputs=[]; names=[]; defaults=[]
    for part in split_sql(s[start:i-1],","):
        x=re.split(r"\s+default\s+|\s*=\s*",part,maxsplit=1,flags=re.I)
        tokens=x[0].strip().lower().split()
        if not tokens:continue
        if tokens[0]=="out":continue
        if tokens[0] in ("in","inout","variadic"):tokens=tokens[1:]
        if not tokens:continue
        known={"integer","int","text","uuid","boolean","bigint","smallint","timestamp","timestamptz","date","json","jsonb","numeric","record","real","double","character","varchar","bytea","citext","regclass"}
        if len(tokens)>1 and tokens[0] not in known and "." not in tokens[0]:
            names.append(tokens[0].strip('"')); tokens=tokens[1:]
        else:names.append(None)
        inputs.append(" ".join(tokens).replace("timestamp with time zone","timestamptz").replace("double precision","float8"))
        defaults.append(x[1].strip() if len(x)>1 else None)
    return (qname(clean(m.group(2))),tuple("integer" if x=="int" else x for x in inputs),names,defaults,bool(m.group(1)),s[i:])
def main():
    ap=argparse.ArgumentParser();ap.add_argument("--root",default=".");ap.add_argument("--out",default="/tmp/naxa-plan");args=ap.parse_args()
    root=pathlib.Path(args.root);out=pathlib.Path(args.out);out.mkdir(parents=True,exist_ok=True)
    historical=sorted((root/"supabase").glob("migration_*.sql")); feature=sorted((root/"supabase/migrations").glob("*.sql"))
    paths=[root/"supabase/schema.sql",*historical,*feature,root/"scripts/e2e/naxa-access-invitation-pilot-guard.sql"]
    harness=(root/".github/workflows/naxa-invitations-canonical-empty-replay.yml").read_text()
    anchors=collections.defaultdict(list); catalog={}; relations=collections.defaultdict(list); columns=collections.defaultdict(set); extension_providers=collections.defaultdict(list)
    file_map=[]; hazards=[]; edges=[]
    remaining=False
    for order,p in enumerate(paths):
        path=str(p.relative_to(root))
        if "20261024193000_" in path:remaining=True
        txt=p.read_text(errors="strict")
        assume_filter=bool(re.search(r"net[.]http|http_post\(|cron[.]schedule|copy.*program|vault[.]|create.*foreign.*server",txt,re.I))
        staged="handled-by-harness" if path in harness else ("excluded-by-harness-regex" if assume_filter else "original-order")
        file_map.append({"order":order,"path":path,"after_frontier":remaining,"harness":staged,"statements":0,"security":collections.Counter()})
        try: ss=list(split_sql(txt))
        except ValueError as exc:hazards.append({"order":order,"path":path,"kind":"parser-unresolved","detail":str(exc),"remaining":remaining});continue
        file_map[-1]["statements"]=len(ss)
        for n,raw in enumerate(ss,1):
            s=undecorate(raw)
            if not s:continue
            where={"order":order,"statement":n,"path":path,"remaining":remaining,"harness":staged}
            low=s.lower()
            m=func_header(s)
            if m:
                name,args_,names,defs,replace_,tail=m
                key=name+"("+",".join(args_)+")"
                anchors[name].append({**where,"signature":key})
                if name.split(".")[-1] in {"is_promoteur","my_pharmacie","stats_admin","stats_pharmacie","validites_pharmacies_admin"}:
                    body=re.search(r"\bas\s+(\$(?:[a-zA-Z_]\w*)?\$)([\s\S]*?)\1",tail,re.I)
                    if body:
                        fingerprint=hashlib.sha256(re.sub(r"\s+"," ",body.group(2).strip()).encode()).hexdigest()
                        print("HARDENING_HELPER_SOURCE",json.dumps({**where,"signature":key,"name":name,"fingerprint":fingerprint}))

                previous=catalog.get(key)
                if previous and replace_:
                    pnames,pdefs,pwhere=previous
                    name_changes=[(x,y) for x,y in zip(pnames,names) if x and y and x!=y]
                    dropped=[j+1 for j,(x,y) in enumerate(zip(pdefs,defs)) if x is not None and y is None]
                    if name_changes or dropped:
                        hazards.append({**where,"kind":"function-replace-signature","function":key,"renames":name_changes,"dropped_defaults":dropped,"previous":pwhere["path"]})
                catalog[key]=(names,defs,where)
                if re.search(r"security\s+definer",tail,re.I):
                    file_map[-1]["security"]["definer"]+=1
                    if not re.search(r"set\s+search_path",tail,re.I):
                        hazards.append({**where,"kind":"definer-search-path-review","function":key})
            else:
                d=re.match(rf"drop function (?:if exists )?({ident})\s*\(([^\)]*)\)",s,re.I)
                if d:
                    k=qname(clean(d.group(1)))+"("+",".join(t.strip().lower() for t in d.group(2).split(","))+")"
                    catalog.pop(k,None)
            tbl=re.match(rf"create\s+(?:unlogged\s+)?table\s+(?:if\s+not\s+exists\s+)?({ident})\s*\(([\s\S]*)\)",s,re.I)
            if tbl:
                name=qname(clean(tbl.group(1)));relations[name].append(where)
                for part in split_sql(tbl.group(2),","):
                    if not re.match(r"^(constraint|primary|check|unique|foreign)\b",part,re.I):
                        c=re.match(r'("[^"]+"|[a-z_]\w*)\s',part,re.I)
                        if c:columns[name].add(clean(c.group(1)))
            alt=re.match(rf"alter\s+table\s+(?:if exists\s+)?(?:only\s+)?({ident})\b",s,re.I)
            if alt:
                name=qname(clean(alt.group(1)))
                for col in re.findall(r"\badd\s+column\s+(?:if not exists\s+)?([a-z_]\w*)",s,re.I):columns[name].add(col.lower())
            ext=re.match(r"create\s+extension\s+(?:if not exists\s+)?([a-z_]\w*)",s,re.I)
            if ext: extension_providers[ext.group(1).lower()].append(where)
            if ext: hazards.append({**where,"kind":"extension-order","name":ext.group(1).lower(),"schema_explicit":bool(re.search(r"\bschema\b",s,re.I))})
            for label,pat in (("grants",r"^(grant|revoke)\b"),("policies",r"^(create|drop|alter)\s+policy\b"),("rls",r"^alter\s+table.*(?:row level security)",),("triggers",r"^(create|drop|alter)\s+(constraint\s+)?trigger\b")):
                if re.search(pat,low,re.S):file_map[-1]["security"][label]+=1
            if re.search(r"(?:\bcron[.](?:un)?schedule\b|\bnet[.]http\w*\b|\b(?:extensions[.])?http_(?:get|post|put|delete)\b|\bvault[.]|\bcopy\s.*program\b)",low,re.I|re.S):
                hazards.append({**where,"kind":"external-effect-review","top_level_or_do":not bool(m)})
            alter_function=re.match(rf"alter\s+function\s+({ident})\s*\(([^)]*)\)([\s\S]*)",s,re.I)
            if alter_function:
                original=qname(clean(alter_function.group(1)))
                edges.append({**where,"kind":"required-alter-function","target":original,"args":alter_function.group(2)})
                moved=re.match(r"\s*set\s+schema\s+([a-z_]\w*)",alter_function.group(3),re.I)
                if moved:
                    new=moved.group(1).lower()+"."+original.split(".")[-1]
                    anchors[new].append({**where,"schema_move_from":original})
            for target in set(re.findall(r"\bextensions\.([a-z_]\w*)\b",s,re.I)):
                known={"unaccent":"unaccent","gin_trgm_ops":"pg_trgm","similarity":"pg_trgm","http_get":"http","http_post":"http","http_response":"http","digest":"pgcrypto","gen_random_uuid":"pgcrypto"}
                if target in known and not any(v["order"]<=order for v in extension_providers.get(known[target],[])):
                    hazards.append({**where,"kind":"extension-reference-before-explicit-provider","name":known[target],"identifier":target})
            for target in set(re.findall(r"'((?:public|private)\.[a-z_]\w*)\([^']*\)'::regprocedure",s,re.I)):
                edges.append({**where,"kind":"required-regprocedure","target":target.lower()})
            for target in set(re.findall(r"\b(?:from|join|references)\s+((?:public|private)\.[a-z_]\w*)\b",s,re.I)):
                if re.search(r"\b(?:create\s+or\s+replace\s+view|references\s+|create\s+policy)\b",s,re.I):edges.append({**where,"kind":"required-relation-candidate","target":target.lower()})
            if re.match(r"create\s+(?:unique\s+)?index",s,re.I):
                item=re.search(rf"\bon\s+({ident})\s*\(([\w,\s]+)\)",s,re.I)
                if item:
                    name=qname(clean(item.group(1))); needed={p.strip().split()[0].lower() for p in item.group(2).split(",") if p.strip()}
                    if name in columns and columns[name] and needed-columns[name]:
                        hazards.append({**where,"kind":"possible-index-before-column","table":name,"missing":sorted(needed-columns[name])})
    for e in edges:
        seen=(anchors if e["kind"] in {"required-regprocedure","required-alter-function"} else relations).get(e["target"],[])
        applicable=[a for a in seen if a["order"]<e["order"] or (a["order"]==e["order"] and a["statement"]<e["statement"])]
        if not applicable or all(a["harness"]=="excluded-by-harness-regex" for a in applicable):
            hazards.append({**e,"candidate_providers":[a["path"] for a in seen][:14],"provider_status":"later-or-excluded" if seen else "unresolved"})
    rem=[h for h in hazards if h["remaining"]]
    results={"purpose":"static triage; false positives/negatives expected; no SQL executed","files":file_map,"remaining_findings":rem,"all_findings":hazards,"provider_edges":edges}
    (out/"inventory.json").write_text(json.dumps(results,indent=2))
    kinds=collections.Counter(h["kind"] for h in rem)
    (out/"summary.txt").write_text(f"FILES={len(file_map)} REMAINING={sum(p['after_frontier'] for p in file_map)}\n"+json.dumps(kinds,sort_keys=True)+"\n")
    print((out/"summary.txt").read_text(),end="")
    for h in rem:
        if h["kind"] in {"function-replace-signature","extension-order","external-effect-review","required-regprocedure","required-alter-function","required-relation-candidate","parser-unresolved","possible-index-before-column"}:
            print(json.dumps(h,sort_keys=True))
if __name__=="__main__":main()
