"use client";

import { useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";

type Point = { x: number; y: number };
type Tile = { points: Point[]; depth: number; phase: number; moving: boolean; color: string; scale: number; floor: boolean };

function noise(a: number, b: number) {
  const v = Math.sin(a * 127.1 + b * 311.7) * 43758.5453;
  return v - Math.floor(v);
}

function makeTiles(width: number, height: number): Tile[] {
  const radius = Math.max(20, Math.max(width, height) / 42);
  const stepX = radius * 1.5;
  const stepY = radius * Math.sqrt(3);
  const horizon = height * .73;
  const result: Tile[] = [];
  const colors = ["#e7eaeb", "#eff1f2", "#e2e6e8", "#f4f5f5"];
  const build = (x: number, y: number, col: number, row: number, floor: boolean) => {
    const seed = noise(col + (floor ? 91 : 0), row);
    const project = (px: number, py: number): Point => {
      if (!floor) return { x: px, y: py };
      const t = py / (height - horizon);
      const scale = .48 + .78 * Math.max(0, t);
      return { x: width / 2 + (px - width / 2) * scale, y: horizon + (height - horizon) * (t * .42 + t * t * .58) };
    };
    const center = project(x,y);
    const edge = Math.abs(center.x / width - .5) > .30;
    const group = edge && noise(Math.floor(col/3), Math.floor(row/3)) > .56;
    const color = edge && seed > .988 ? "#064B2A" : edge && seed < .012 ? "#FFE33D" : colors[Math.min(3, Math.floor(seed * 4))];
    const points = Array.from({length: 6}, (_, i) => {
      const angle = i * Math.PI / 3;
      return project(x + (radius - .8) * Math.cos(angle), y + (radius - .8) * Math.sin(angle));
    });
    result.push({ points, depth: group ? 2 + seed * 7 : .7 + seed * 1.8, phase: noise(col+23,row-13)*Math.PI*2,
      moving: group && seed > .34, color, scale: floor ? .48 + .78 * Math.max(0, y/(height-horizon)) : 1, floor });
  };
  for (let col=-2; col<=Math.ceil(width/stepX)+2; col++) {
    for (let row=-2; row<=Math.ceil(horizon/stepY)+1; row++) {
      const y = row*stepY + (col%2)*stepY/2;
      if (y <= horizon + radius) build(col*stepX,y,col,row,false);
    }
  }
  const halfWidth=width / .48 / 2;
  for (let col=Math.floor((width/2-halfWidth)/stepX)-2; col<=Math.ceil((width/2+halfWidth)/stepX)+2; col++) {
    for (let row=-1; row<=Math.ceil((height-horizon)/stepY)+2; row++) {
      const y=row*stepY+(col%2)*stepY/2;
      if(y>=-radius) build(col*stepX,y,col,row,true);
    }
  }
  return result;
}

function polygon(ctx: CanvasRenderingContext2D, points: Point[], color: string) {
  ctx.beginPath(); ctx.moveTo(points[0].x, points[0].y);
  for (let i=1;i<points.length;i++) ctx.lineTo(points[i].x,points[i].y);
  ctx.closePath(); ctx.fillStyle=color; ctx.fill();
}

function paint(ctx: CanvasRenderingContext2D, tiles: Tile[], width: number, height: number, time: number, motion: boolean, dark: boolean) {
  ctx.fillStyle=dark?"#14251d":"#bfc6c9"; ctx.fillRect(0,0,width,height);
  for (const tile of tiles) {
    const depth=(tile.depth+(motion&&tile.moving ? 5*(1+Math.sin(time*.0012+tile.phase)) : 0))*tile.scale;
    const dx=tile.floor ? 0 : -depth*.30;
    const dy=-depth*(tile.floor ? .85 : .48);
    const top=tile.points.map(p=>({x:p.x+dx,y:p.y+dy}));
    // Six independent faces give a physical bevel and projected extrusion, not a flat pattern.
    for(let i=0;i<6;i++){
      const j=(i+1)%6;
      polygon(ctx,[tile.points[i],tile.points[j],top[j],top[i]],dark?(i<3?"#0d1c14":"#283a31"):(i<3?"#aab2b5":"#c9ced0"));
    }
    polygon(ctx,top,dark && tile.color!=="#064B2A" && tile.color!=="#FFE33D" ? "#24372c" : tile.color);
    ctx.beginPath(); ctx.moveTo(top[3].x,top[3].y); ctx.lineTo(top[4].x,top[4].y); ctx.lineTo(top[5].x,top[5].y);
    ctx.strokeStyle=dark?"rgba(255,255,255,.08)":"rgba(255,255,255,.65)";ctx.lineWidth=.8;ctx.stroke();
  }
  const light=ctx.createRadialGradient(width*.5,height*.43,0,width*.5,height*.43,Math.max(width,height)*.62);
  light.addColorStop(0,dark?"rgba(5,19,12,.86)":"rgba(255,255,255,.82)");light.addColorStop(.58,dark?"rgba(5,19,12,.48)":"rgba(255,255,255,.45)");light.addColorStop(1,dark?"rgba(5,19,12,.18)":"rgba(255,255,255,.10)");
  ctx.fillStyle=light;ctx.fillRect(0,0,width,height);
}

export function HexaMotionBackground({ active, langue, inlineControl = false }: { active: boolean; langue: "fr" | "en"; inlineControl?: boolean }) {
  const canvas=useRef<HTMLCanvasElement>(null);
  const [paused,setPaused]=useState(false);
  const [staticOnly,setStaticOnly]=useState(true);
  const [controlTarget,setControlTarget]=useState<HTMLElement|null>(null);
  useEffect(()=>{setControlTarget(inlineControl ? document.getElementById("naxa-motion-control") : null);},[inlineControl]);
  useEffect(()=>{
    const node=canvas.current;
    const ctx=node?.getContext("2d",{alpha:false});
    if(!node||!ctx)return;
    const reduced=window.matchMedia("(prefers-reduced-motion: reduce)");
    const memory=(navigator as Navigator & { deviceMemory?: number }).deviceMemory;
    const limited=(navigator.hardwareConcurrency>0 && navigator.hardwareConcurrency<=2)||(typeof memory==="number" && memory<=2);
    let frame=0,last=0,width=0,height=0,tiles:Tile[]=[];
    const dark=()=>document.documentElement.classList.contains("naxa-dark")||document.documentElement.getAttribute("data-theme")==="nuit";
    function allowed(){return active&&!paused&&!reduced.matches&&!limited&&!document.hidden;}
    function stop(){window.cancelAnimationFrame(frame);frame=0;}
    function tick(now:number){
      if(!allowed()){stop();return;}
      if(now-last>=1000/24){paint(ctx!,tiles,width,height,now,true,dark());last=now;}
      frame=window.requestAnimationFrame(tick);
    }
    function sync(){
      stop();setStaticOnly(reduced.matches||limited);
      if(allowed()){last=0;frame=window.requestAnimationFrame(tick);}
      else paint(ctx!,tiles,width,height,0,false,dark());
    }
    function resize(){
      const rect=node!.getBoundingClientRect();width=Math.max(1,rect.width);height=Math.max(1,rect.height);
      const ratio=Math.min(window.devicePixelRatio||1,1.5,Math.sqrt(2500000/(width*height)));
      node!.width=Math.round(width*ratio);node!.height=Math.round(height*ratio);
      ctx!.setTransform(ratio,0,0,ratio,0,0);
      tiles=makeTiles(width,height);paint(ctx!,tiles,width,height,0,false,dark());sync();
    }
    resize();
    const observer=new ResizeObserver(resize);observer.observe(node);
    const themeObserver=new MutationObserver(sync);themeObserver.observe(document.documentElement,{attributes:true,attributeFilter:["data-theme","class"]});
    reduced.addEventListener("change",sync);document.addEventListener("visibilitychange",sync);
    return()=>{stop();observer.disconnect();themeObserver.disconnect();reduced.removeEventListener("change",sync);document.removeEventListener("visibilitychange",sync);};
  },[active,paused]);
  const control = active&&!staticOnly ? <button data-naxa-motion-toggle type="button" aria-pressed={paused} onClick={()=>setPaused(v=>!v)}
      className={`${controlTarget ? "" : "fixed bottom-[max(12px,env(safe-area-inset-bottom,0px))] right-3 z-30 sm:right-5"} min-h-11 rounded-full border border-[#064B2A] bg-white px-3 text-xs font-bold text-[#064B2A]`}
      aria-label={langue==="fr"?"Suspendre ou reprendre le mouvement du fond":"Pause or resume background motion"}>
      {langue==="fr"?(paused?"Reprendre le fond":"Suspendre le fond"):(paused?"Resume background":"Pause background")}
    </button> : null;
  return <>
    <canvas ref={canvas} data-naxa-hexa-motion aria-hidden="true" className="pointer-events-none fixed inset-0 -z-10 h-full w-full bg-[#eef1f0]" />
    {controlTarget ? createPortal(control,controlTarget) : control}
  </>;
}
