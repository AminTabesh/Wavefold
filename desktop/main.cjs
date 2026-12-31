const {
  app,
  BrowserWindow, Tray, Menu, nativeImage,
  ipcMain,
  dialog,
  clipboard,
  safeStorage,
  shell,
  Notification,
  protocol,
} = require('electron')
const {createIsland,displays,setIslandOptions,islandSettings}=require('./island.cjs')
const fs = require('node:fs')
const path = require('node:path')
const { Readable } = require('node:stream')
const { createHash } = require('node:crypto')
const { execFile } = require('node:child_process')
const { promisify } = require('node:util')
const { Telegram } = require('./telegram.cjs')
const {large,scanFolder,fingerprint}=require('./matching.cjs')
let transferring=false
let candidates=new Map(), scanning, rerun=false
const exec = promisify(execFile)
const root = app.getPath('userData')
const database = path.join(root, 'library.json')
const file = (area, id) => path.join(root, area, createHash('sha256').update(id).digest('hex'))
const MB = 1024 * 1024
let tray, normalBounds, activeDownload, updateIsland, quitting=false
let win, state, client, current, downloading, connecting
const transfers = new Map()

const send = (name, data) => {
  if (win && !win.isDestroyed()) win.webContents.send(name, data)
}
const report = (error) => {
  if (error.name !== 'AbortError') send('notice', error.message)
}
const demoId = id => typeof id === 'string' && /^demo[0-4]$/.test(id)
const find = (id) => state.tracks.find((track) => track.id === id)
const saved = (id) => fs.existsSync(file('downloads', id))
const local = (t) => t.path || file(saved(t.id) ? 'downloads' : 'cache', t.id)
const status = (t) => (saved(t.id) ? 'saved' : fs.existsSync(file('cache', t.id)) ? 'cached' : 'cloud')

