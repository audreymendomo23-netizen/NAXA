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
    function updateOrigin() {
      if (!button || !menu) return;
      const source = button.getBoundingClientRect();
      const target = menu.getBoundingClientRect();
      const x = source.left + source.width / 2 - target.left;
      const y = source.top + source.height / 2 - target.top;
      menu.style.transformOrigin = x + "px " + y + "px";
    }
    // Measure the untransformed panel so a resize never compounds its scale.
    const placed = () => {
      const old = menu.style.transform;
      menu.style.transform = "none";
      updateOrigin();
      menu.style.transform = old;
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
