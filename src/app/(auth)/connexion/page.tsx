import type { Metadata } from "next";
import { PortailEntree } from "@/components/auth/PortailEntree";

export const metadata: Metadata = { title: "Connexion | NAXA+" };

export default function Connexion() {
  return <PortailEntree vue="connexion" />;
}
