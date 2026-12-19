const http=require('node:http');
const pending=new Map(),rows=new Map();
const owner='41c7c975-bf55-4c52-92ff-daa252cc262d',ph='8fff324a-70e5-4898-baa4-37563c072996',id='8807c044-da82-4b6d-8959-e2ac6ff4b174';
const scope={ 'fixture-owner':owner,'fixture-other':'2ec51069-ebd4-4db4-8df5-50700ea962f5' };
http.createServer(async(req,res)=>{
 const send=(status,value)=>{res.writeHead(status,{'content-type':'application/json'});res.end(JSON.stringify(value));};
 const user=scope[req.headers.authorization?.replace(/^Bearer /,'')];
 if(!user)return send(403,{message:'fixture: patient role required'});
 const chunks=[];for await(const chunk of req)chunks.push(chunk);
 const raw=Buffer.concat(chunks);const url=new URL(req.url,'http://127.0.0.1');
 const prefix='/storage/v1/object/naxa-client-prescriptions/';
 if (url.pathname.startsWith(prefix) && req.method==='POST') {
  const path=url.pathname.slice(prefix.length);
  if(!path.startsWith(user+'/'+ph+'/')||req.headers['x-upsert']!=='false'||req.headers['content-type']!=='application/pdf'||!raw.subarray(0,5).equals(Buffer.from('%PDF-')))return send(403,{message:'fixture: private file required'});
  pending.set(path,user);return send(200,{Key:path});
 }
 if (url.pathname==='/rest/v1/rpc/naxa_client_soumettre_ordonnance' && req.method==='POST'){
  const body=JSON.parse(raw);
  if(body.p_pharmacie!==ph||body.p_note!=='note de recette'||pending.get(body.p_document_path)!==user)return send(403,{message:'fixture: own private file required'});
  rows.set(user,[{id,pharmacie_id:ph,pharmacie_nom:'Pharmacie fictive',document_ref:body.p_document_path,statut:'en_attente'}]);
  return send(200,id);
 }
 if(url.pathname==='/rest/v1/rpc/naxa_client_mes_ordonnances')return send(200,rows.get(user)||[]);
 return send(404,{message:'fixture: unknown path'});
}).listen(18741,'127.0.0.1');
