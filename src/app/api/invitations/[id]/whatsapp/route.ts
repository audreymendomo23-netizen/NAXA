import { invitationApi } from "@/lib/invitations/http";
export const dynamic="force-dynamic";
export async function POST(request:Request,{params}:{params:Promise<{id:string}>}) {
  return invitationApi(request,"whatsapp",(await params).id);
}
