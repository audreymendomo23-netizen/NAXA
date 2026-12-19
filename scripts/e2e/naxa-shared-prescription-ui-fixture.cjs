const http=require("node:http"), https=require("node:https"), fs=require("node:fs"), pathUtil=require("node:path");
const {owner,other,pro,outsider,pharmacy,offsite,record}={"owner":"11111111-1111-4111-8111-111111111111","other":"22222222-2222-4222-8222-222222222222","pro":"33333333-3333-4333-8333-333333333333","outsider":"44444444-4444-4444-8444-444444444444","pharmacy":"55555555-5555-4555-8555-555555555555","offsite":"66666666-6666-4666-8666-666666666666","record":"77777777-7777-4777-8777-777777777777"};
function makePdf(){
 const objects=['<< /Type /Catalog /Pages 2 0 R >>','<< /Type /Pages /Kids [3 0 R] /Count 1 >>','<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents 4 0 R /Resources << >> >>','<< /Length 15 >>\nstream\n0 0 1 rg\n0 0 m\nendstream'];
 let data='%PDF-1.4\n';const offsets=[0];
 objects.forEach((body,i)=>{offsets.push(Buffer.byteLength(data));data+=(i+1)+' 0 obj\n'+body+'\nendobj\n';});
 const x=Buffer.byteLength(data);data+='xref\n0 5\n0000000000 65535 f \n'+offsets.slice(1).map(n=>String(n).padStart(10,'0')+' 00000 n \n').join('')+'trailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n'+x+'\n%%EOF\n';
 return Buffer.from(data);
}

