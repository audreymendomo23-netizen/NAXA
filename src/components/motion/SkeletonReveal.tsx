"use client";
import type { ReactNode } from "react";
import styles from "./motion.module.css";

export function SkeletonReveal({ pending, reveal, label, children }: {
  pending: boolean; reveal: boolean; label: string; children: ReactNode;
}) {
  if (!pending) return <div className={reveal ? styles.reveal : undefined}>{children}</div>;
  return <div className={styles.skeletonFrame} aria-busy="true">
    <p role="status" className="sr-only">{label}</p>
    <div className={styles.skeletonBlocks} aria-hidden="true">
      <div className={styles.skeletonCard}>
        <span className={styles.skeletonLine}/>
        <span className={styles.skeletonLine}/>
        <span className={styles.skeletonLine}/>
      </div>
    </div>
  </div>;
}
