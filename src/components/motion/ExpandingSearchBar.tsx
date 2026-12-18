"use client";
import type { ComponentPropsWithoutRef } from "react";
import styles from "./motion.module.css";

export function ExpandingSearchBar({ className, children, ...props }: ComponentPropsWithoutRef<"form">) {
  return <form {...props} className={[styles.searchExpansion,className].filter(Boolean).join(" ")}>{children}</form>;
}
