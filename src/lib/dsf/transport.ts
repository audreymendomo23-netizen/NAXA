// DGI DSF: documented calls only. No guessed submit endpoint.
export type DsfCredentials={username:string;password:string};
export type DsfType="dsf"|"dsfstp"|"obnlpda";
const origin="https://tasserver.dgi.cm/api/v1";
export class DsfError extends Error {constructor(public readonly code:string,public readonly status:number){super(code)}}
export function validateSelection(year:unknown,type:unknown):{year:number;type:DsfType}{
 if(typeof year!=="number"||!Number.isInteger(year)||year<2000||year>2100||typeof type!=="string"||!["dsf","dsfstp","obnlpda"].includes(type))throw new DsfError("DSF_SELECTION_INVALID",400);
 return {year,type:type as DsfType};
}
export function validateCredentials(v:unknown):DsfCredentials{
 if(!v||typeof v!=="object")throw new DsfError("DSF_CREDENTIALS_INVALID",400);
 const {username,password}=v as Record<string,unknown>;
 if(typeof username!=="string"||!username.trim()||username.length>200||typeof password!=="string"||!password.length||password.length>512)throw new DsfError("DSF_CREDENTIALS_INVALID",400);
 return {username:username.trim(),password};
}
const code=(n:number)=>({401:"DSF_AUTH_REJECTED",404:"DSF_NOT_FOUND",409:"DSF_ALREADY_EXISTS",415:"DSF_UNSUPPORTED",429:"DSF_RATE_LIMITED"} as Record<number,string>)[n]??"DSF_UPSTREAM_ERROR";
const id=(v:string)=>{if(!/^[a-zA-Z0-9_-]{1,128}$/.test(v))throw new DsfError("DSF_ID_INVALID",400);return v};
export class DsfTransport{
 constructor(private readonly fetcher:typeof fetch=fetch){}
 private async request(method:string,path:string,token?:string,body?:unknown):Promise<Record<string,unknown>>{
  const read=method==="GET"||path==="/auth";
  let r:Response;
  try{r=await this.fetcher(origin+path,{method,redirect:"error",cache:"no-store",signal:AbortSignal.timeout(15000),headers:{"Content-Type":"application/json",Accept:"application/json",...(token?{Authorization:"Bearer "+token}:{})},...(body===undefined?{}:{body:JSON.stringify(body)})})}
  catch{throw new DsfError(read?"DSF_TRANSPORT_UNAVAILABLE":"DSF_MUTATION_UNKNOWN_RECONCILE",503)}
  if(!r.ok)throw new DsfError(!read&&r.status>=500?"DSF_MUTATION_UNKNOWN_RECONCILE":code(r.status),r.status===409?409:r.status===429?429:r.status>=500?503:422);
  let data:Record<string,unknown>;
  try{const reader=r.body?.getReader();if(!reader)throw Error();const decoder=new TextDecoder();let size=0,s="";while(true){const part=await reader.read();if(part.done)break;size+=part.value.byteLength;if(size>2000000){await reader.cancel();throw Error()}s+=decoder.decode(part.value,{stream:true})}data=JSON.parse(s+decoder.decode());if(!data||typeof data!=="object"||Array.isArray(data))throw Error()}
  catch{throw new DsfError(read?"DSF_RESPONSE_INVALID":"DSF_MUTATION_UNKNOWN_RECONCILE",502)}
  if(typeof data.errorCode==="number")throw new DsfError(code(data.errorCode),data.errorCode===409?409:422);
  return data;
 }
 async login(credentials:DsfCredentials){const r=await this.request("POST","/auth",undefined,validateCredentials(credentials));if(typeof r.token!=="string"||r.token.length>8192||!/^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$/.test(r.token))throw new DsfError("DSF_RESPONSE_INVALID",502);return r.token}
 async list(token:string,year?:number,type?:DsfType){let path="/process";if(year!==undefined){validateSelection(year,type??"dsf");path+="/"+year;if(type)path+="/"+type}else if(type)throw new DsfError("DSF_SELECTION_INVALID",400);const r=await this.request("GET",path,token);if(!Array.isArray(r.records)||!Number.isSafeInteger(r.total)||Number(r.total)<r.records.length)throw new DsfError("DSF_RESPONSE_INVALID",502);return {total:Number(r.total),records:r.records as unknown[]}}
 // Isolated qualification only: route must not expose mutations without proof of ownership and draft state.
 async create(token:string,year:number,type:DsfType){validateSelection(year,type);const r=await this.request("POST","/process/"+year+"/"+type,token);if(r.action!=="CREATE_DECLARATION"||r.status!=="OK"||typeof r.id!=="string")throw new DsfError("DSF_MUTATION_UNKNOWN_RECONCILE",502);return {id:id(r.id)}}
 async deleteDraft(token:string,declarationId:string){const r=await this.request("DELETE","/process",token,{id:id(declarationId)});if(r.action!=="DELETE_PROCESS"||r.status!=="OK")throw new DsfError("DSF_MUTATION_UNKNOWN_RECONCILE",502)}
 async patchPage(token:string,declarationId:string,page:string,data:Record<string,unknown>){if(!data||!Object.keys(data).length)throw new DsfError("DSF_PAGE_INVALID",400);const r=await this.request("PATCH","/process/"+id(declarationId)+"/"+id(page),token,data);if(!["ADD_PAGE_DATA","UPDATE_PAGE_DATA"].includes(String(r.action))||r.status!=="OK")throw new DsfError("DSF_MUTATION_UNKNOWN_RECONCILE",502)}
}
