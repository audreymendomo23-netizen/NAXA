"""Contrôles de traçabilité uniquement. Exécuter depuis la racine du dépôt."""
from pathlib import Path
from urllib.parse import unquote
import re,sys,csv,struct,zipfile
from collections import Counter

def compiled_sources(apk):
    # DEX class_def_item.source_file_idx, not a substring search in the APK.
    result=set()
    with zipfile.ZipFile(apk) as z:
        for name in z.namelist():
            if not re.fullmatch(r"classes[0-9]*[.]dex",name): continue
            data=z.read(name)
            if data[:4]!=b"dex\n": raise ValueError(name)
            def word(i): return struct.unpack_from("<I",data,i)[0]
            def string(index):
                pos=word(word(60)+4*index)
                while data[pos]&128: pos+=1
                return data[pos+1:data.index(b"\0",pos+1)]
            for i in range(word(96)):
                record=word(100)+32*i
                source=word(record+16)
                if source==0xffffffff: continue
                descriptor=string(word(word(68)+4*word(record)))
                if descriptor.startswith(b"Lcm/naxa/app/"):
                    result.add(string(source).decode("utf8","replace"))
    return result

def verify():
    registry=Path('docs/ANDROID_PARITE_20261212.md')
    actual={p.resolve() for p in Path('src/app').rglob('page.tsx')}
    web=set()
    android=set()
    routes=set()
    rows=[]
    for line in registry.read_text().splitlines():
        if not line.startswith('| [`'): continue
        route=line.split('`')[1]
        source,target=[(registry.parent/unquote(item)).resolve() for item in re.findall(r'\]\((.*?)\)',line)]
        if route in routes or source in web: raise ValueError('Doublon '+route)
        if source not in actual: raise ValueError('Page absente '+route)
        parts=source.relative_to(Path('src/app').resolve()).parts[:-1]
        path='/'+'/'.join(p for p in parts if not p.startswith('('))
        if route!=path: raise ValueError((path,route))
        if not target.is_file() or target.suffix!='.kt': raise ValueError('Cible absente '+route)
        variant=target.relative_to(Path('android/app/src').resolve()).parts[0]
        if variant not in ('main','debug'): raise ValueError('Variante inconnue '+variant)
        if 'WebView(' in target.read_text(): raise ValueError('Conteneur web à examiner '+route)
        routes.add(route)
        web.add(source)
        android.add(target)
        rows.append([route,str(target.relative_to(Path.cwd())),variant,line.split('|')[3].strip(),'Non certifiée'])
    if web!=actual or len(web)!=169: raise ValueError(('Périmètre modifié',actual-web))
    print(len(routes),'routes distinctes,',len(android),'sources Kotlin,',dict(Counter(row[2] for row in rows)))
    if len(sys.argv)>2:
        sources=compiled_sources(sys.argv[2])
        missing={p.name for p in android}-sources
        if missing: raise ValueError(("Cibles absentes du DEX debug",sorted(missing)))
        print(len(android),"fichiers représentés par des classes DEX du paquet cm.naxa.app")
    if len(sys.argv)>1:
        with Path(sys.argv[1]).open('w',encoding='utf-8-sig') as out:
            writer=csv.writer(out)
            writer.writerow(['Route','Cible','Variante','Périmètre','Parité fonctionnelle'])
            writer.writerows(rows)
if __name__=='__main__': verify()
