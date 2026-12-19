import type { Metadata } from "next";
import { supabaseServer } from "@/lib/supabase/server";
import AcceptAccessInvitation from "./AcceptAccessInvitation";
export const dynamic="force-dynamic";
export const metadata:Metadata={title:"Invitation d’accès · NAXA+",referrer:"no-referrer",robots:{index:false,follow:false}};
export default async function InvitationAccesPage() {
  const {data}=await supabaseServer().auth.getUser();
  return <main className="mx-auto max-w-lg space-y-4 p-5">
    <h1 className="text-2xl font-extrabold">Votre invitation NAXA+</h1>
    <AcceptAccessInvitation email={data.user?.email??null}/>
  </main>;
}
