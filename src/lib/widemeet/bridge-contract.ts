import { createHmac, randomUUID } from "node:crypto";
export const TARGET="https://idupfjbkwjcavyisxteo.supabase.co/functions/v1/widemeet-auth/central-federated";
export const UUID=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
export const ADMIN_ACTIONS=new Set(["capabilities","overview","agent-list"]);
export const AGENT_PERMISSIONS={capabilities:"queue_view","support-queue":"queue_view","support-claim":"queue_view","support-read":"ticket_view_assigned","support-reply":"ticket_reply","support-close":"ticket_assign","support-release":"ticket_assign"} as const;
export function agentPermission(action:string){return Object.prototype.hasOwnProperty.call(AGENT_PERMISSIONS,action)?AGENT_PERMISSIONS[action as keyof typeof AGENT_PERMISSIONS]:null}
export function signBridge(secret:string,role:"admin"|"agent",user:string,session:string,exp:number,action:string,data:Record<string,unknown>,now=Date.now()){
 if(secret.length<32||!UUID.test(user)||!UUID.test(session)||!Number.isSafeInteger(exp)||exp<=now||!(role==="admin"?ADMIN_ACTIONS.has(action):agentPermission(action)))throw new Error("BRIDGE_DENIED");
 const body=JSON.stringify({app_id:"WIDEMEET",audience:"widemeet-central-v1",legacy_user:user,legacy_session:session,role,exp,issued:now,nonce:randomUUID(),action,data});
 return {body,signature:createHmac("sha256",secret).update(body,"utf8").digest("hex")};
}