const palette=new Map()
function tint(t){
  const location=file('art',t.id)
  const stamp=fs.statSync(location,{throwIfNoEntry:false})?.mtimeMs
  if(!stamp)return
  if(palette.get(t.id)?.stamp!==stamp){
    const image=nativeImage.createFromPath(location)
    if(image.isEmpty())return
    const [b,g,r]=image.resize({width:1,height:1}).toBitmap()
    palette.set(t.id,{stamp,color:'rgb('+[r,g,b].join(',')+')'})
  }
  return palette.get(t.id).color
}
function snapshot() {
  const { secret, bot, tracks, folder,...rest } = state
  return {
    ...rest,...islandSettings(state),glass:state.glass!==false,
    demoArtwork: Array.from({length:5}, (_, index) => {
      const id = 'demo' + index
      const custom = fs.statSync(file('art', id), {throwIfNoEntry:false})?.mtimeMs
      return custom ? {cover:true, custom, tint:tint({id})} : {}
    }),displays:displays(),shuffleCover:state.shuffleCover!==false,folder:folder && path.basename(folder),
    bot: bot && { name: bot.name, paired: !!bot.owner, last: bot.last, posting: bot.publish?.id, queued: bot.publish?.queue.length, postError: client?.sending ? undefined : bot.publish?.error },
    running: client?.running,
    tracks: tracks.map(({ path, fileId, ...t }) => ({
      ...t,
      bot: !!fileId || (t.restored && t.id.startsWith('bot-')),
      missing: !fileId && t.restored && !path && !saved(t.id),
      large:large({fileId,bytes:t.bytes}),
      linked:fileId && path ? require('node:path').basename(path):undefined,
      choices:candidates.get(t.id)?.map(location=>require('node:path').relative(folder,location)),
      status: fileId && path?'linked':fileId || (t.restored && t.id.startsWith('bot-')) ? status(t) : 'local',
      tint:tint(t),stored:(fileId||t.restored)&&!path?(fs.statSync(local({id:t.id}),{throwIfNoEntry:false})?.size||0):0,
      cover: fs.existsSync(file('art', t.id)),
    })),
  }
}
function save() {
  fs.writeFileSync(database + '.tmp', JSON.stringify(state), { mode: 0o600 })
  fs.renameSync(database + '.tmp', database)
  send('library', snapshot())
}
function merge(tracks) {
  if (!tracks.length) return
  const existing = new Set(state.tracks.map((t) => t.id))
  const byId = new Map()
  for (const t of tracks) {
    if (t.fileId && state.auto && !existing.has(t.id) && t.bytes <= 20 * MB) pin(t.id)
    byId.delete(t.id)
    const old=find(t.id)
    if(t.origin && !state.channels[t.origin.id]){
      let list=state.lists.find(l=>l.source===t.origin.id)
      if(!list)state.lists.push(list={source:t.origin.id,name:'↗ '+t.origin.title,ids:[]})
      if(!list.ids.includes(t.id))list.ids.unshift(t.id)
    }
    byId.set(t.id,{...old,...t,...(old?.edited?{title:old.title,artist:old.artist,album:old.album}:{})})
  }
  state.tracks = [...byId.values()].reverse().concat(state.tracks.filter((t) => !byId.has(t.id)))
  state.demo = false
  if(tracks.some(large))scan().catch(report)
}
function remove(ids) {
  for (const id of ids) {
    candidates.delete(id)
    transfers.get(id)?.abort()
    for (const area of ['downloads', 'cache', 'art']) fs.rmSync(file(area, id), { force: true })
    for (const ch of Object.values(state.channels))
      for (const [post, key] of Object.entries(ch.posts)) if (key === id) delete ch.posts[post]
  }
  state.tracks = state.tracks.filter((t) => !ids.includes(t.id))
  state.pins = state.pins.filter((id) => !ids.includes(id))
  for (const list of state.lists) list.ids = list.ids.filter((id) => !ids.includes(id))
}
async function metadata(location, id) {
  const { parseFile } = await import('music-metadata')
  const { common, format } = await parseFile(location, { duration: true })
  if(!format.sampleRate && !format.numberOfChannels)throw Error('File unavailable')
  const picture = common.picture?.[0]
  if (id && !find(id)?.custom && picture && picture.data.length < 12 * MB && /image\/(jpeg|png|webp)/.test(picture.format))
    fs.writeFileSync(file('art', id), picture.data)
  return {
    mime: format.mimeType, album:common.album,
    id,
    path: location,
    title: common.title || (id && path.basename(location)),
    artist: common.artist || (id && 'On this device'),
    seconds: Math.round(format.duration || 0),
  }
}
async function attach(t,location){
 const meta=await metadata(location,t.id).catch(()=>null)
 if(!meta || find(t.id)!==t)throw Error('File unavailable')
 t.fingerprint=await fingerprint(location)
 t.path=location
 t.mime=meta.mime
 delete t.blocked
 candidates.delete(t.id)
}
function detach(t){
 delete t.path
 delete t.mime
 if(!t.custom)fs.rmSync(file('art',t.id),{force:true})
}
async function scan(){
 if(scanning){rerun=true;return scanning}
 scanning=(async()=>{
 do{
 rerun=false
 const folder=state.folder
 const targets=state.tracks.filter(large)
 let changed=false
 for(const t of targets)if(t.path){
   if(!fs.existsSync(t.path)){detach(t);changed=true}
   else if(!t.fingerprint){t.fingerprint=await fingerprint(t.path).catch(()=>null);changed=true}
 }
 const pending=targets.filter(t=>!t.path&&!t.blocked)
 if(folder && pending.length){
 const found=await scanFolder(folder,pending,metadata).catch(()=>null)
 if(folder!==state.folder)continue
 const before=JSON.stringify([...candidates])
 candidates.clear()
 for(const t of pending){
 if(t.path||t.blocked||find(t.id)!==t||state.folder!==folder)continue
 const paths=found?.get(t.id)
 if(paths?.length===1){
 const meta=await metadata(paths[0],t.id).catch(()=>null)
 const hash=meta && await fingerprint(paths[0]).catch(()=>null)
 if(hash && !t.path&&!t.blocked&&state.folder===folder&&find(t.id)===t){
 t.fingerprint=hash;t.path=meta.path;t.mime=meta.mime;changed=true
 }
 }else if(paths?.length)candidates.set(t.id,paths)
 }
 if(!found || changed || before!==JSON.stringify([...candidates]))save()
 if(!found)throw Error('Folder unavailable')
 }else if(changed)save()
 }while(rerun)
 })()
 try{await scanning}finally{scanning=null}
}
async function pick() {
  const { filePaths } = await dialog.showOpenDialog(win, {
    properties: ['openFile', 'multiSelections'],
    filters: [{ name: 'Audio', extensions: ['mp3', 'wav', 'ogg', 'm4a', 'aac', 'flac', 'opus', 'webm'] }],
  })
  const items = []
  for (const location of filePaths) {
    const id = createHash('sha256').update(location).digest('hex')
    try {
      items.push(await metadata(location, id))
    } catch {
      send('notice', 'Some files could not be opened')
    }
  }
  Telegram.enqueue(state,items)
  merge(items)
  save()
  client?.flush().catch(report)
}
function trim(clear = false) {
  const dir = path.join(root, 'cache')
  const files = fs
    .readdirSync(dir)
    .map((name) => path.join(dir, name))
    .map((location) => ({ location, ...fs.statSync(location) }))
  let bytes = files.reduce((total, f) => total + f.size, 0)
  for (const f of files.sort((a, b) => a.mtimeMs - b.mtimeMs)) {
    if (!clear && bytes <= state.limit * MB) break
    if (current && f.location === file('cache', current)) continue
    fs.rmSync(f.location)
    bytes -= f.size
  }
}
async function checkWifi() {
  if (!state.wifi) return
  if (process.platform === 'linux') {
    const { stdout } = await exec('ip', ['route', 'get', '1.1.1.1']).catch(() => ({ stdout: '' }))
    const device = stdout.match(/\bdev\s+([^\s/]+)/)?.[1]
    if (device && ['wireless', 'phy80211'].some(entry => fs.existsSync(path.join('/sys/class/net', device, entry)))) return
    throw Error('Waiting for Wi-Fi')
  }
  const { stdout } =
    process.platform === 'darwin'
      ? await exec('/bin/sh', [
          '-c',
          "/usr/sbin/networksetup -listallhardwareports | awk '/Hardware Port: Wi-Fi/{getline; print $2}' | /usr/bin/grep -Fx \"$(/sbin/route -n get default | awk '/interface:/{print $2}')\" || true",
        ])
      : await exec('powershell.exe', [
          '-NoProfile',
          '-NonInteractive',
          '-Command',
          '$r=Get-NetRoute -DestinationPrefix 0.0.0.0/0 | Sort-Object {$_.RouteMetric+$_.InterfaceMetric} | Select-Object -First 1; Get-NetAdapter | Where-Object {$_.ifIndex -eq $r.ifIndex -and $_.NdisPhysicalMedium -in 1,9} | Select-Object -ExpandProperty Name',
        ])
  if (!stdout.trim()) throw Error('Waiting for Wi-Fi')
}
async function ensure(t) {
  if (!t) throw Error('Audio unavailable')
  const id = t.id
  if (t.path) {
    if (!fs.existsSync(t.path)) {if(large(t)){detach(t);save()}throw Error('File unavailable')}
    return
  }
  if (saved(id)) return
  if (t.restored && !t.fileId) throw Error('Audio missing')
  if (transfers.has(id)) return transfers.get(id).promise
  const cached = file('cache', id)
  const controller = new AbortController()
  const session = client
  async function load() {
    if (!fs.existsSync(cached)) {
      if (state.offline || !session) throw Error('Offline mode is on')
      if (t.bytes > 20 * MB) throw Error('Over the 20 MB bot limit')
      const signal = AbortSignal.any([
        controller.signal,
        session.controller.signal,
        AbortSignal.timeout(120000),
      ])
      await checkWifi()
      const info = await session.call('getFile', { file_id: t.fileId })
      const response = await fetch(
        'https://api.telegram.org/file/bot' + session.token + '/' + info.file_path,
        { signal, redirect: 'error' },
      )
      if (!response.ok) throw Error('Audio unavailable')
      const size = info.file_size || t.bytes
      let length = 0,
        percent = -1,
        checked = Date.now()
      const chunks = []
      for await (const chunk of response.body) {
        length += chunk.length
        if (length > 20 * MB) throw Error('Over the 20 MB bot limit')
        chunks.push(chunk)
        if (state.wifi && Date.now() - checked > 3000) {
          await checkWifi()
          checked = Date.now()
        }
        const value = size ? Math.floor((100 * length) / size) : 0
        if (percent !== value) send('progress', { id, percent: (percent = value) })
      }
      signal.throwIfAborted()
      if (!length || (size && size !== length)) throw Error('Transfer failed. Check connection and storage')
      const part = file('temp', id)
      fs.writeFileSync(part, Buffer.concat(chunks))
      fs.renameSync(part, cached)
      const tags = await metadata(cached, id).catch(() => null)
      if (tags && find(id)) {
        find(id).mime = tags.mime
        if (!find(id).seconds) find(id).seconds = tags.seconds
      }
      if (!find(id)) fs.rmSync(file('art', id), { force: true })
      signal.throwIfAborted()
    }
    if (state.pins.includes(id)) {
      fs.copyFileSync(cached, file('temp', id))
      fs.renameSync(file('temp', id), file('downloads', id))
      fs.rmSync(cached, { force: true })
      if (state.notifications && Notification.isSupported())
        new Notification({ title: 'Wavefold', body: t.title }).show()
    }
    trim()
    save()
  }
  controller.promise = load().finally(() => {
    transfers.delete(id)
    send('progress', { id, percent: null })
  })
  transfers.set(id, controller)
  return controller.promise
}
function pin(id) {
  if(large(find(id)))return
  if (!state.pins.includes(id)) state.pins.push(id)
}
async function resume() {
  if (downloading || state.paused) return
  downloading = true
  try {
    const tried=new Set()
    while(!state.paused){
      const id=state.pins.find(k=>!tried.has(k))
      if(!id)break
      tried.add(id)
      if (
        !find(id) ||
        !state.pins.includes(id) ||
        saved(id) ||
        (state.offline && !fs.existsSync(file('cache', id)))
      )
        continue
      try {
        activeDownload=id
        await ensure(find(id))
      } catch (error) {
        if (state.pins.includes(id) && error.name !== 'AbortError') report(error)
      }
    }
  } finally {
    activeDownload=null
    downloading = false
  }
}
function requireLinuxKeyring() {
  if (process.platform !== 'linux') return
  if (!safeStorage.isEncryptionAvailable() ||
      ['basic_text', 'unknown'].includes(safeStorage.getSelectedStorageBackend())) {
    throw Error('Unlock a supported system keyring before connecting a Telegram bot')
  }
}
function restore() {
  client?.controller.abort()
  client = null
  if (state.secret && !state.offline) {
    requireLinuxKeyring()
    const token = safeStorage.decryptString(Buffer.from(state.secret, 'base64'))
    client = new Telegram(token, state, save, merge)
  }
}
async function sync() {
  if (client && !state.offline) await client.sync()
  await resume()
}
async function background() {
  scan().catch(report)
  try {
    if (client?.due()) await sync()
    else { await client?.flush(); await resume() }
  } catch (error) {
    if (error.name !== 'AbortError') report(error)
  }
}
async function command(action, arg) {
  const t = find(arg)
  switch (action) {
    case 'exportLibrary':
    case 'importLibrary': {
      if (transferring) throw Error('Transfer in progress')
      transferring=true
      try {
        const filters=[{name:'Wavefold',extensions:['wavefold']}]
        const {writeBackup,importBackup}=require('./backup.cjs')
        if (action==='exportLibrary') {
          const choice=await dialog.showSaveDialog(win,{defaultPath:'Wavefold.wavefold',filters})
          if (!choice.canceled) return await writeBackup(choice.filePath,state,local,file)
          return
        }
        const choice=await dialog.showOpenDialog(win,{properties:['openFile'],filters})
        if (choice.canceled) return
        const offline=state.offline
        const result=await importBackup(choice.filePaths[0],state,root,local,file,arg!==false)
        save()
        if (state.offline!==offline) restore()
        updateTray()
        updateIsland()
        return result
      } finally { transferring=false }
    }
    case 'showIsland':
      if(!state.island){
        state.island=true
        save()
        updateIsland()
        updateTray()
      }
      hideMain()
      return
    case 'mini':
      if(normalBounds){
        if(process.platform==='darwin')win.setWindowButtonVisibility(true)
        win.setAlwaysOnTop(false)
        win.setMinimumSize(470,520)
        win.setBounds(normalBounds)
        normalBounds=null
        return false
      }
      if(win.isFullScreen())throw Error('Exit full screen first')
      normalBounds=win.getBounds()
      if(process.platform==='darwin')win.setWindowButtonVisibility(false)
      win.setMinimumSize(350,process.platform==='darwin'?120:160)
      win.setContentSize(560,144)
      win.setAlwaysOnTop(true)
      return true
    case 'exitFullscreen':
      if(win.isFullScreen())win.setFullScreen(false)
      return
    case 'fullscreen':
      if(!normalBounds)win.setFullScreen(!win.isFullScreen())
      return
    case 'downloadsPause':
      state.paused=!state.paused
      if(state.paused && activeDownload!==current)transfers.get(activeDownload)?.abort()
      break
    case 'priority':
      if(state.pins.includes(arg))state.pins=[arg,...state.pins.filter(id=>id!==arg)]
      break
    case 'retry':
      return resume()
    case 'edit':{
      const track=find(arg.id)
      if(!track || !arg.title.trim())return
      for(const field of ['title','artist','album'])track[field]=arg[field].trim().slice(0,200)
      track.edited=true
      break
    }
    case 'artwork':{
      const demo = demoId(arg.id)
      const target=arg.id?find(arg.id):state.lists[arg.index]
      if(!target && !demo)return
      if(arg.reset && !arg.id){delete target.image;break}
      const {filePaths}=await dialog.showOpenDialog(win,{properties:['openFile'],filters:[{name:'Artwork',extensions:['jpg','jpeg','png']}]})
      if(!filePaths.length)return
      if(fs.statSync(filePaths[0]).size>12*MB)throw Error('Choose an image under 12 MB')
      const img=nativeImage.createFromPath(filePaths[0])
      if(img.isEmpty())throw Error('Invalid image')
      const {width,height}=img.getSize()
      const scaled=img.resize(width>height?{width:Math.min(width,800)}:{height:Math.min(height,800)})
      if(arg.id){
        if(!demo && find(arg.id)!==target)return
        fs.writeFileSync(file('art',arg.id),scaled.toJPEG(88))
        if(target)target.custom=Date.now()
      }else target.image='data:image/jpeg;base64,'+scaled.toJPEG(84).toString('base64')
      break
    }
    case 'folder':{
 const {filePaths}=await dialog.showOpenDialog(win,{properties:['openDirectory']})
 if(!filePaths.length)return
 candidates.clear()
 state.folder=filePaths[0]
 save()
 await scan()
 return true
 }
 case 'stopFolder':
 delete state.folder
 candidates.clear()
 break
 case 'scan':
 await scan()
 return true
 case 'resend':
 if(!large(t)||!client||!state.bot?.owner||state.offline)throw Error('Connect your bot first')
 return client.resend(t)
 case 'openBot':
 if(/^[a-zA-Z0-9_]+$/.test(state.bot?.name||''))await shell.openExternal('https://t.me/'+state.bot.name)
 return
 case 'locate':{
 if(!large(t))return
 const {filePaths}=await dialog.showOpenDialog(win,{properties:['openFile'],filters:[{name:'Audio',extensions:['mp3','wav','ogg','m4a','aac','flac','opus','webm']}]})
 if(!filePaths.length)return
 await attach(t,filePaths[0])
 save()
 return true
 }
 case 'candidate':{
 const [id,label]=arg
 const location=candidates.get(id)?.find(f=>path.relative(state.folder,f)===label)
 if(!location || !large(find(id)))throw Error('File unavailable')
 await attach(find(id),location)
 break
 }
 case 'unlink':
 if(!large(t))return
 detach(t)
 delete t.fingerprint
 t.blocked=true
 break
 case 'automatic':
 if(!large(t))return
 delete t.blocked
 save()
 return scan()
 case 'init':
      return snapshot()
    case 'pick':
      return pick()
    case 'play':
      current = arg
      if (!arg) return
      await ensure(t)
      return 'wave://audio/' + arg
    case 'connect': {
      if (connecting || state.bot || state.offline) return
      requireLinuxKeyring()
      connecting = new Telegram(arg.trim(), state, save, merge)
      try {
        const bot = await connecting.connect()
        state.secret = safeStorage.encryptString(connecting.token).toString('base64')
        state.bot = bot
        client = connecting
      } finally {
        connecting = null
      }
      break
    }
    case 'copy':
      if (state.bot?.nonce) clipboard.writeText('/start ' + state.bot.nonce)
      return
    case 'botFather':
      await shell.openExternal('https://t.me/BotFather')
      return
    case 'open':
      if (state.bot?.nonce)
        await shell.openExternal('https://t.me/' + state.bot.name + '?start=' + state.bot.nonce)
      return
    case 'sync':
      return sync()
    case 'disconnect':
      client?.controller.abort()
      client = null
      state.bot = state.secret = null
      state.channels = {}
      state.lists=state.lists.filter(l=>!l.source||l.ids.some(id=>!find(id)?.fileId))
      for (const t of state.tracks) if (t.restored) delete t.fileId
      remove(state.tracks.filter((t) => t.fileId).map((t) => t.id))
      break
    case 'channel':
      return client?.add(arg)
    case 'syncHours':
      if ([0,1,6,24].includes(arg)) state.syncHours = arg
      break
    case 'postChannel':
      if (arg) return client?.enablePosting(Number(arg))
      if (state.bot) delete state.bot.publish
      break
    case 'postRetry':
      if (client && state.bot?.publish && !client.sending) {
        if (arg === 'skip') state.bot.publish.queue.shift()
        delete state.bot.publish.error
        client.flush().catch(report)
      }
      break
    case 'pauseChannel':
      if (state.bot?.publish?.id === Number(arg)) delete state.bot.publish
      state.channels[arg].enabled = false
      break
    case 'history':
      if (client) {
        client.history(...arg).catch(report)
        send('library', snapshot())
      }
      return
    case 'pause':
      if (client) client.paused = true
      return
    case 'settings':
      setIslandOptions(state,arg)
      for (const k of ['demo', 'offline', 'fa', 'lyrics', 'wifi', 'auto', 'favorites', 'notifications','dynamicColor','shuffleCover','glass'])
        if (typeof arg[k] === 'boolean') state[k] = arg[k]
      if ([512, 1024, 2048, 4096, 5120].includes(arg.limit)) {
        state.limit = arg.limit
        trim()
      }
      if ('offline' in arg) {
        connecting?.controller.abort()
        restore()
      }
      if (arg.favorites) for (const id of state.lists[0].ids) if (find(id)?.fileId) pin(id)
      break
    case 'clear':
      trim(true)
      break
    case 'pin':
      for (const id of arg) {
        const track = find(id)
        if (!track?.fileId) continue
        if (large(track)){if(!track.path)send('notice','Use Locate file for songs over 20 MB')}
        else pin(id)
      }
      break
    case 'cancel':
      for (const id of state.pins)
        if ((!arg && !saved(id)) || id === arg) {
          if (current !== id) transfers.get(id)?.abort()
          fs.rmSync(file('downloads', id), { force: true })
          state.pins = state.pins.filter((key) => key !== id)
        }
      break
    case 'remove':
      if (t) remove([arg])
      break
    case 'addSelection': {
      const { name, ids, create } = arg
      let list = state.lists.find((l) => l.name === name)
      if (create && list) throw Error('Playlist already exists')
      if (create && name.trim()) {
        list = { name, ids: [] }
        state.lists.push(list)
      }
      if (!list) throw Error('Playlist unavailable')
      list.ids = [...new Set([...list.ids, ...ids])]
      if (list === state.lists[0] && state.favorites) for (const id of ids) if (find(id)?.fileId) pin(id)
      break
    }
    case 'create':
      if (arg.trim() && !state.lists.some((l) => l.name === arg.trim()))
        state.lists.push({ name: arg.trim(), ids: [] })
      break
    case 'delete':
      if (arg > 0) state.lists.splice(arg, 1)
      break
    case 'toggle': {
      const [index, id] = arg
      const list = state.lists[index]
      if (list.ids.includes(id)) list.ids = list.ids.filter((k) => k !== id)
      else {
        list.ids.push(id)
        if (!index && state.favorites && find(id)?.fileId) pin(id)
      }
      break
    }
    case 'lyrics': {
      if (!t || !state.lyrics || state.offline) return []
      const raw = t.title.replace(/\.(mp3|wav|flac|ogg|m4a|aac)$/i, '')
      const unknown = ['Telegram', 'On this device'].includes(t.artist)
      const title = unknown ? raw.split(' - ').at(-1) : raw
      const params = new URLSearchParams({ track_name: title })
      if (!unknown) params.set('artist_name', t.artist)
      const response = await fetch('https://lrclib.net/api/search?' + params, {
        signal: AbortSignal.timeout(12000),
        headers: { 'User-Agent': 'Wavefold/0.5 (Desktop music player)' },
      })
      if (!response.ok) throw Error('Lyrics search failed')
      const matches = (await response.json()).filter(
        (m) =>
          m.trackName?.toLowerCase() === title.toLowerCase() &&
          (!t.seconds || Math.abs(m.duration - t.seconds) < 12),
      )
      const score = (m) =>
        Math.abs(m.duration - t.seconds) + (m.syncedLyrics ? 0 : 3) + (m.artistName === t.artist ? 0 : 20)
      return matches.sort((a, b) => score(a) - score(b))[0] || {}
    }
    default:
      throw Error('Unknown action')
  }
  save()
  if(action==='settings'){updateIsland();updateTray()}
  if (['downloadsPause','retry','priority','pin', 'addSelection', 'toggle', 'settings', 'cancel'].includes(action)) resume()
  if (action === 'connect' || (action === 'settings' && arg.offline === false)) background()
}
function showMain(mode) {
  if(!win || win.isDestroyed())return
  if(win.isMinimized())win.restore()
  if(mode==='restore' || mode==='mini')send('mode',mode)
  win.show()
  win.focus()
}

