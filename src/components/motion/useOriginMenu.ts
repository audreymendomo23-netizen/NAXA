"use client";
import { useCallback, useLayoutEffect, useRef } from "react";

export function useOriginMenu(open: boolean) {
  const trigger = useRef<HTMLButtonElement | null>(null);
  const panel = useRef<HTMLElement | null>(null);
  useLayoutEffect(() => {
    const button = trigger.current;
    const menu = panel.current;
    if (!button || !menu) return;
    if (!open && menu.contains(document.activeElement)) button.focus();
    menu.inert = !open;
    // Infer the unscaled origin from the painted box without writing transform:
    // forcing transform:none would interrupt a transition mid-frame.
    const placed = () => {
      const source = button.getBoundingClientRect();
      const target = menu.getBoundingClientRect();
      const computed = getComputedStyle(menu);
      const [oldX = 0, oldY = 0] = computed.transformOrigin.split(" ").map(parseFloat);
      const scale = computed.transform === "none" ? 1 : new DOMMatrixReadOnly(computed.transform).a;
      const left = target.left - oldX * (1 - scale);
      const top = target.top - oldY * (1 - scale);
      menu.style.transformOrigin = (source.left + source.width / 2 - left) + "px " + (source.top + source.height / 2 - top) + "px";
    };
    placed();
    if (!open) return;
    const resize = new ResizeObserver(placed);
    resize.observe(menu);
    resize.observe(button);
    window.addEventListener("resize", placed);
    return () => { resize.disconnect(); window.removeEventListener("resize", placed); };
  }, [open]);
  const setTrigger = useCallback((node: HTMLButtonElement | null) => { trigger.current = node; }, []);
  const setPanel = useCallback((node: HTMLElement | null) => { panel.current = node; }, []);
  return { setTrigger, setPanel };
}
