"use client";

import Link from "next/link";
import { useEffect, useRef } from "react";
import type { ComponentProps } from "react";
import styles from "./motion.module.css";

const proximity = "(hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference)";
const clamp = (n: number, limit: number) => Math.max(-limit, Math.min(limit, n));

export function MagneticButton({ children, className, ...props }: ComponentProps<typeof Link>) {
  const target = useRef<HTMLAnchorElement>(null);
  useEffect(() => {
    const node = target.current;
    if (!node) return;
    const media = window.matchMedia(proximity);
    let frame = 0;
    let cursor: { x: number; y: number } | null = null;
    let x = 0, y = 0;
    const schedule = () => { if (!frame) frame = requestAnimationFrame(tick); };
    function tick() {
      frame = 0;
      let wantedX = 0, wantedY = 0;
      if (cursor && media.matches && !node!.matches(":focus-visible")) {
        const bounds = node!.getBoundingClientRect();
        const dx = cursor.x - (bounds.left + bounds.width / 2), dy = cursor.y - (bounds.top + bounds.height / 2);
        if (Math.hypot(dx, dy) <= 100) { wantedX = dx; wantedY = dy; }
      }
      x += (wantedX - x) * .18; y += (wantedY - y) * .18;
      if (Math.abs(wantedX - x) + Math.abs(wantedY - y) < .12) { x = wantedX; y = wantedY; }
      for (const [axis, value] of [["x", x], ["y", y]] as const) {
        node!.style.setProperty("--surface-" + axis, clamp(value * .30, 14) + "px");
        node!.style.setProperty("--label-" + axis, clamp(value * .55, 24) + "px");
        node!.style.setProperty("--shadow-" + axis, clamp(-value * .15, 8) + "px");
      }
      if (x !== wantedX || y !== wantedY) schedule();
    }
    const reset = () => { cursor = null; if (frame || x || y) schedule(); };
    const move = (event: PointerEvent) => {
      if (!media.matches || event.pointerType !== "mouse") return;
      cursor = { x: event.clientX, y: event.clientY };
      schedule();
    };
    window.addEventListener("pointermove", move, { passive: true });
    window.addEventListener("blur", reset);
    window.addEventListener("scroll", reset, { passive: true, capture: true });
    document.documentElement.addEventListener("pointerleave", reset);
    node.addEventListener("focus", reset);
    media.addEventListener("change", reset);
    return () => {
      cancelAnimationFrame(frame);
      window.removeEventListener("pointermove", move);
      window.removeEventListener("blur", reset);
      window.removeEventListener("scroll", reset, true);
      document.documentElement.removeEventListener("pointerleave", reset);
      node.removeEventListener("focus", reset);
      media.removeEventListener("change", reset);
    };
  }, []);
  return <Link {...props} ref={target} className={[className, styles.magneticTarget].filter(Boolean).join(" ")}>
    <span aria-hidden="true" className={styles.magneticSurface}/><span className={styles.magneticLabel}>{children}</span>
  </Link>;
}
