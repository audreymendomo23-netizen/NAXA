import { DeliveryPilotReceiverQueue } from "@/components/DeliveryPilotWeb";
import { deliveryPilotConfigured } from "@/lib/delivery-pilot-web";
import { notFound } from "next/navigation";
export const dynamic="force-dynamic";
export default function Page(){if(!deliveryPilotConfigured())notFound();return <DeliveryPilotReceiverQueue/>;}
