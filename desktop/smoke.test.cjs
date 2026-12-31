const { _electron } = require('playwright-core')
const path = require('node:path')
const fs = require('fs'),
  assert = require('assert')
const profile = fs.mkdtempSync(path.join(require('node:os').tmpdir(), 'wave-smoke-'))
let app
async function launch() {
  const packaged = process.argv[2]
  app = await _electron.launch({
    executablePath: packaged || require('electron'),
    args: [...(packaged ? [] : ['.']), '--user-data-dir=' + profile],
  })
  const p = await app.firstWindow()
  p.on('pageerror', (e) => {
    console.error(e)
    process.exitCode = 1
  })
  p.on('console', (m) => {
    if (m.type() === 'error') console.log(m.text())
  })
  p.setDefaultTimeout(10000)
  await p.waitForSelector('.row')
  await p.evaluate(() => {
    document.querySelector('audio').muted = true
  })
  return p
}
;(async () => {
  let p = await launch()
  const click = (action) =>
    p
      .locator('[data-action="' + action + '"]:visible')
      .first()
      .click()

  await p.click('nav [data-arg="Sources"]')
  await click('guide')
  await p.waitForSelector('#panel:popover-open .guideSteps li:nth-child(4)')
  assert.match(await p.locator('#panel .guideSteps').innerText(), /@BotFather/)
  await p.click('#panel [data-arg="player"]')
  assert.match(await p.locator('#panel .guideSteps').innerText(), /Import audio/)
  await click('guideDone')
  await p.click('nav [data-arg="Library"]')
  await click('sort')
  await p.click('#popup [data-arg="title"]')
  assert.equal(await p.locator('.row').first().getAttribute('data-track'), 'demo2')
  await p
    .locator('.row')
    .last()
    .click({ button: 'right', position: { x: 40, y: 20 } })
  await p.waitForSelector('#popup:popover-open')
  await p.waitForTimeout(200)
  const bounds = await p.locator('#popup').boundingBox()
  assert(bounds && bounds.x >= 0 && bounds.y >= 0)
  assert(await p.evaluate(() => popup.getBoundingClientRect().bottom <= innerHeight))
  assert.equal(await p.locator('#panel:popover-open').count(), 0)
  await click('playlistMenu')
  await click('rootMenu')
  await p.keyboard.press('Escape')
  await click('sort')
  await p.click('#popup [data-arg="original"]')
  assert.equal(await p.locator('.row').first().getAttribute('data-track'), 'demo0')
  await click('select')
  await p.click('.row[data-track="demo0"] .song')
  await p.click('.row[data-track="demo2"] .song')
  assert(
    await p.evaluate(() =>
      [...document.querySelectorAll('.selection button')].every((b) => !b.textContent.trim() && b.ariaLabel),
    ),
  )
  await click('enqueue')
  assert.deepEqual(await p.evaluate(() => queue), ['demo0', 'demo2'])
  assert(await p.evaluate(() => audio.paused))
  await p.fill('#search', 'in')
  await click('select')
  await click('selectAll')
  await click('playlist')
  await click('addPlaylist')
  await p.waitForFunction(() => !panel.matches(':popover-open'))
  await p.waitForFunction(() => state.lists[0].ids.length === 3)
  assert.deepEqual(await p.evaluate(() => state.lists[0].ids), ['demo1', 'demo2', 'demo3'])
  await click('select')
  await click('selectAll')
  await click('mix')
  await p.click('[data-arg="results"]')
  assert.deepEqual(await p.evaluate(() => queue.slice().sort()), ['demo1', 'demo2', 'demo3'])
  await click('select')
  await click('selectAll')
  await click('mix')
  await p.click('[data-arg="library"]')
  assert.equal(await p.evaluate(() => queue.length), 5)
  await p.fill('#search', '')
  await p.evaluate(()=>start('demo0',false,visible))
  await p.waitForFunction(() => audio.duration === 30 && !audio.paused)
  const timeline = await p.locator('#position').boundingBox()
  await p.mouse.click(timeline.x + timeline.width * 0.6, timeline.y + timeline.height / 2)
  await p.waitForFunction(() => audio.currentTime > 16 && audio.currentTime < 21)
  const sleeve = await p.locator('.carousel').boundingBox()
  await p.mouse.move(sleeve.x + sleeve.width * 0.8, sleeve.y + 60)
  await p.mouse.down()
  await p.mouse.move(sleeve.x + 50, sleeve.y + 60, { steps: 10 })
  await p.mouse.up()
  await p.waitForFunction(() => current === 'demo1')
  await p.waitForFunction(() => audio.duration === 30 && !audio.paused)
  await p.evaluate(() => {
    audio.currentTime = 29.8
  })
  await p.waitForFunction(() => current === 'demo2')
  await click('prev')
  await p.waitForFunction(() => current === 'demo1' && !audio.paused)
  await click('queue')
  await p.waitForFunction(()=>!loading && page==='Play queue')
  await p.evaluate(()=>Promise.allSettled(document.querySelector('section').getAnimations({subtree:true})
    .filter(a=>Number.isFinite(a.effect.getComputedTiming().endTime)).map(a=>a.finished)))
  await p.dragAndDrop('.row[data-track="demo0"] .grip', '.row[data-track="demo3"]')
  assert.deepEqual(await p.evaluate(() => queue), ['demo1', 'demo2', 'demo3', 'demo0', 'demo4'])
  await p.click('.row[data-track="demo1"] [data-action="unqueue"]')
  assert(await p.evaluate(() => current === 'demo2' && queue.length === 4))
  await click('select')
  await p.click('.row[data-track="demo4"] .song')
  await click('insert')
  assert.deepEqual(await p.evaluate(() => queue), ['demo2', 'demo4', 'demo3', 'demo0'])
  await click('select')
  await p.click('.row[data-track="demo3"] .song')
  await p.click('.row[data-track="demo0"] .song')
  await click('removeChosen')
  assert.deepEqual(await p.evaluate(() => queue), ['demo2', 'demo4'])
  await click('clearQueue')
  await click('emptyQueue')
  assert(await p.evaluate(() => !queue.length && !current && audio.paused))
  await p.click('nav [data-arg="Library"]')
  const featured=await p.locator('.hero').getAttribute('data-arg')
  await click('start')
  assert(await p.evaluate(id=>shuffle && queue[0]===id && current===id,featured))
  await p.waitForSelector('.hero .Pause')
  const originalCover = await p.locator('.hero img').getAttribute('src')
  await p.click('.hero')
  await p.waitForSelector('.hero .Play')
  assert(await p.evaluate(() => audio.paused))
  await p.click('.hero')
  await p.waitForSelector('.hero .Pause')
  await click('next')
  await p.waitForSelector('.hero .Pause')
  assert.notEqual(await p.locator('.hero').getAttribute('data-arg'), featured)
  assert.notEqual(await p.locator('.hero img').getAttribute('src'), originalCover)
  await app.evaluate(({dialog}, artwork) => {
    dialog.showOpenDialog = async () => ({filePaths:[artwork]})
  }, path.resolve('ui/tray.png'))
  const playing = await p.evaluate(() => current)
  await p.click('.row[data-track="' + playing + '"] [data-action=menu]')
  await click('songArt')
  await p.waitForFunction(id => document.querySelector('.hero img').src.startsWith('wave://art/' + id), playing)
  assert(await p.locator('.hero img').evaluate(async image => {
    await image.decode()
    return image.naturalWidth > 0
  }))
  await p.evaluate(() => stop())
  await p.click('nav [data-arg="Settings"]')
  await p.click('[data-arg="shuffleCover"]')
  await p.waitForFunction(()=>state.shuffleCover===false)
  await p.click('nav [data-arg="Library"]')
  await click('start')
  assert(await p.evaluate(()=>!shuffle && queue[0]===current && queue.length===5))
  await p.waitForFunction(() => audio.currentTime > 0.25, null, { timeout: 3500 })
  console.log(await p.evaluate(() => [audio.currentTime, audio.duration, audio.paused]))

  await click('favorite')
  await click('menu')
  await click('create')
  await p.fill('#panel input', 'Winter')
  await p.press('#panel input', 'Enter')
  await p.waitForTimeout(300)

  await click('select')
  await click('selectAll')
  await click('playlist')
  await p.click('#panel [data-arg="bulk"]')
  await p.fill('#panel input', 'Full selection')
  await p.press('#panel input', 'Enter')
  await p.waitForFunction(() => state.lists[2]?.ids.length === 5 && !panel.matches(':popover-open'))
  await p.click('nav [data-arg="Playlists"]')
  await click('sort')
  await p.click('#popup [data-arg="most"]')
  assert.equal(await p.locator('.entry').first().getAttribute('data-arg'), '2')
  await p.locator('.entry').first().click()
  assert.equal(await p.locator('.row').count(), 5)
  await click('sort')
  await p.click('#popup [data-arg="titleDesc"]')
  assert.equal(await p.locator('.row').first().getAttribute('data-track'), 'demo1')
  await p.click('nav [data-arg="Library"]')
  await click('next')
  await p.click('aside [data-action="menu"]')
  const before=await p.evaluate(()=>[current,audio.src])
  await p.click('#popup [data-action="artistMix"]')
  assert(await p.evaluate(([id,url])=>shuffle && queue.length===5 && current===id && queue[0]===id && audio.src===url,before))
  const other=await p.evaluate(()=>queue[1])
  await p.locator('.row[data-track="'+other+'"]').click({button:'right',position:{x:40,y:20}})
  await p.click('#popup [data-action="artistMix"]')
  await p.waitForFunction(id=>current===id&&queue[0]===id&&shuffle&&audio.currentTime>0,other)
  await p.click('nav [data-arg="Settings"]')
  await p.click('[data-arg="dynamicColor"]')
  await p.waitForFunction(()=>state.dynamicColor && primaryColor!=='#35f47b')
  await p.click('nav [data-arg="Library"]')
  await p.evaluate(()=>applyAccent('#4466ee'))
  await p.hover('.hero')
  assert(await p.evaluate(()=>{
    const chip=document.createElement('span')
    chip.style.backgroundColor='color-mix(in srgb, '+primaryColor+' 80%, black)'
    document.body.append(chip)
    const expected=getComputedStyle(chip).backgroundColor
    chip.remove()
    return getComputedStyle(document.querySelector('.hero b')).backgroundColor===expected
  }))
  await p.evaluate(()=>player())
  console.log('artwork hover OK')
  assert(await p.evaluate(()=>lyricDirection('123 آهنگ')==='rtl'))
  await p.evaluate(async()=>{
    const track=tracks.get(current)
    lyrics.set(current,Promise.resolve({plainLyrics:'123 آزمایش'}))
    await showLyrics(track)
    assertDirection()
    lyrics.set(current,Promise.resolve({syncedLyrics:'[00:00]123 آزمایش'}))
    await showLyrics(track)
    assertDirection()
    lyrics.delete(current)
    function assertDirection(){
      if(getComputedStyle(document.querySelector('.verses > [dir]')).direction!=='rtl')throw Error('RTL failed')
    }
  })
  await p.keyboard.press('m')
  await p.waitForSelector('body.mini')
  assert(await app.evaluate(({BrowserWindow})=>BrowserWindow.getAllWindows()[0].isAlwaysOnTop()))
  await p.waitForTimeout(300)
  for(const w of [560,360,720]){
    await app.evaluate(({BrowserWindow},width)=>BrowserWindow.getAllWindows()[0].setContentSize(width,144),w)
    await p.waitForTimeout(300)
    await p.screenshot({path:path.join(profile, `wf-mini-${w}.png`)})
    assert(await p.evaluate(()=>document.querySelector('footer').scrollWidth<=innerWidth && document.querySelector('.timeline canvas').clientWidth>120))
    assert(await p.evaluate(()=>{
      const handles=[...document.querySelectorAll('footer *')].filter(el=>getComputedStyle(el).getPropertyValue('app-region')==='drag')
      return handles.length>=2 && getComputedStyle(document.querySelector('footer')).getPropertyValue('app-region')!=='drag' &&
        [...document.querySelectorAll('footer button, #position')].every(el=>{
          const b=el.getBoundingClientRect()
          if(!b.width)return true
          const hit=document.elementFromPoint(b.x+b.width/2,b.y+b.height/2)
          return el.contains(hit) && handles.every(handle=>{
            const r=handle.getBoundingClientRect()
            return r.right<=b.left || r.left>=b.right || r.bottom<=b.top || r.top>=b.bottom
          })
        })
    }))
    const miniClick=action=>p.click('footer [data-action="'+action+'"]')
    await miniClick('toggle')
    await p.waitForFunction(()=>audio.paused)
    await miniClick('toggle')
    await p.waitForFunction(()=>!audio.paused)
    const id=await p.evaluate(()=>current)
    await miniClick('next')
    await p.waitForFunction(old=>current!==old&&!loading, id)
    await miniClick('prev')
    await p.waitForFunction(old=>current===old&&!loading, id)
    if(w>=500){
      const liked=await p.evaluate(()=>favorite(current))
      await miniClick('favorite')
      await p.waitForFunction(old=>favorite(current)!==old,liked)
      await miniClick('favorite')
      await p.waitForFunction(old=>favorite(current)===old,liked)
    }
  }
  await p.click('#position',{position:{x:140,y:18}})
  await p.waitForFunction(()=>audio.currentTime>4)
  await p.click('footer [data-action="mini"]')
  await p.waitForSelector('body:not(.mini)')
  await p.click('nav [data-arg="Settings"]')
  await click('keys')
  await p.press('[data-key="favorite"]','k')
  assert(await p.evaluate(()=>shortcuts.favorite==='KeyK'))
  await p.keyboard.press('Escape')
  await click('verse')
  await click('verseSize')
  assert(await p.evaluate(()=>verseStyle.size===16))
  await p.keyboard.press('Escape')
  await p.click('nav [data-arg="Library"]')
  console.log('artist shuffle, mini, shortcuts and lyric styles OK')
  for (const width of [1080, 860, 670, 480]) {
    await app.evaluate(
      ({ BrowserWindow }, w) => BrowserWindow.getAllWindows()[0].setContentSize(w, 610),
      width,
    )
    await p.waitForTimeout(180)

    if(width<=650)await click('expand')
    await click('tools')
    await p.waitForSelector('#panel:popover-open')
    await p.waitForTimeout(200)
    assert(await p.evaluate(()=>{const b=panel.getBoundingClientRect();return b.left>=0 && b.top>=0 && b.right<=innerWidth && b.bottom<=innerHeight && getComputedStyle(panel).animationName==='open-menu'}))
    if(width===480)await p.screenshot({path:path.join(profile, 'wf-timer.png')})
    await p.click('#panel [data-action="speed"][data-arg="1"]')
    await p.click('#panel [data-action="sleep"][data-arg="0"]')
    if(width<=650)await click('expand')
    for (const page of ['Sources', 'Settings', 'Playlists', 'Downloads', 'Library']) {
      await p.click('nav [data-arg="' + page + '"]')
      const bad = await p.evaluate(() =>
        [...document.querySelectorAll('section,header,footer,nav,body')]
          .filter((el) => el.scrollWidth > el.clientWidth + 1)
          .map((el) => el.tagName),
      )
      assert.deepEqual(bad, [], width + 'px ' + page)
    }
  }
  await p.click('nav [data-arg="Settings"]')
  await p.click('[data-arg="fa"]')

  await p.click('nav [data-arg="Library"]')

  await click('expand')

  await click('expand')
  const wav = await p.evaluate(async () =>
    Array.from(new Uint8Array(await (await fetch(audio.src)).arrayBuffer())),
  )
  fs.writeFileSync(profile + '/test.wav', Buffer.from(wav))
  await app.evaluate(({ dialog }, f) => {
    dialog.showOpenDialog = async () => ({ filePaths: [f] })
  }, profile + '/test.wav')
  await click('pick')
  await p.click('.row:has-text("test.wav") .song')
  await p.waitForTimeout(500)
  console.log(
    'local',
    await p.evaluate(() => [audio.src, audio.currentTime, audio.duration, audio.error?.message]),
  )
  assert(await p.evaluate(() => audio.currentTime > 0 && audio.duration === 30))
  await p.click('.row [data-action="menu"]')
  await p.click('#popup [data-action="edit"]')
  await p.fill('input[name=album]','Edition')
  await p.click('.details button')
  await p.waitForFunction(()=>state.tracks[0].album==='Edition')
  await app.evaluate(({dialog},f)=>{dialog.showOpenDialog=async()=>({filePaths:[f]})},require.resolve('./ui/tray.png'))
  await p.evaluate(()=>call('artwork',{id:current}))
  await p.waitForFunction(()=>state.tracks[0].custom && state.tracks[0].tint)
  await p.evaluate(()=>call('artwork',{index:1}))
  await p.evaluate(() => (audio.currentTime = 16))
  await p.waitForTimeout(400)
  assert(await p.evaluate(() => audio.currentTime >= 16))
  await app.close()
  p = await launch()
  assert.deepEqual(
    await p.evaluate(() => ['songsSort', 'playlistSongsSort', 'playlistSort'].map(key => localStorage.getItem(key))),
    [null, 'titleDesc', 'most'],
  )
  assert(await p.evaluate(()=>state.tracks[0].custom && state.tracks[0].album==='Edition' && !!state.lists[1].image))
  console.log('restart', await p.evaluate(() => [state.lists.length, state.fa, state.tracks.length]))
  assert(await p.evaluate(() => state.fa && state.lists[1].ids.length && state.tracks.length))
  await app.evaluate(({ safeStorage, app }, samples) => {
    safeStorage.encryptString = (s) => Buffer.from(s)
    safeStorage.decryptString = (b) => b.toString()
    const fs = process.getBuiltinModule('fs')
    const file = fs.readFileSync(samples)
    global.fetch = async (url, options) => {
      if (url.includes('/file/bot')) return new Response(file)
      let result
      if (url.endsWith('/getMe')) result = { username: 'testbot', id: 123 }
      if (url.endsWith('/getUpdates')) {
        const bot = JSON.parse(fs.readFileSync(app.getPath('userData') + '/library.json')).bot
        const msg = { chat: { type: 'private', id: 45 }, from: { id: 45 } }
        result = bot.offset
          ? []
          : [
              { update_id: 1, message: { ...msg, text: '/start ' + bot.nonce } },
              {
                update_id: 2,message:{...msg,audio:{file_id:'big',file_unique_id:'big',title:'Large song',file_name:'Large.wav',file_size:22000044}}
              },{
                update_id: 3,
                message: {
                  ...msg,
                  forward_origin:{type:'channel',chat:{id:-34,title:'Origin'},message_id:4},audio: { file_id: 'a', file_unique_id: 'a', title: 'Fake track', file_size: file.length },
                },
              },
              {
                update_id: 4,
                message: {
                  ...msg,
                  from: { id: 46 },
                  audio: { file_id: 'b', file_unique_id: 'b', title: 'Wrong' },
                },
              },
            ]
      }
      if (url.endsWith('/getFile')) result = { file_path: 'fake', file_size: file.length }
      return Response.json({ ok: true, result })
    }
  }, profile + '/test.wav')
  await p.click('nav [data-arg="Sources"]')
  await p.fill('#token', '123:abcdefghijklmnopqrstuv')
  await p.press('#token', 'Enter')
  await p.waitForSelector('#address')
  await p.click('[data-action="syncHours"][data-arg="6"]')
  await p.waitForFunction(()=>state.syncHours===6)
  await p.click('[data-action="syncHours"][data-arg="0"]')
  await p.waitForFunction(()=>state.syncHours===0)
  await p.click('nav [data-arg="Library"]')
  await p.waitForSelector('.row:has-text("Fake track")')
  assert(await p.evaluate(() => !state.tracks.some((t) => t.title === 'Wrong')))
  assert(await p.evaluate(()=>state.lists.some(l=>l.source===-34 && l.ids.includes('bot-a'))))
  assert(await p.evaluate(()=>featuredId!=='bot-big' && !state.shuffleCover))
  await p.evaluate(()=>call('downloadsPause'))
  await click('pin')
  await p.click('nav [data-arg="Downloads"]')
  await click('priority')
  await click('downloadsPause')
  await p.waitForFunction(()=>tracks.get('bot-a').status==='saved')
  await click('storage')
  await p.waitForSelector('#panel:popover-open')
  await p.keyboard.press('Escape')
  await p.click('nav [data-arg="Library"]')
  await p.waitForSelector('[data-action="cancel"]')
  await p.evaluate(async()=>{
    await shuffleTracks(visible)
    if(queue.includes('bot-big'))throw Error('Missing local track included')
    const local=state.tracks.find(t=>!t.bot).id
    queue=[local,'bot-big','bot-a']
    await play(local)
    audio.currentTime=29.8
  })
  await p.waitForFunction(()=>current==='bot-a' && !audio.paused && !panel.matches(':popover-open'))
  console.log('automatic skip and cover shuffle OK')
  await p.waitForTimeout(500)
  console.log('download', await p.evaluate(() => [audio.currentTime, audio.duration, state.tracks[0].status]))
  assert(await p.evaluate(() => audio.currentTime > 0 && audio.duration === 30))
  await p.click('nav [data-arg="Settings"]')
  await p.click('[data-arg="offline"]')
  await p.click('nav [data-arg="Library"]')
  await p.waitForSelector('.row:has-text("Fake track")')
  console.log('offline OK')
  assert(await p.evaluate(()=>!visible.some(t=>t.id==='bot-big')))
  const folder=profile+'/music'
  fs.mkdirSync(folder+'/other',{recursive:true})
  const big=Buffer.alloc(22000044)
  Buffer.from(wav).copy(big,0,0,44)
  big.writeUInt32LE(big.length-8,4)
  big.writeUInt32LE(big.length-44,40)
  fs.writeFileSync(folder+'/Large.wav',big)
  fs.copyFileSync(folder+'/Large.wav',folder+'/other/Large.wav')
  await app.evaluate(({dialog},dir)=>{dialog.showOpenDialog=async (_,opt)=>({filePaths:[opt.properties.includes('openDirectory')?dir:dir+'/Large.wav']})},folder)
  await p.click('nav [data-arg="Sources"]')
  await click('folder')
  await p.waitForFunction(()=>tracks.get('bot-big').choices?.length===2)
  await p.click('nav [data-arg="Settings"]')
  await p.click('[data-arg="offline"]')
  await p.click('nav [data-arg="Library"]')
  await click('match')
  await p.click('#panel [data-action="candidate"][data-arg="Large.wav"]')
  await p.waitForFunction(()=>tracks.get('bot-big').linked)
  await click('match')
  await click('unlink')
  await p.waitForFunction(()=>tracks.get('bot-big').blocked)
  fs.unlinkSync(folder+'/other/Large.wav')
  await click('match')
  await click('automatic')
  await p.waitForFunction(()=>tracks.get('bot-big').linked)
  await p.keyboard.press('Escape')
  await click('match')
  await click('unlink')
  await click('match')
  await click('locate')
  await p.waitForFunction(()=>tracks.get('bot-big').linked)
  await p.click('nav [data-arg="Settings"]')
  await p.click('[data-arg="offline"]')
  await p.click('nav [data-arg="Library"]')
  await p.click('.row[data-track="bot-big"] .song')
  await p.waitForFunction(()=>audio.duration>600 && audio.currentTime>0)
  fs.renameSync(folder+'/Large.wav',folder+'/Renamed.wav')
  await p.evaluate(()=>call('scan'))
  await p.waitForFunction(()=>tracks.get('bot-big').linked==='Renamed.wav')
  console.log('local matching, rename recovery and offline playback OK')
  await p.waitForSelector('.hero .Pause')
  await p.click('.hero')
  await p.waitForSelector('.hero .Play')
  await p.click('.hero')
  await p.waitForSelector('.hero .Pause')
  await p.locator('footer [data-action="queue"]').click()
  await p.waitForSelector('header [data-action="back"]')
  await click('back')
  await p.locator('#search').fill('fake')
  assert.equal(await p.locator('.row').count(), 1)
  await p.fill('#search', 'no result')
  assert.equal(await p.locator('.row').count(), 0)
  await p.fill('#search', '')
  await p.click('nav [data-arg="Sources"]')
  await click('disconnect')
  await click('forget')
  await p.waitForSelector('#token')
  assert(await p.evaluate(() => state.tracks.length === 1 && !state.bot))
  assert(fs.existsSync(folder+'/Renamed.wav'))
  console.log('search queue disconnect OK')
  await app.evaluate(({dialog},f)=>{
    dialog.showSaveDialog=async()=>({filePath:f})
    dialog.showOpenDialog=async()=>({filePaths:[f]})
  },profile+'/library.wavefold')
  await p.click('nav [data-arg="Settings"]')
  await click('exportLibrary')
  await p.waitForFunction(()=>!transferBusy && transferMessage && state.tracks.length===1)
  assert(fs.existsSync(profile+'/library.wavefold'))
  await p.evaluate(()=>call('remove',state.tracks[0].id))
  await p.waitForFunction(()=>!state.tracks.length)
  await click('importLibrary')
  await p.waitForFunction(()=>!transferBusy && state.tracks.length===1)
  assert(await p.evaluate(()=>state.tracks[0].album==='Edition' && state.tracks[0].cover))
  await click('importLibrary')
  await p.waitForFunction(()=>!transferBusy && state.tracks.length===1)
  await p.evaluate(()=>play(state.tracks[0].id))
  await p.waitForFunction(()=>audio.duration===30 && audio.currentTime>0 && !audio.paused)
  console.log('schedule controls, backup merge and imported playback OK')
})()
  .catch((e) => {
    console.error(e)
    process.exitCode = 1
  })
  .finally(async () => {
    await app?.close()
    fs.rmSync(profile, { recursive: true, force: true })
  })
