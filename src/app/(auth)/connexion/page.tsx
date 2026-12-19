import { PortailEntree } from "@/components/auth/PortailEntree";
import type { Metadata } from "next";

export const metadata: Metadata = { title: "Connexion | NAXA+" };

export default function Connexion() {
  return <PortailEntree vue="connexion" />;
}
