const http=require('node:http');
const owner="11111111-1111-4111-8111-111111111111", other="22222222-2222-4222-8222-222222222222", result="33333333-3333-4333-8333-333333333333",center="44444444-4444-4444-8444-444444444444",pdf="55555555-5555-4555-8555-555555555555",png="66666666-6666-4666-8666-666666666666";
function makePdf(){
 const objects=['<< /Type /Catalog /Pages 2 0 R >>','<< /Type /Pages /Kids [3 0 R] /Count 1 >>','<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 100] /Contents 4 0 R /Resources << >> >>','<< /Length 15 >>\nstream\n0 0 1 rg\n0 0 m\nendstream'];
 let data='%PDF-1.4\n';const offsets=[0];
 objects.forEach((body,i)=>{offsets.push(Buffer.byteLength(data));data+=(i+1)+' 0 obj\n'+body+'\nendobj\n';});
 const x=Buffer.byteLength(data);data+='xref\n0 5\n0000000000 65535 f \n'+offsets.slice(1).map(n=>String(n).padStart(10,'0')+' 00000 n \n').join('')+'trailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n'+x+'\n%%EOF\n';
 return Buffer.from(data);
}
function makePng(){
 const zlib=require('node:zlib');
 function chunk(name,data){
  const content=Buffer.concat([Buffer.from(name),data]);let crc=0xffffffff;
  for(const byte of content){crc^=byte;for(let bit=0;bit<8;bit++)crc=(crc>>>1)^((crc&1)?0xedb88320:0);}
  const len=Buffer.alloc(4),sum=Buffer.alloc(4);len.writeUInt32BE(data.length);sum.writeUInt32BE((~crc)>>>0);
  return Buffer.concat([len,content,sum]);
 }
 const meta=Buffer.alloc(13);meta.writeUInt32BE(96,0);meta.writeUInt32BE(64,4);meta[8]=8;meta[9]=2;
 const raster=Buffer.alloc((1+96*3)*64);
 for(let y=0;y<64;y++)for(let x=0;x<96;x++){const i=y*(1+96*3)+1+x*3;raster[i]=42;raster[i+1]=126;raster[i+2]=220;}
 return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',meta),
   chunk('IDAT',zlib.deflateSync(raster)),chunk('IEND',Buffer.alloc(0))]);
}
const contents={[pdf]:makePdf(),[png]:makePng()};
const files=[pdf,png].map((id,n)=>({id,result_id:result,center_id:center,
 storage_path:center+'/'+result+'/'+id+'_fictif.'+(n?'png':'pdf'),file_name:'Pièce fictive '+(n?'PNG':'PDF'),content_type:n?'image/png':'application/pdf',size_bytes:contents[id].length}));
let state="validated", publicWrites=0; let audit=0; const downloads=[]; const stages=[];
http.createServer(async(req,res)=>{
 res.setHeader('Connection','close');
 const u=new URL(req.url,'http://localhost');
 const json=(status,x)=>{res.writeHead(status,{'Content-Type':'application/json'});res.end(JSON.stringify(x));};
 if(u.pathname==='/health')return json(200,{ok:true});
 if(u.pathname==='/test-proof')return json(200,{audit,downloads,stages,state,publicWrites});
 const token=req.headers.authorization;
 const professional={ 'Bearer fixture-pro':["88888888-8888-4888-8888-888888888888","biologiste",center],
  'Bearer fixture-away':["99999999-9999-4999-8999-999999999999","biologiste","aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"],
  'Bearer fixture-role':["bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb","accueil",center]}[token];
 if(professional){
  const [id,role,site]=professional;
  if(u.pathname==='/auth/v1/user')return json(200,{id});
  if(u.pathname==='/rest/v1/profiles')return json(200,{actif:true});
  if(u.pathname==='/rest/v1/exam_staff_assignments')return json(200,u.searchParams.get('center_id')==='eq.'+site?[{center_id:site,role_key:role,active_role:true,is_active:true}]:[]);
  if(u.pathname==='/rest/v1/exam_centers')return json(200,{id:site,status:"active"});
  if(u.pathname==='/rest/v1/exam_results'&&site===center&&role==="biologiste") {
    if(req.method==="GET")return json(200,[{id:result,status:state}]);
    const b=[];for await(const c of req)b.push(c);
    if(req.method!=="PATCH"||state!=="validated"||u.searchParams.get("status")!=="eq.validated"||u.searchParams.get("center_id")!=="eq."+center||u.searchParams.get("id")!=="eq."+result||JSON.parse(Buffer.concat(b)).status!=="published")return json(403,{error:"fixture denied"});
    state="published";publicWrites++;return json(200,[]);
  }
  return json(403,{error:"fixture denied"});
 }
 const user=token==='Bearer fixture-owner'?owner:token==='Bearer fixture-other'?other:null;
 if(!user)return json(401,{error:'AUTH_INVALID'});
 if(u.pathname==='/api/v1/auth/session')return json(200,{user:{id:user},profile:{active:true,ageVerified:true,role:'client',activeRole:'client',activeWorkspace:'client'}});
 if(u.pathname==='/rest/v1/exam_result_files')stages.push('metadata-'+(u.searchParams.get('id')==='eq.'+png?'png':'other')+'-'+(user===owner?'owner':'other'));
 if(u.pathname==='/rest/v1/exam_result_files')return json(200,user===owner&&state==="published"?files.filter(f=>u.searchParams.get('id')==='eq.'+f.id):[]);
 if(u.pathname==='/rest/v1/exam_results')stages.push('result-'+(user===owner?'owner':'other'));
 if(u.pathname==='/rest/v1/exam_results')return json(200,user!==owner||state!=="published"?[]:[{id:result,center_id:center,client_id:owner,status:'published',title:'Résultat fictif',published_at:'2026-12-19T11:20:00Z',exam_result_contents:null,exam_result_files:files.map(({id,file_name})=>({id,file_name}))}]);
 if(u.pathname==='/rest/v1/exam_result_access_log' && req.method==='POST'){
  if(user!==owner)return json(403,{error:'refus'});
  const b=[];for await(const c of req)b.push(c);
  const doc=JSON.parse(Buffer.concat(b));if(doc.actor_id!==owner||doc.center_id!==center||doc.result_id!==result||doc.action_key!=='download')return json(403,{error:'refus'});
  audit++;return json(201,{ok:true});
 }
 const f=files.find(f=>u.pathname==='/storage/v1/object/authenticated/exam-results/'+f.storage_path);
 if(f&&user===owner&&state==="published"){
  if(audit<=downloads.length)return json(403,{error:'audit requis'});
  downloads.push(f.content_type);res.writeHead(200,{'Content-Type':f.content_type,'Content-Length':f.size_bytes});return res.end(contents[f.id]);
 }
 return json(404,{error:'non disponible'});
}).listen(3000,'0.0.0.0');
