"use client";
import type { ReactNode } from "react";
import styles from "./motion.module.css";

export function MorphingButton({ label, pendingLabel, pending, disabled, failed, onClick, children }: {
  label: string; pendingLabel: string; pending: boolean; disabled?: boolean; failed?: boolean; onClick: () => void; children?: ReactNode;
}) {
  return <div className={styles.morph} data-pending={pending} data-error={Boolean(failed)}>
    <button type="button" disabled={pending || disabled} onClick={onClick} aria-label={pending ? pendingLabel : undefined} className={styles.morphButton}>
      <span aria-hidden="true" className={styles.morphTrack}/><span className={styles.morphCaption}>{label}</span>
    </button>
    <span role="status" className={styles.morphStatus}>{pending ? pendingLabel : null}</span>
    {children}
  </div>;
}