function hideMain(){
  if(win.isFullScreen()){
    const mac=process.platform==='darwin'
    if(mac)win.once('leave-full-screen',()=>{if(!quitting && !win.isDestroyed())win.hide()})
    win.setFullScreen(false)
    if(mac)return
  }
  // Keep a taskbar entry on desktops without tray support.
  if (process.platform === 'linux') win.minimize()
  else win.hide()
}

function toggleIsland(enabled){
  state.island=enabled
  save()
  updateIsland()
  updateTray()
}

function updateTray(){
  tray.setContextMenu(Menu.buildFromTemplate([
    {label:'Open Wavefold',click:()=>showMain('restore')},
    {label:'Mini player',click:()=>showMain('mini')},
    {label:'Dynamic Island',type:'checkbox',checked:!!state.island,click:item=>toggleIsland(item.checked)},
    {type:'separator'},
    ...[['Previous','prev'],['Play / Pause','toggle'],['Next','next']].map(([label,key])=>({label,click:()=>send('control',key)})),
    {type:'separator'},{label:'Quit Wavefold',click:()=>app.quit()}
  ]))
}

if (!app.requestSingleInstanceLock()) app.quit()
else {
  protocol.registerSchemesAsPrivileged([
    { scheme: 'wave', privileges: { standard: true, secure: true, stream: true, supportFetchAPI: true } },
  ])
  app.on('second-instance',()=>showMain())
  app.on('activate',()=>showMain())
  app.on('before-quit',()=>{quitting=true})
  app.on('window-all-closed',()=>app.quit())
  app.whenReady().then(() => {
    for (const area of ['cache', 'downloads', 'art', 'temp'])
      fs.mkdirSync(path.join(root, area), { recursive: true })
    state = fs.existsSync(database)
      ? JSON.parse(fs.readFileSync(database, 'utf8'))
      : {
          tracks: [],
          lists: [{ name: 'Favorites', ids: [] }],
          pins: [],
          channels: {},
          limit: 1024,
          demo: true,
        }
    protocol.handle('wave', (request) => {
      const url = new URL(request.url)
      const id = url.pathname.slice(1)
      const track = find(id)
      if (!track && !(url.hostname === 'art' && demoId(id))) return new Response(null, { status: 404 })
      const location = url.hostname === 'art' ? file('art', id) : local(track)
      const size = fs.statSync(location, { throwIfNoEntry: false })?.size
      if (!size) return new Response(null, { status: 404 })
      const range = /^bytes=([0-9]+)-([0-9]*)$/.exec(request.headers.get('range'))
      const start = range ? Number(range[1]) : 0
      const end = range?.[2] ? Math.min(Number(range[2]), size - 1) : size - 1
      if (start > end) return new Response(null, { status: 416 })
      const headers = { 'Accept-Ranges': 'bytes', 'Content-Length': String(end - start + 1) }
      if (range) headers['Content-Range'] = 'bytes ' + start + '-' + end + '/' + size
      if (track?.mime && url.hostname === 'audio') headers['Content-Type'] = track.mime
      const body = Readable.toWeb(fs.createReadStream(location, { start, end }))
      return new Response(body, { status: range ? 206 : 200, headers })
    })
    ipcMain.handle('command', async (event, ...args) => {
      if(event.sender!==win.webContents)return {error:'Unknown window'}
      try {
        return { result: await command(...args) }
      } catch (error) {
        return { error: error.message }
      }
    })
    win = new BrowserWindow({
      ...(process.platform==='darwin'?{
        titleBarStyle:'hidden',
        trafficLightPosition:{x:14,y:8},
        acceptFirstMouse:true,
      }:{}),
      width: 1230,
      height: 840,
      minWidth: 470,
      minHeight: 520,
      backgroundColor: '#0a0d0b',
      autoHideMenuBar: true,
      webPreferences: {
        preload: path.join(__dirname, 'preload.cjs'),
        sandbox: true,
        backgroundThrottling: false,
      },
    })
    win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }))
    win.webContents.on('will-navigate', (event) => event.preventDefault())
    tray=new Tray(nativeImage.createFromPath(path.join(__dirname,'ui','tray.png')).resize({width:18,height:18}))
    tray.setToolTip('Wavefold')
    updateIsland=createIsland({
      main:win,state,send,save,restore:showMain,
      disable:()=>toggleIsland(false),refresh:()=>send('library',snapshot()),
    })
    updateTray()
    if(process.platform==='win32'){
      tray.on('click',()=>showMain())
      win.on('session-end',()=>{quitting=true})
    }
    win.on('close',event=>{
      if(quitting)return
      event.preventDefault()
      hideMain()
    })
    win.loadFile('ui/index.html')
    win.on('focus', background)
    try {
      restore()
    } catch {
      dialog.showErrorBox('Wavefold', 'Cannot unlock bot token. Check your system keychain.')
    }
    let next = 0
    setInterval(() => {
      if (client && Date.now() >= next) {
        next = Date.now() + (state.bot.owner ? 30000 : 5000)
        background()
      }
    }, 1000)
  })
}
