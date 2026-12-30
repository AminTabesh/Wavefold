const {_electron}=require('playwright-core')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const path=require('node:path')
const profile=fs.mkdtempSync(path.join(require('node:os').tmpdir(),'wf-modes-'))
const packaged=process.argv[2]
const errors=[]
let app
async function start(){
  app=await _electron.launch({
    executablePath:packaged||require('electron'),
    args:[...(packaged?[]:['.']),'--user-data-dir='+profile],
  })
  const p=await app.firstWindow()
  p.setDefaultTimeout(7500)
  p.on('pageerror',e=>errors.push(e.message))
  await p.waitForSelector('.row')
  await p.evaluate(()=>{audio.muted=true})
  return p
}
async function run(){
  let p=await start()
  const mainSize=async(w,h)=>app.evaluate(({BrowserWindow},size)=>{
    BrowserWindow.getAllWindows().find(w=>w.webContents.getURL().endsWith('index.html')).setContentSize(...size)
  },[w,h])
  const shown=()=>app.evaluate(({BrowserWindow})=>BrowserWindow.getAllWindows().find(w=>w.webContents.getURL().endsWith('index.html')).isVisible())
  const pref=key=>p.click('[data-action=setting][data-arg='+key+']')
  const go=name=>p.click('nav [data-arg='+name+']')
  const screenshotPath=name=>path.join(process.env.WAVEFOLD_SCREENSHOTS||profile,'wf-'+name+'.png')
  const shot=async(name)=>p.screenshot({path:screenshotPath(name),scale:'css'})
  await p.click('.row[data-track="demo3"] .song')
  await p.waitForFunction(()=>audio.currentTime>.1)
  await go('Settings')
  assert(await p.evaluate(() => state.glass && document.body.classList.contains('glass')))
  const created=app.waitForEvent('window')
  await pref('island')
  const island=await created
  island.on('pageerror',e=>errors.push(e.message))
  island.setDefaultTimeout(6000)
  await island.waitForSelector('main.open')
  await island.waitForTimeout(420)
  const islandShot=async name=>island.screenshot({path:screenshotPath(name),scale:'css',omitBackground:true})
  const checkTitle=async selector=>assert(await island.evaluate(selector=>{
    const title=document.querySelector('strong')
    const original=title.textContent
    title.textContent='Viguen-Mara-Beboos-320.mp3'
    const fits=title.scrollWidth>title.clientWidth &&
      title.getBoundingClientRect().right+9<=document.querySelector(selector).getBoundingClientRect().left
    title.textContent=original
    return fits
  },selector))
  await checkTitle('#modes')
  await islandShot('island-expanded')
  await p.hover('[data-arg=glass]')
  await shot('glass-settings')
  await island.mouse.move(2,2)
  await island.waitForSelector('main:not(.open)')
  await island.waitForTimeout(420)
  await checkTitle('#meter')
  await islandShot('island-small')
  await island.mouse.move(220,32)
  await island.waitForSelector('main.open')
  await island.waitForTimeout(400)
  const key=k=>island.click('[data-key='+k+']')
  await island.evaluate(async()=>{
    const click=selector=>document.querySelector(selector).click()
    click('[data-key=settings]')
    await new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))
    click('#settings .done')
  })
  await island.waitForTimeout(320)
  assert(await island.evaluate(()=>getComputedStyle(document.querySelector('#player')).opacity==='1' &&
    getComputedStyle(document.querySelector('#settings')).opacity==='0'))
  for(let i=0;i<10;i++){
    await key('settings')
    assert(await island.isVisible('#settings'))
    assert(await island.evaluate(()=>[...document.querySelectorAll('#settings button')].every(b=>b.scrollWidth<=b.clientWidth)))
    if(!i){
      await island.waitForTimeout(300)
      await islandShot('settings-panel')
      await island.click('[data-page=behavior]')
      assert.equal(await island.locator('#settings [role=switch]').count(),5)
      await islandShot('behavior')
      await island.click('[data-page=layout]')
      await island.click('[data-option=islandMonitor]')
      await island.click('.values button:first-child')
    }
    await island.click('#settings .done')
    assert(await island.evaluate(()=>document.querySelector('#settings').inert))
  }
  await key('settings')
  await island.click('[data-option=islandPinned]')
  await p.waitForFunction(()=>!state.islandPinned)
  await island.click('[data-option=islandPinned]')
  await p.waitForFunction(()=>state.islandPinned)
  await island.click('[data-value=large]')
  await p.waitForFunction(()=>state.islandSize==='large')
  await island.waitForFunction(()=>options.scale===1.15)
  await island.click('[data-value=standard]')
  await island.waitForFunction(()=>options.scale===1)
  await island.click('#settings .done')
  assert(await p.evaluate(()=>!audio.paused))
  console.log('Repeated settings clicks, pinning, size and playback passed')
  await key('toggle')
  await p.waitForFunction(()=>audio.paused)
  await key('toggle')
  await p.waitForFunction(()=>!audio.paused)
  await key('next')
  await p.waitForFunction(()=>current==='demo4'&&!loading)
  await key('prev')
  await p.waitForFunction(()=>current==='demo3'&&!loading)
  await key('favorite')
  await p.waitForFunction(()=>favorite(current))
  await key('shuffle')
  await p.waitForFunction(()=>shuffle)
  await island.click('input',{position:{x:175,y:19}})
  await p.waitForFunction(()=>audio.currentTime>13)
  await pref('islandHidePaused')
  await p.evaluate(()=>audio.pause())
  await p.waitForTimeout(350)
  assert.equal(await app.evaluate(({BrowserWindow})=>BrowserWindow.getAllWindows().filter(w=>w.isVisible()).length),1)
  await p.evaluate(()=>audio.play())
  await p.waitForTimeout(350)
  await pref('islandHidePaused')
  await pref('islandHover')
  await pref('islandPeek')
  const windowState=()=>app.evaluate(({BrowserWindow})=>{
    const w=BrowserWindow.getAllWindows().find(w=>w.webContents.getURL().endsWith('island.html'))
    return {pinned:w.isAlwaysOnTop(),bounds:w.getBounds()}
  })
  assert((await windowState()).pinned)
  await pref('islandPinned')
  await island.waitForFunction(()=>!options.islandPinned)
  assert(!(await windowState()).pinned)
  await p.selectOption('[data-option=islandPosition]','free')
  await island.waitForSelector('body.free main:not(.open)')
  await island.waitForTimeout(420)
  const before=(await windowState()).bounds
  await island.mouse.move(220,22)
  await island.mouse.down()
  await island.mouse.move(290,110)
  await island.mouse.up()
  await p.waitForFunction(()=>state.islandAnchor?.y>0)
  const after=(await windowState()).bounds
  assert(after.x>before.x && after.y>before.y)
  assert(await island.isVisible('main:not(.open)'))
  await island.evaluate(()=>{document.querySelector('[data-key=toggle]').scrollIntoView()})
  await island.waitForTimeout(100)
  assert(await island.evaluate(()=>{
    const title=document.querySelector('strong')
    const {x,y,width,height}=title.getBoundingClientRect()
    return title.textContent && document.elementFromPoint(x+width/2,y+height/2)===title
  }))
  await islandShot('free')
  await island.click('main')
  await island.waitForSelector('main.open')
  await island.waitForTimeout(420)
  const title=await island.locator('strong').boundingBox()
  await island.mouse.move(title.x+5,title.y+5)
  await island.mouse.down()
  await island.mouse.move(title.x+35,-100)
  await island.mouse.up()
  await p.waitForFunction(()=>state.islandAnchor.y===0)
  assert((await windowState()).bounds.x>after.x)
  assert(await island.isVisible('main.open'))
  await pref('islandPinned')
  await island.waitForFunction(()=>options.islandPinned)
  assert((await windowState()).pinned)
  await island.mouse.move(435,210)
  await island.waitForSelector('main:not(.open)')
  await p.selectOption('[data-option=islandPosition]','bottom')
  await p.selectOption('[data-option=islandSize]','small')
  await island.waitForSelector('body.bottom main')
  await island.waitForFunction(()=>options.scale===.85)
  await go('Library')
  await shot('glass-library')
  await p.keyboard.press('i')
  await p.waitForTimeout(250)
  assert(!await shown() && await p.evaluate(()=>!audio.paused))
  await island.hover('main')
  await island.waitForSelector('main:not(.open)')
  await island.click('main')
  await island.waitForSelector('main.open')
  await key('mini')
  await p.waitForFunction(()=>!state.island&&document.body.classList.contains('mini'))
  assert(await shown())
  const recreated=app.waitForEvent('window')
  await p.click('footer [data-action=islandMode]')
  const second=await recreated
  await second.waitForSelector('body.bottom main:not(.open)')
  assert(!await shown())
  await second.click('main')
  await second.click('[data-key=restore]')
  await p.waitForFunction(()=>!state.island&&!document.body.classList.contains('mini'))
  assert(await shown())
  console.log('Island controls, seek, favorites, playback, hide and restore passed')
  await p.click('aside [data-action=expand]')
  const checkDeck=async()=>{
    const bounds=await p.evaluate(()=>{
      const rect=s=>document.querySelector(s).getBoundingClientRect()
      const pane=document.querySelector('aside')
      return {
        gap:rect('.trackDetails strong').top-rect('.carousel').bottom,
        top:rect('.carousel').top-rect('aside').top,
        bottom:rect('aside').bottom-rect('.tools').bottom,
        overflow:pane.scrollWidth-pane.clientWidth,
      }
    })
    console.log(bounds)
    assert(bounds.gap>=12 && bounds.top>=0 && bounds.bottom>=0 && bounds.overflow<=1)
  }
  for(const [w,h] of [[1210,790],[1000,620],[850,660],[480,600],[470,520]]){
    await mainSize(w,h)
    await p.waitForTimeout(180)
    for(const lines of [true,false]){
      await p.evaluate(async lines=>{
        const song=tracks.get(current)
        if(lines){
          lyrics.set(current,Promise.resolve({plainLyrics:'Display check\nLine two\nLine three\nLine four\nLine five\nLine six'}))
          await showLyrics(song)
        }else document.querySelector('#lyrics').replaceChildren()
      },lines)
      console.log(w,h,lines)
      await checkDeck()
      await shot('expanded-'+w+'-'+lines)
    }
  }
  const fullscreen=()=>app.evaluate(({BrowserWindow})=>BrowserWindow.getAllWindows()[0].isFullScreen())
  for(const enabled of [true,false]){
    await p.click('aside [data-action=fullscreen]')
    await p.waitForTimeout(1000)
    assert.equal(await fullscreen(),enabled)
    await checkDeck()
    if(enabled)await shot('fullscreen')
  }
  await p.keyboard.press('Escape')
  await go('Settings')
  await pref('glass')
  await p.waitForFunction(()=>!state.glass)
  await p.click('footer [data-action=expand]')
  await checkDeck()
  await p.keyboard.press('Escape')
  await pref('glass')
  await p.waitForFunction(()=>state.glass)
  await app.evaluate(({BrowserWindow})=>BrowserWindow.getAllWindows()[0].close())
  await p.waitForTimeout(400)
  assert(!await shown() && await p.evaluate(()=>!audio.paused))
  await app.evaluate(({app})=>app.emit('second-instance'))
  assert(await shown())
  if(process.platform==='darwin'){
    assert(await app.evaluate(({Menu})=>Menu.getApplicationMenu()?.items
      .some(menu=>menu.submenu?.items.some(item=>item.role==='quit'&&item.enabled))))
  }
  await app.close()
  app=null
  p=await start()
  assert(await p.evaluate(()=>document.body.classList.contains('glass')&&!state.island))
  assert(await p.evaluate(()=>state.islandAnchor.x>.5 && state.islandAnchor.y===0 && state.islandPinned))
  assert.deepEqual(errors,[])
  console.log('Glass persistence, fullscreen layout, close to tray and quit passed')
}
run().catch(e=>{console.error(e,errors);process.exitCode=1}).finally(async()=>{
  await app?.close()
  fs.rmSync(profile,{recursive:true,force:true})
})
