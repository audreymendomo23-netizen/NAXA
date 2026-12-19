import { invitationApi } from "@/lib/invitations/http";
export const dynamic="force-dynamic";
export const GET=(request:Request)=>invitationApi(request,"list");
export const POST=(request:Request)=>invitationApi(request,"create");
