# Adapt the known input shape only; preserve 296's strict assertion and replacement.
from pathlib import Path
import re, sys
m232, m296, target = map(Path,sys.argv[1:])
s232=m232.read_text()
s296=m296.read_text()
actual=re.findall(r"create or replace function public\.naxa_stock_manager_actor\(p_pharmacie uuid\)[\s\S]*?as \$f\$\n ([\s\S]*?)\n\$f\$;",s232,re.I)
assert len(actual)==1
assert "naxa_has_active_professional_assignment" in actual[0] and "naxa_scope_allows" in actual[0]
tag="v_sql:=pg_get_functiondef('public.naxa_stock_manager_actor(uuid)'::regprocedure);"
assert s296.count(tag)==1
i=s296.index(tag)+len(tag)
a=s296.index("v_old:=$old$",i)+len("v_old:=$old$")
b=s296.index("$old$;",a)
assert "public.naxa_scope_allows" in s296[a:b] and "naxa_has_active_professional_assignment" not in s296[a:b]
target.write_text(s296[:a]+actual[0]+s296[b:])
