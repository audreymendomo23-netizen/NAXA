"use client";
import Link from "next/link";
import { useEffect, useRef } from "react";
import type { ComponentProps } from "react";
import styles from "./motion.module.css";

const proximity = "(hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference)";
export function MagneticButton({ children, ...props }: ComponentProps<typeof Link>) {
  const target = useRef<HTMLAnchorElement>(null);
  const art = useRef<HTMLSpanElement>(null);
  useEffect(() => {
    const node = target.current;
    const decoration = art.current;
    if (!node || !decoration) return;
    const media = window.matchMedia(proximity);
    let frame = 0;
    let x = 0, y = 0, wantedX = 0, wantedY = 0;
    const tick = () => {
      x += (wantedX - x) * .2; y += (wantedY - y) * .2;
      if (Math.abs(wantedX-x) + Math.abs(wantedY-y) < .08) { x = wantedX; y = wantedY; }
      decoration.style.setProperty("--motion-x", x + "px");
      decoration.style.setProperty("--motion-y", y + "px");
      frame = x !== wantedX || y !== wantedY ? requestAnimationFrame(tick) : 0;
    };
    const move = (event: PointerEvent) => {
      if (!media.matches || event.pointerType !== "mouse" || node.matches(":focus-visible")) return;
      const bounds = node.getBoundingClientRect();
      const dx = event.clientX - (bounds.left + bounds.width/2), dy = event.clientY - (bounds.top + bounds.height/2);
      if (Math.hypot(dx,dy) > 100) { reset(); return; }
      wantedX = Math.max(-14, Math.min(14, dx*.30)); wantedY = Math.max(-14, Math.min(14, dy*.30));
      if (!frame) frame = requestAnimationFrame(tick);
    };
    function reset() { wantedX = wantedY = 0; if (!frame && (x || y)) frame = requestAnimationFrame(tick); }
    window.addEventListener("pointermove", move, { passive: true });
    window.addEventListener("blur", reset);
    document.documentElement.addEventListener("pointerleave", reset);
    media.addEventListener("change", reset);
    return () => { cancelAnimationFrame(frame); window.removeEventListener("pointermove", move); window.removeEventListener("blur", reset); document.documentElement.removeEventListener("pointerleave", reset); media.removeEventListener("change", reset); };
  }, []);
  return <Link {...props} ref={target}><span ref={art} className={styles.magneticArt}>{children}</span></Link>;
}
