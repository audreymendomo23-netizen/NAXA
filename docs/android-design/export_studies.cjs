// Export only the local design studies. No application data or remote assets.
const {chromium}=require('playwright')
const fs=require('node:fs')
const {pathToFileURL}=require('node:url')
const path=require('node:path')
const assert=require('node:assert/strict')
;(async()=>{
 const root=path.resolve(process.argv[2])
 const browser=await chromium.launch({executablePath:process.env.CHROME_BIN})
 try {
  const page=await browser.newPage({viewport:{width:980,height:940},deviceScaleFactor:1.5,reducedMotion:'reduce',offline:true})
  const errors=[]
  page.on('pageerror',e=>errors.push(String(e)))
  await page.goto(pathToFileURL(path.join(root,'index.html')).href)
  await page.evaluate(async()=>{await document.fonts.ready;await document.fonts.load('800 24px Manrope')})
  assert.deepEqual(errors,[])
  const ids=await page.evaluate(()=>rows.map(r=>r.id))
  assert.equal(new Set(ids).size,192)
  const screen=page.locator('main')
  for(const theme of ['clair','sombre']){
   fs.mkdirSync(path.join(root,theme),{recursive:true})
   for(const [index,id] of ids.entries()) {
    await page.evaluate(([index,night])=>{main.classList.toggle('night',night);view(index,0)},[index,theme==='sombre'])
    assert.ok(await screen.locator('section > h1').innerText())
    assert.doesNotMatch(await screen.innerText(),/undefined|Je ne suis pas majeur/)
    await screen.screenshot({path:path.join(root,theme,id+'.png'),animations:'disabled'})
   }
  }
  assert.deepEqual(errors,[])
  console.log('192 études exportées en clair et sombre')
 } finally {await browser.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
