import {validateCredentials,type DsfCredentials,DsfError} from "./transport";
const encoder=new TextEncoder();
const hex=(bytes:Uint8Array)=>Array.from(bytes,b=>b.toString(16).padStart(2,"0")).join("");
function unhex(value:string){const bytes=new Uint8Array(value.length/2);for(let i=0;i<bytes.length;i++)bytes[i]=parseInt(value.slice(i*2,i*2+2),16);return bytes}
async function key(secret:string|undefined){if(!secret||!/^[a-fA-F0-9]{64}$/.test(secret))throw new DsfError("DSF_VAULT_NOT_CONFIGURED",503);return crypto.subtle.importKey("raw",unhex(secret),{name:"AES-GCM"},false,["encrypt","decrypt"])}
export async function sealDsf(pharmacy:string,credentials:DsfCredentials,secret:string|undefined){
 const iv=crypto.getRandomValues(new Uint8Array(12)),k=await key(secret);
 const sealed=new Uint8Array(await crypto.subtle.encrypt({name:"AES-GCM",iv,additionalData:encoder.encode("naxa:dsf:v1:"+pharmacy),tagLength:128},k,encoder.encode(JSON.stringify(validateCredentials(credentials)))));
 return ["v1",hex(iv),hex(sealed.slice(-16)),hex(sealed.slice(0,-16))].join(".");
}
export async function openDsf(pharmacy:string,encoded:string,secret:string|undefined){
 const k=await key(secret);
 try{const [v,iv,tag,payload,...rest]=encoded.split(".");if(v!=="v1"||rest.length||!/^[a-f0-9]{24}$/.test(iv)||!/^[a-f0-9]{32}$/.test(tag)||!/^(?:[a-f0-9]{2}){1,8192}$/.test(payload))throw Error();
 const plain=await crypto.subtle.decrypt({name:"AES-GCM",iv:unhex(iv),additionalData:encoder.encode("naxa:dsf:v1:"+pharmacy),tagLength:128},k,unhex(payload+tag));
 return validateCredentials(JSON.parse(new TextDecoder().decode(plain)));
 }catch{throw new DsfError("DSF_VAULT_INVALID",503)}
}
