"use client";
import { useEffect, useRef, useState } from "react";
import styles from "./motion.module.css";

export function HoldToConfirmButton({ onConfirm, label, directLabel, question, animate = false }: {
  onConfirm: () => void; label: string; directLabel: string; question: string; animate?: boolean;
}) {
  const [holding,setHolding] = useState(false);
  const source = useRef<number | "space" | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  useEffect(() => () => { if (timer.current) clearTimeout(timer.current); }, []);
  const cancel = () => {
    if (timer.current) clearTimeout(timer.current);
    timer.current = null; source.current = null; setHolding(false);
  };
  const start = (from: number | "space") => {
    if (source.current !== null) return;
    source.current = from; setHolding(true);
    timer.current = setTimeout(() => {
      cancel();
      if (typeof from === "number" && window.matchMedia("(pointer: coarse)").matches) navigator.vibrate?.(20);
      onConfirm();
    }, 1400);
  };
  return <div className="mt-6 flex flex-wrap items-center justify-center gap-2">
    <button type="button" className={styles.holdConfirm} data-holding={holding} data-motion-active={animate || undefined}
      onPointerDown={event => {
        if (event.button !== 0 || !event.isPrimary) return;
        event.currentTarget.setPointerCapture(event.pointerId);
        start(event.pointerId);
      }}
      onPointerMove={event => {
        if (source.current !== event.pointerId) return;
        const r = event.currentTarget.getBoundingClientRect();
        if (event.clientX < r.left || event.clientX > r.right || event.clientY < r.top || event.clientY > r.bottom) cancel();
      }}
      onPointerUp={cancel} onPointerCancel={cancel} onLostPointerCapture={cancel} onBlur={cancel}
      onContextMenu={event => event.preventDefault()}
      onKeyDown={event => {
        if (event.key === " ") { event.preventDefault(); if (!event.repeat) start("space"); }
        if (event.key === "Escape") cancel();
      }}
      onKeyUp={event => { if (event.key === " ") { event.preventDefault(); cancel(); } }}
      onClick={event => { if (event.detail === 0 && !holding && window.confirm(question)) onConfirm(); }}>
      <span aria-hidden="true" className={styles.holdFill}/><span className={styles.holdText}>{label}</span>
    </button>
    <button type="button" className="min-h-11 px-3 underline" onClick={() => { cancel(); if (window.confirm(question)) onConfirm(); }}>{directLabel}</button>
  </div>;
}
