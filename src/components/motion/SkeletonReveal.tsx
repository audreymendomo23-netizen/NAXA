"use client";
import type { ReactNode } from "react";
import styles from "./motion.module.css";

export function SkeletonReveal({ pending, reveal, label, variant = "card", animate = false, children }: {
  pending: boolean; reveal: boolean; label: string; variant?: "card" | "threads" | "grid"; children: ReactNode; animate?: boolean;
}) {
  if (!pending) return <div className={reveal ? styles.reveal : undefined}>{children}</div>;
  return <div className={styles.skeletonFrame} aria-busy="true" data-motion-active={animate || undefined}>
    <p role="status" className="sr-only">{label}</p>
    <div className={styles.skeletonBlocks} aria-hidden="true" data-layout={variant}>
      {Array.from({ length: variant === "threads" ? 3 : variant === "grid" ? 2 : 1 }, (_, index) => (
        <div key={index} className={styles.skeletonCard}>
          {variant === "threads" && <span className={styles.skeletonAvatar}/>}
          {variant === "grid" && <span className={styles.skeletonPhoto}/>}
          <div className={styles.skeletonText}>
            <span className={styles.skeletonLine}/>
            <span className={styles.skeletonLine}/>
            <span className={styles.skeletonLine}/>
          </div>
        </div>
      ))}
    </div>
  </div>;
}
