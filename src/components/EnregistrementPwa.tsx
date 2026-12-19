"use client";

import { useSerwist } from "@serwist/next/react";
import { useEffect } from "react";

let registration: Promise<ServiceWorkerRegistration | undefined> | null = null;

/** Enregistre le worker après le montage du client, sans précharger de page privée. */
export function EnregistrementPwa() {
  const { serwist } = useSerwist();
  useEffect(() => {
    if (!serwist || registration) return;
    registration = serwist.register({ immediate:true }).catch((error: unknown) => {
      registration = null;
      console.warn("Mode hors ligne indisponible", error);
      return undefined;
    });
  }, [serwist]);
  return null;
}
