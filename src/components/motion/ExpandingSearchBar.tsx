"use client";
import { useId } from "react";
import type { ComponentPropsWithoutRef, ReactNode } from "react";
import styles from "./motion.module.css";

export function ExpandingSearchBar({ className, children, open, onToggle, triggerRef, triggerLabel, icon, suggestions, ...props }: ComponentPropsWithoutRef<"form"> & {
  open: boolean;
  onToggle: () => void;
  triggerRef: React.Ref<HTMLButtonElement>;
  triggerLabel: string;
  icon: ReactNode;
  suggestions?: ReactNode;
}) {
  const id = useId();
  return <>
    <button ref={triggerRef} type="button" aria-label={triggerLabel} aria-controls={id} aria-expanded={open}
      onClick={onToggle} data-naxa-client-search
      className="flex min-h-11 min-w-11 items-center justify-center rounded-full bg-white/10 text-white hover:bg-white/20 focus-visible:outline focus-visible:outline-2 focus-visible:outline-[#FFE23D]">
      {icon}
    </button>
    <div id={id} data-naxa-client-search data-open={open} className={styles.searchPanel}
      ref={node => { if (node) node.inert = !open; }}>
      <form {...props} role="search" className={[styles.searchExpansion, className].filter(Boolean).join(" ")}>
        <span className={styles.searchLens} aria-hidden="true">{icon}</span>
        <div className={styles.searchInputs}>{children}</div>
      </form>
      {open && suggestions}
    </div>
  </>;
}
