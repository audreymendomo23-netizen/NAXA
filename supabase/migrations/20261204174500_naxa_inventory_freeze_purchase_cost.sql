-- Freeze the pharmacy/product purchase cost on new inventory lines.
-- Keep the effective function body, role gates, owner and grants.
-- An unfamiliar definition aborts the entire DO statement. No historical backfill.
do $patch$
declare v_sql text; v_old text; v_new text; v_sig text; v_i integer; v_patched integer;
 v_signatures text[] := array['public.gestionnaire_stock_inventaire_demarrer(uuid,public.inventaire_type,text)','public.gestionnaire_stock_inventaire_ajouter_produit(uuid,uuid)'];
 v_olds text[] := array[
$anchor$v_lot_total integer;$anchor$,
$anchor$for v_stock in select s.produit_id,s.quantite from public.stocks s where s.pharmacie_id=p_pharmacie order by s.produit_id loop$anchor$,
$anchor$insert into public.inventaire_lignes(inventaire_id,produit_id,lot_id,quantite_theorique) select v_inv,v_stock.produit_id,sl.id,sl.quantite from public.stocks_lots sl where sl.id=v_lot.id;$anchor$,
$anchor$insert into public.inventaire_lignes(inventaire_id,produit_id,lot_id,quantite_theorique) values(v_inv,v_stock.produit_id,null,v_stock.quantite);$anchor$,
$anchor$v_count integer:=0; v_lot record;$anchor$,
$anchor$raise exception 'Cette référence est déjà présente dans l’inventaire';
 end if;$anchor$,
$anchor$insert into public.inventaire_lignes(inventaire_id,produit_id,lot_id,quantite_theorique) select p_inventaire,p_produit,sl.id,sl.quantite from public.stocks_lots sl where sl.id=v_lot.id;$anchor$,
$anchor$insert into public.inventaire_lignes(inventaire_id,produit_id,lot_id,quantite_theorique) values(p_inventaire,p_produit,null,v_quantite);$anchor$
 ];
 v_news text[] := array[
$anchor$v_lot_total integer; v_cout integer;$anchor$,
$anchor$for v_stock in select s.produit_id,s.quantite from public.stocks s where s.pharmacie_id=p_pharmacie order by s.produit_id loop
   select coalesce((select sc.cout_unitaire from public.stocks_couts sc where sc.pharmacie_id=p_pharmacie and sc.produit_id=v_stock.produit_id),0) into v_cout;$anchor$,
$anchor$insert into public.inventaire_lignes(inventaire_id,produit_id,lot_id,quantite_theorique,cout_unitaire) select v_inv,v_stock.produit_id,sl.id,sl.quantite,v_cout from public.stocks_lots sl where sl.id=v_lot.id;$anchor$,
$anchor$insert into public.inventaire_lignes(inventaire_id,produit_id,lot_id,quantite_theorique,cout_unitaire) values(v_inv,v_stock.produit_id,null,v_stock.quantite,v_cout);$anchor$,
$anchor$v_count integer:=0; v_lot record; v_cout integer;$anchor$,
$anchor$raise exception 'Cette référence est déjà présente dans l’inventaire';
 end if;
 select coalesce((select sc.cout_unitaire from public.stocks_couts sc where sc.pharmacie_id=v_pharmacie and sc.produit_id=p_produit),0) into v_cout;$anchor$,
$anchor$insert into public.inventaire_lignes(inventaire_id,produit_id,lot_id,quantite_theorique,cout_unitaire) select p_inventaire,p_produit,sl.id,sl.quantite,v_cout from public.stocks_lots sl where sl.id=v_lot.id;$anchor$,
$anchor$insert into public.inventaire_lignes(inventaire_id,produit_id,lot_id,quantite_theorique,cout_unitaire) values(p_inventaire,p_produit,null,v_quantite,v_cout);$anchor$
 ];
begin
 for j in 1..2 loop
  v_sig:=v_signatures[j];
  v_sql:=pg_catalog.pg_get_functiondef(v_sig::regprocedure);
  if position('public.naxa_business_function(v_user)' in v_sql)=0 then raise exception 'Garde active 298 absente : %',v_sig; end if;
  -- Re-entry is safe only when all four complete anchors already match.
  v_patched:=0;
  for v_i in (j-1)*4+1..j*4 loop
   if (length(v_sql)-length(replace(v_sql,v_news[v_i],'')))=length(v_news[v_i]) then
    v_patched:=v_patched+1;
   end if;
  end loop;
  if v_patched=4 then continue; end if;
  if v_patched<>0 then raise exception 'Définition partiellement valorisée : %',v_sig; end if;
  for v_i in (j-1)*4+1..j*4 loop
   v_old:=v_olds[v_i]; v_new:=v_news[v_i];
   if position(v_old in v_sql)=0 or (length(v_sql)-length(replace(v_sql,v_old,'')))<>length(v_old) then raise exception 'Ancre de correction non unique : % / %',v_sig,v_i; end if;
   v_sql:=replace(v_sql,v_old,v_new);
  end loop;
  execute v_sql;
 end loop;
end;
$patch$;
