"use client";
import { useEffect, useRef } from "react";
import type { ComponentPropsWithoutRef } from "react";
import styles from "./motion.module.css";

export function VelocityTiltSlider({ min, max, value, unit, ...props }: Omit<ComponentPropsWithoutRef<"input">, "type" | "min" | "max" | "value"> & {min: number; max: number; value: number; unit: string}) {
  const bubble = useRef<HTMLSpanElement>(null);
  const last = useRef<{ x: number; t: number; angle: number } | null>(null);
  const rest = useRef<ReturnType<typeof setTimeout> | null>(null);
  useEffect(() => () => { if (rest.current) clearTimeout(rest.current); }, []);
  const reset = () => { last.current = null; if(rest.current) clearTimeout(rest.current); bubble.current?.style.setProperty("--tilt", "0deg"); };
  const fraction = max > min ? Math.max(0, Math.min(1, (value-min)/(max-min))) : 0;
  return <span className={styles.range}>
    <span ref={bubble} className={styles.rangeBubble} aria-hidden="true" style={{ left: `clamp(30px,${fraction * 100}%,calc(100% - 30px))` }}>{value} {unit}</span>
    <input {...props} type="range" min={min} max={max} value={value} aria-valuetext={`${value} ${unit}`}
      onPointerMove={event => {
        if (!event.buttons || !bubble.current) return;
        const previous = last.current;
        const t = event.timeStamp, x = event.clientX;
        const instant = previous ? ((x - previous.x) / Math.max(8, t - previous.t)) * 22 : 0;
        const a = Math.max(-25, Math.min(25, (previous?.angle ?? 0) * .64 + instant * .36));
        last.current = { x, t, angle: a };
        bubble.current.style.setProperty("--tilt", a + "deg");
        if (rest.current) clearTimeout(rest.current);
        rest.current = setTimeout(reset, 110);
      }} onPointerUp={reset} onPointerCancel={reset} onBlur={reset} />
  </span>;
}
