# Definition-only preload: no bucket setup, ingestion, payment, or business side effects.
from pathlib import Path
import re,sys
source, dest=map(Path,sys.argv[1:])
sql=source.read_text()
i=sql.index("create table if not exists public.abonnement_promoteur_reglements (")
j=sql.index("insert into storage.buckets",i)
table=sql[i:j].strip()
assert "enable row level security;" in table and "revoke all on public.abonnement_promoteur_reglements from anon, authenticated;" in table
assert all(not re.match(r"^[ \t]*(insert|delete|update|select|do|perform)\b",line,re.I) for line in table.splitlines())
blocks=[table]
for name in ("admin_confirmer_reglement_promoteur","admin_enregistrer_reglement_promoteur"):
    func=re.findall(r"^create or replace function public\."+name+r"\([\s\S]*?^end[ \t]*\$\$;",sql,re.I|re.M)
    if not func:
        func=re.findall(r"^create or replace function public\."+name+r"\([\s\S]*?^\$\$;",sql,re.I|re.M)
    assert len(func)==1 and "where id=p_admin and role::text='admin' and actif=true" in func[0] and func[0].count("create or replace function")==1
    acl=[s for s in sql.splitlines() if re.fullmatch(r"(?:revoke all|grant execute) on function public\."+name+r"\([^;]*;",s,re.I)]
    assert len(acl)==2 and "from public,anon,authenticated" in acl[0] and "to service_role" in acl[1]
    blocks.extend(func+acl)
dest.write_text("begin;\n"+"\n".join(blocks)+"\ncommit;\n")
