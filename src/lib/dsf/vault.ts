import {createCipheriv,createDecipheriv,randomBytes} from "node:crypto";
import {validateCredentials,type DsfCredentials,DsfError} from "./transport";
function key(secret:string|undefined){if(!secret||!/^[a-fA-F0-9]{64}$/.test(secret))throw new DsfError("DSF_VAULT_NOT_CONFIGURED",503);return Buffer.from(secret,"hex")}
export function sealDsf(pharmacy:string,credentials:DsfCredentials,secret:string|undefined){
 const iv=randomBytes(12),c=createCipheriv("aes-256-gcm",key(secret),iv);c.setAAD(Buffer.from("naxa:dsf:v1:"+pharmacy));
 const payload=Buffer.concat([c.update(JSON.stringify(validateCredentials(credentials)),"utf8"),c.final()]);
 return ["v1",iv.toString("hex"),c.getAuthTag().toString("hex"),payload.toString("hex")].join(".");
}
export function openDsf(pharmacy:string,encoded:string,secret:string|undefined){
 const k=key(secret);try{const [v,iv,tag,payload,...rest]=encoded.split(".");if(v!=="v1"||rest.length||!/^[a-f0-9]{24}$/.test(iv)||!/^[a-f0-9]{32}$/.test(tag)||!/^(?:[a-f0-9]{2}){1,8192}$/.test(payload))throw Error();
 const d=createDecipheriv("aes-256-gcm",k,Buffer.from(iv,"hex"));d.setAAD(Buffer.from("naxa:dsf:v1:"+pharmacy));d.setAuthTag(Buffer.from(tag,"hex"));return validateCredentials(JSON.parse(Buffer.concat([d.update(Buffer.from(payload,"hex")),d.final()]).toString("utf8")))}catch{throw new DsfError("DSF_VAULT_INVALID",503)}
}
