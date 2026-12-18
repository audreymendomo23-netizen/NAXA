"use client";
import { useLayoutEffect, useRef } from "react";
import { useReducedMotion } from "./useReducedMotion";
import styles from "./motion.module.css";

type Edges = { start: number; end: number };
const ease = (t: number) => 1 - (1 - t) ** 3;
export function SegmentedControl<T extends string>({ label, options, value, onChange, disabled = false }: {
  label: string;
  options: ReadonlyArray<{ value: T; label: string }>;
  value: T;
  disabled?: boolean;
  onChange: (value: T) => void;
}) {
  const track = useRef<HTMLDivElement>(null);
  const indicator = useRef<HTMLSpanElement>(null);
  const edges = useRef<Edges | null>(null);
  const reduced = useReducedMotion();
  useLayoutEffect(() => {
    const shell = track.current;
    const thumb = indicator.current;
    if (!shell || !thumb) return;
    let frame = 0;
    const draw = (next: Edges) => {
      edges.current = next;
      thumb.style.setProperty("--segment-start", next.start + "px");
      thumb.style.setProperty("--segment-end", next.end + "px");
    };
    const move = (animated: boolean) => {
      cancelAnimationFrame(frame);
      const selected = shell.querySelector<HTMLButtonElement>('button[aria-pressed="true"]');
      if (!selected) return;
      const outer = shell.getBoundingClientRect();
      const item = selected.getBoundingClientRect();
      const to = { start: item.left - outer.left, end: outer.right - item.right };
      const from = edges.current;
      shell.dataset.ready = "true";
      if (!from || !animated || reduced) { draw(to); return; }
      const right = to.start > from.start;
      const startTime = performance.now();
      const fast = Number(getComputedStyle(shell).getPropertyValue("--segment-fast")) || 200;
      const slow = Number(getComputedStyle(shell).getPropertyValue("--segment-slow")) || 320;
      const tick = (now: number) => {
        const t = now - startTime;
        const front = ease(Math.min(t / fast, 1));
        const back = ease(Math.max(0, Math.min((t - 50) / (slow - 50), 1)));
        draw({
          start: from.start + (to.start - from.start) * (right ? back : front),
          end: from.end + (to.end - from.end) * (right ? front : back),
        });
        if (t < slow) frame = requestAnimationFrame(tick);
      };
      frame = requestAnimationFrame(tick);
    };
    move(true);
    let previousWidth = shell.clientWidth;
    const resize = new ResizeObserver(() => {
      if (previousWidth === shell.clientWidth) return;
      previousWidth = shell.clientWidth;
      move(false);
    });
    resize.observe(shell);
    return () => { resize.disconnect(); cancelAnimationFrame(frame); };
  }, [value, reduced]);
  return <div ref={track} role="group" aria-label={label} className={styles.segment}>
    <span ref={indicator} aria-hidden="true" className={styles.segmentIndicator}/>
    {options.map(option => <button key={option.value} type="button" disabled={disabled} aria-pressed={option.value === value} onClick={() => onChange(option.value)}>{option.label}</button>)}
  </div>;
}