let stored=null,row=null; const proof={upload:0,submit:0,ownerOpen:0,androidUpload:0,foreignRequests:0,invalidActor:0,history:0,acceptedRpcResponse:0,professionalOpen:0,denied:0,androidOwnerReads:0,androidOtherReads:0};
const bundle=process.argv[2];
function requestBody(req){return (async()=>{const chunks=[];for await (const b of req)chunks.push(b);return Buffer.concat(chunks);})();}
async function handler(req,res){
 // adb reverse does not reliably preserve host-side keep-alive close across picker waits.
 // One fresh TLS handshake per isolated Android fixture request; release app untouched.
 if (req.socket.encrypted) res.setHeader("Connection","close");
 const u=new URL(req.url,"http://127.0.0.1:3000"),method=req.method;
 const reply=(code,payload)=>{
   res.writeHead(code,{"Content-Type":"application/json","Cache-Control":"no-store"});
   res.end(JSON.stringify(payload));
 };
 const one=(items)=>req.headers.accept?.includes("application/vnd.pgrst.object")?items[0]??null:items;
 if(u.pathname==="/health")return reply(200,true);
 if(u.pathname==="/test-proof")return reply(200,proof);
 if(u.pathname==="/fixture.pdf") {res.writeHead(200,{"Content-Type":"application/pdf"});return res.end(makePdf());}
 if(u.pathname==="/browser.js") {res.writeHead(200,{"Content-Type":"application/javascript"});return res.end(fs.readFileSync(bundle));}
 if(u.pathname==="/browser") {res.writeHead(200,{"Content-Type":"text/html"});return res.end('<html lang="fr"><meta charset="utf-8"><div id="app"></div><script src="/browser.js"></script></html>');}
 if(u.pathname==="/storage/v1/object/sign/fixture-ticket") {
   if(u.searchParams.get("token")!=="synthetic-scoped-ticket" || !stored) return reply(403,{message:"Refus fixture"});
   proof.professionalOpen++;
   res.writeHead(200,{"Content-Type":"application/pdf","Content-Length":stored.bytes.length,"Cache-Control":"private, no-store"});
   return res.end(stored.bytes);
 }
 const actor={
   "Bearer fixture-owner":owner,"Bearer fixture-other":other,"Bearer fixture-pro":pro,"Bearer fixture-outsider":outsider,
 }[req.headers.authorization];
 if(!actor){proof.invalidActor++;return reply(401,{message:"Session requise"});}
 const download="/storage/v1/object/authenticated/naxa-client-prescriptions/";
 if(method==="GET"&&u.pathname.startsWith(download)){
   if(actor!==owner||!row||!stored||decodeURIComponent(u.pathname.slice(download.length))!==stored.path){proof.denied++;return reply(403,{message:"Refus"});}
   proof.ownerOpen++;
   res.writeHead(200,{"Content-Type":"application/pdf","Content-Length":stored.bytes.length,"Cache-Control":"private, no-store"});
   return res.end(stored.bytes);
 }
 const client=actor===owner||actor===other,activePharmacy=actor===pro?pharmacy:offsite;
 if(u.pathname==="/api/v1/auth/session")return reply(200,{user:{id:actor},profile:{active:true,ageVerified:true,role:"client",activeRole:"client",activeWorkspace:"client"}});
 if(u.pathname==="/auth/v1/user")return reply(200,{id:actor,email:"fixture@example.invalid"});
 if(u.pathname==="/rest/v1/profiles")return reply(200,one([{id:actor,actif:true,first_name:"Test"}]));
 if(u.pathname==="/rest/v1/pharmacies"){
   const ph=[{id:pharmacy,actif:true,nom:"Pharmacie fictive",ville:"Douala"},{id:offsite,actif:true,nom:"Autre pharmacie"}];
   const wanted=u.searchParams.get("id");
   return reply(200,one(wanted?ph.filter(x=>wanted==="eq."+x.id):ph.slice(0,1)));
 }
 if(u.pathname.startsWith("/rest/v1/rpc/")){
   const rpc=u.pathname.split("/").pop();
   if(rpc==="naxa_business_function")return reply(200,client?"client":"pharmacien");
   if(rpc==="naxa_active_role_pharmacy")return reply(200,client?null:activePharmacy);
   if(rpc==="pharmacien_prescriptions_recentes")return reply(200,[]);
   if(rpc==="naxa_client_mes_ordonnances"){
     proof.history++;
     if(!client)return reply(403,{message:"Refus"});
     if(req.headers["user-agent"]?.startsWith("okhttp")) {
       if(actor===owner)proof.androidOwnerReads++;else proof.androidOtherReads++;
     }
     return reply(200,actor===owner&&row?[row]:[]);
   }
   if(rpc==="naxa_client_soumettre_ordonnance"&&method==="POST"){
     const b=JSON.parse(await requestBody(req));
     if(actor!==owner||!stored||b.p_pharmacie!==pharmacy||b.p_document_path!==stored.path||row)return reply(403,{message:"Refus"});
     proof.submit++;
     row={id:record,pharmacie_id:pharmacy,pharmacie_nom:"Pharmacie fictive",client_id:owner,document_ref:stored.path,
       statut:"en_attente",source:"client",created_at:"2026-12-19T08:00:00.000Z"};
     proof.acceptedRpcResponse++;
     return reply(200,record);
   }
   return reply(404,{message:"RPC inconnue"});
 }
 if(u.pathname==="/rest/v1/prescriptions"){
   if(client)return reply(403,{message:"Refus"});
   if(activePharmacy!==pharmacy){proof.denied++;return reply(200,[]);}
   return reply(200,row&&u.searchParams.get("pharmacie_id")==="eq."+pharmacy&&u.searchParams.get("source")==="eq.client"&&u.searchParams.get("statut")==="eq.en_attente"?[row]:[]);
 }
 if(["prescription_preparations","prescription_items","consultations_pharmaceutiques","pharmacien_audit_events"]
     .map(x=>"/rest/v1/"+x).includes(u.pathname))return reply(200,[]);
 const prefix="/storage/v1/object/naxa-client-prescriptions/";
 if(method==="POST"&&u.pathname.startsWith(prefix)){
   const path=decodeURIComponent(u.pathname.slice(prefix.length));
   let bytes=await requestBody(req);
   if(req.headers['content-type']?.startsWith('multipart/form-data')) {
      const form=await new Response(bytes,{headers:{'Content-Type':req.headers['content-type']}}).formData();
      const FilePart=[...form.values()].find(x=>typeof x!=='string' && typeof x.arrayBuffer==='function');
      if(!FilePart)return reply(403,{message:'Fichier manquant'});
      bytes=Buffer.from(await FilePart.arrayBuffer());
   }
   if(actor!==owner||stored||!path.startsWith(owner+"/"+pharmacy+"/")||
     !path.endsWith(".pdf")||!bytes.equals(makePdf()))return reply(403,{message:"Fichier incorrect"});
   stored={path,bytes};proof.upload++;
   if(req.socket.encrypted&&req.headers['user-agent']?.startsWith('okhttp'))proof.androidUpload++;
   return reply(200,{Key:"naxa-client-prescriptions/"+path,Id:record});
 }
 const signed="/storage/v1/object/sign/naxa-client-prescriptions/";
 if(method==="POST"&&u.pathname.startsWith(signed)){
   const path=decodeURIComponent(u.pathname.slice(signed.length));
   if(actor!==pro||!row||path!==row.document_ref){proof.denied++;return reply(403,{message:"Refus"});}
   return reply(200,{signedURL:"/object/sign/fixture-ticket?token=synthetic-scoped-ticket"});
 }
 return reply(404,{message:"Route non prévue"});
}
http.createServer(handler).listen(3000,"127.0.0.1");
const temp=process.argv[3];
const credentials=prefix=>({key:fs.readFileSync(pathUtil.join(temp,prefix+"-leaf.key")),cert:fs.readFileSync(pathUtil.join(temp,prefix+"-leaf.pem"))});
https.createServer(credentials("rx"),handler).listen(3443,"127.0.0.1");
https.createServer(credentials("foreign"),(req,res)=>{if(req.url!=="/health-ready")proof.foreignRequests++;res.end("unexpected");}).listen(3444,"127.0.0.1");

