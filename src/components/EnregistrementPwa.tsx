"use client";

import { useEffect } from "react";

let registration: Promise<ServiceWorkerRegistration | undefined> | null = null;

/** Démarre le worker de Serwist après montage, sans mettre de page privée en cache. */
export function EnregistrementPwa() {
  useEffect(() => {
    if (process.env.NODE_ENV === "development" || !("serviceWorker" in navigator) || registration) return;
    registration = navigator.serviceWorker.register("/sw.js", { scope: "/", type: "classic" }).catch((error: unknown) => {
      registration = null;
      console.warn("Mode hors ligne indisponible", error);
      return undefined;
    });
  }, []);
  return null;
}
