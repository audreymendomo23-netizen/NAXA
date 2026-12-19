import { invitationApi } from "@/lib/invitations/http";
export const dynamic="force-dynamic";
export const POST=(request:Request)=>invitationApi(request,"accept");
