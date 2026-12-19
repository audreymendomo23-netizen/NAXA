"use client";
import type { InputHTMLAttributes } from "react";
import styles from "./motion.module.css";

export function SquashToggle({ animate = false, ...props }: Omit<InputHTMLAttributes<HTMLInputElement>, "type" | "role"> & { animate?: boolean }) {
  return <span className={styles.toggle} data-motion-active={animate || undefined}>
    <input {...props} type="checkbox" role="switch" className="sr-only"/>
    <span aria-hidden="true" className={styles.toggleTrack}><span className={styles.toggleThumb}><span/></span></span>
  </span>;
}
