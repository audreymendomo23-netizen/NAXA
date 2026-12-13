const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const zlib = require("node:zlib");
const read = p => fs.readFileSync(p,"utf8");
test("NAXA+ brand is central, accessible and preserves existing routing",()=>{
  const brand=read("src/components/NaxaBrandMark.tsx"), logo=read("src/components/Logo.tsx"), css=read("src/app/globals.css");
  assert.match(brand,/aria-label="NAXA\+"/);
  assert.match(brand,/naxa-brand-word/);
  assert.match(brand,/naxa-brand-plus/);
  assert.match(logo,/<NaxaBrandMark clair=\{clair\} taille=\{taille\}/);
  assert.match(css,/prefers-reduced-motion:no-preference/);
  assert.match(css,/naxa-brand-pharmacy-pulse 4s ease-in-out 1/);
  assert.match(css,/@media print \{ .naxa-brand-plus \{ animation:none/);
  assert.match(logo,/destinationFinale/);
});
test("PWA NAXA+ assets exist and PNG streams decode at intended dimensions",()=>{
  const manifest=JSON.parse(read("public/manifest.webmanifest"));
  assert.equal(manifest.short_name,"NAXA+");
  for (const [p,w,h] of [["naxa-logo.png",812,200],["naxa-logo-sombre.png",812,200],["icon-192.png",192,192],["icon-512.png",512,512]]) {
    const b=fs.readFileSync("public/"+p);
    assert.equal(b.readUInt32BE(16),w); assert.equal(b.readUInt32BE(20),h);
    const chunks=[];
    for(let i=8;i+12<=b.length;){const len=b.readUInt32BE(i);if(b.toString("ascii",i+4,i+8)==="IDAT") chunks.push(b.subarray(i+8,i+8+len));i+=12+len;}
    assert.equal(zlib.inflateSync(Buffer.concat(chunks)).length,(Math.ceil(w/2)+1)*h);
  }
  for (const icon of manifest.icons) assert.ok(fs.existsSync("public"+icon.src));
  assert.match(read("public/naxa-logo-vert.svg"),/NAXA\+/);
  assert.match(read("public/offline.html"),/aria-label="NAXA\+"/);
});
test("Android source declares new brand without changing the application identifier",()=>{
  const manifest=read("android/app/src/main/AndroidManifest.xml");
  const gradle=read("android/app/build.gradle.kts");
  assert.match(manifest,/android:label="\$\{naxaAppLabel\}"/);
  assert.match(gradle,/applicationId = "cm\.naxa\.app"/);
  assert.match(gradle,/manifestPlaceholders\["naxaAppLabel"\] = if \(parallelAlpha\) "NAXA\+ Alpha 4" else "NAXA\+"/);
  assert.match(gradle,/defaultConfig\.manifestPlaceholders\["naxaAppLabel"\] = "NAXA\+"/);
  assert.match(manifest,/@drawable\/naxa_brand_icon/);
  assert.match(read("android/app/src/main/java/cm/naxa/app/NaxaBrandWordmark.kt"),/contentDescription = "NAXA\+"/);
  assert.ok(fs.existsSync("android/payment-companion/app/src/main/res/drawable/naxa_brand_icon.xml"));
});
