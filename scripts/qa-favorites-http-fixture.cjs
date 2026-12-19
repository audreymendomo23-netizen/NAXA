const fs=require('node:fs'),http=require('node:http');
const [portFile,...accounts]=process.argv.slice(2), rows=new Map();
let writes=0;
const server=http.createServer(async(req,res)=>{
 const url=new URL(req.url,'http://127.0.0.1');
 const json=(code,body)=>{res.writeHead(code,{'content-type':'application/json'});res.end(JSON.stringify(body));};
 if(req.method==='GET'&&url.pathname==='/__writes')return json(200,writes);
 if(url.pathname!=='/rest/v1/favoris_client')return json(404,{});
 const subject=req.headers.authorization?.replace(/^Bearer /,'');
 if(!accounts.includes(subject))return json(403,{});
 const ref=url.searchParams.get('produit_ref')?.replace(/^eq\./,'');
 try {
   if(req.method==='POST'){
     let raw='';for await(const chunk of req)raw+=chunk;
     const row=JSON.parse(raw);
     if(row.user_id!==subject)return json(403,{});
     if(url.searchParams.get('on_conflict')!=='user_id,produit_ref')return json(400,{});
     writes++;
     const key=subject+':'+row.produit_ref;
     if(!rows.has(key))rows.set(key,row);
     return json(201,{});
   }
   if(url.searchParams.get('user_id')!=='eq.'+subject)return json(403,{});
   if(req.method==='GET')return json(200,[...rows.values()].filter(row=>row.user_id===subject&&(ref===undefined||row.produit_ref===ref)));
   if(req.method==='DELETE'&&ref)return json(200,{removed:rows.delete(subject+':'+ref)});
   return json(405,{});
 }catch(error){console.error(error);return json(500,{});}
});
server.listen(0,'127.0.0.1',()=>{fs.writeFileSync(portFile+'.tmp',String(server.address().port));fs.renameSync(portFile+'.tmp',portFile);});
