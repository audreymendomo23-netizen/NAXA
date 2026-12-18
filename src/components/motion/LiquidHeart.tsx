"use client";
import { useId } from "react";
import styles from "./motion.module.css";

const outline = "M12 21C10 19.5 2.5 14.2 2.5 8.8A4.8 4.8 0 0 1 12 7a4.8 4.8 0 0 1 9.5 1.8c0 5.4-7.5 10.7-9.5 12.2Z";
export function LiquidHeart({ selected }: { selected: boolean }) {
  const id = useId();
  return <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true" data-selected={selected} className={styles.liquidHeart}>
    <defs><clipPath id={id}><path d={outline}/></clipPath></defs>
    <g clipPath={`url(#${id})`}>
      <g className={styles.liquid}>
        <path className={styles.liquidWave} d="M-14 4Q-10 1-6 4T2 4T10 4T18 4T26 4T34 4T42 4V30H-14Z" fill="currentColor"/>
        <path className={styles.liquidFlat} d="M0 1H24V26H0Z" fill="currentColor"/>
      </g>
    </g>
    <path d={outline} fill="none" stroke="currentColor" strokeWidth="1.7"/>
    <path className={styles.heartHighlight} d="M6 8q.5-2.1 2.8-2.2" stroke="#fff" strokeWidth="1.3" strokeLinecap="round" fill="none"/>
  </svg>;
}
