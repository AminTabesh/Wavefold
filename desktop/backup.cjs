const fs = require('node:fs')
const fsp = fs.promises
const path = require('node:path')
const {createHash, randomUUID} = require('node:crypto')
const {once} = require('node:events')
const {finished} = require('node:stream/promises')

const MAGIC = Buffer.from('WAVEBK01')
const MAX = 32 * 1024 * 1024
const bools = ['glass','fa','lyrics','shuffleCover','dynamicColor','wifi','favorites','auto','offline','notifications','demo']
const hash = () => createHash('sha256')
const integer = n => { const b = Buffer.alloc(4); b.writeUInt32BE(n); return b }
function check(ok) { if (!ok) throw Error('Invalid or incomplete Wavefold backup') }
const telegram = id => typeof id === 'string' && /^bot-[\w-]{1,200}$/.test(id)

function preferences(state) {
  const values = {}
  for (const key of bools) if (typeof state[key] === 'boolean') values[key] = state[key]
  if ([512,1024,2048,4096,5120].includes(state.limit)) values.limit = state.limit
  if ([0,1,6,24].includes(state.syncHours)) values.syncHours = state.syncHours
  return values
}

function manifest(state) {
  const indexes = new Map(state.tracks.map((t,i) => [t.id,i]))
  const lists = [...state.lists, ...Object.values(state.channels).map(c => ({
    name:c.title, ids:Object.keys(c.posts).sort((a,b)=>b-a).map(n=>c.posts[n])
  }))]
  return {
    settings: preferences({ ...Object.fromEntries(bools.map(k=>[k,false])),
      glass:true, shuffleCover:true, syncHours:0, ...state }),
    tracks:state.tracks.map(t=>({
      telegram: telegram(t.id) ? t.id : '', title:t.title, artist:t.artist, album:t.album || '',
      seconds:t.seconds || 0, edited:!!t.edited
    })),
    lists:lists.map(l=>({name:l.name, items:l.ids.filter(id=>indexes.has(id)).map(id=>indexes.get(id))}))
  }
}

async function writeBackup(destination, state, local, file) {
  const tracks = state.tracks.map(t=>[local(t),file('art',t.id)])
  const meta = Buffer.from(JSON.stringify(manifest(state)))
  check(meta.length <= MAX)
  const tmp = destination + '.' + randomUUID() + '.part'
  const stream = fs.createWriteStream(tmp, {flags:'wx',mode:0o600})
  const done = finished(stream)
  done.catch(()=>{})
  const sum = hash()
  async function write(bytes) {
    sum.update(bytes)
    if (stream.errored) throw stream.errored
    if (!stream.write(bytes)) await once(stream,'drain')
  }
  let audio = 0
  try {
    await write(MAGIC)
    await write(integer(meta.length))
    await write(meta)
    for (const pair of tracks) {
      for (const [i,location] of pair.entries()) {
        if (location && fs.statSync(location,{throwIfNoEntry:false})?.size) {
          if (!i) audio++
          for await (const bytes of fs.createReadStream(location,{highWaterMark:65536})) {
            await write(integer(bytes.length))
            await write(bytes)
          }
        }
        await write(integer(0))
      }
    }
    stream.end(sum.digest())
    await done
    await fsp.rename(tmp,destination)
    return {audio, total:tracks.length}
  } finally {
    stream.destroy()
    await done.catch(()=>{})
    await fsp.rm(tmp,{force:true})
  }
}

async function readBackup(source, folder) {
  const input = await fsp.open(source,'r')
  const sum = hash()
  async function read(n, signed = true) {
    const b = Buffer.alloc(n)
    let pos = 0
    while (pos < n) {
      const {bytesRead} = await input.read(b,pos,n-pos,null)
      check(bytesRead)
      pos += bytesRead
    }
    if (signed) sum.update(b)
    return b
  }
  async function blob(name,limit) {
    let out, total=0
    const digest=hash()
    const location=path.join(folder,name)
    try {
      while (true) {
        const n=(await read(4)).readUInt32BE()
        if (!n) break
        total+=n
        check(n<=65536 && total<=limit)
        const bytes=await read(n)
        digest.update(bytes)
        out ||= await fsp.open(location,'wx',0o600)
        await out.writeFile(bytes)
      }
      if (total) return {location, size:total, digest:digest.digest('hex')}
    } finally { await out?.close() }
  }
  try {
    check((await read(8)).equals(MAGIC))
    const length=(await read(4)).readUInt32BE()
    check(length<=MAX)
    const meta=JSON.parse((await read(length)).toString())
    check(Array.isArray(meta.tracks) && Array.isArray(meta.lists) && meta.settings)
    for (const [i,t] of meta.tracks.entries()) {
      check(typeof t.title==='string' && typeof t.artist==='string' && typeof t.album==='string' &&
        Number.isInteger(t.seconds) && t.seconds>=0 && (!t.telegram || telegram(t.telegram)))
      t.audio=await blob(i+'-audio',Number.MAX_SAFE_INTEGER)
      t.art=await blob(i+'-art',MAX)
    }
    for (const list of meta.lists) check(typeof list.name==='string' && Array.isArray(list.items) &&
      list.items.every(i=>Number.isInteger(i) && i>=0 && i<meta.tracks.length))
    check((await read(32,false)).equals(sum.digest()))
    check(!(await input.read(Buffer.alloc(1),0,1,null)).bytesRead)
    return meta
  } finally { await input.close() }
}

async function importBackup(source,state,root,local,file,applySettings=true) {
  const folder=await fsp.mkdtemp(path.join(root,'temp','backup-'))
  try {
    const meta=await readBackup(source,folder)
    const sizes=new Set(meta.tracks.filter(t=>t.audio).map(t=>t.audio.size))
    const contents=new Map()
    for (const t of state.tracks) {
      const location=local(t)
      if (!location || !sizes.has(fs.statSync(location,{throwIfNoEntry:false})?.size)) continue
      const h=hash()
      for await (const data of fs.createReadStream(location)) h.update(data)
      contents.set(h.digest('hex'),t.id)
    }
    // Only derived filenames enter app storage. Never accept paths or bot tokens from the archive.
    const library=new Map(state.tracks.map(t=>[t.id,t]))
    const initial=library.size
    const ids=meta.tracks.map(t=>{
      const id=(t.telegram && library.has(t.telegram) && t.telegram) ||
        (library.has(contents.get(t.audio?.digest)) && contents.get(t.audio?.digest)) || t.telegram || (t.audio && 'local-'+t.audio.digest)
      if (!id) return null
      const existing=library.get(id)
      const item=existing || {id, title:t.title,artist:t.artist,album:t.album,seconds:t.seconds,
        edited:t.edited===true, restored:true}
      if (t.audio) {
        contents.set(t.audio.digest,id)
        const dest=file('downloads',id)
        if (!fs.existsSync(dest) && (!item.path || !fs.existsSync(item.path))) {
          fs.renameSync(t.audio.location,dest)
          if (item.path) delete item.path
        }
        if (telegram(id) && t.audio.size>20*1024*1024 && !item.path) item.path=dest
        if (telegram(id)) item.restored=true
        item.bytes ||= t.audio.size
        if (telegram(id) && !state.pins.includes(id)) state.pins.push(id)
      }
      const art=file('art',id)
      if (t.art && !fs.existsSync(art)) {
        fs.renameSync(t.art.location,art)
        item.custom=Date.now()
      }
      library.set(id,item)
      return id
    })
    state.tracks=[...library.values()]
    for (const {name,items} of meta.lists) {
      let list=state.lists.find(l=>l.name===name)
      if (!list) state.lists.push(list={name,ids:[]})
      list.ids=[...new Set([...list.ids,...items.map(i=>ids[i]).filter(Boolean)])]
    }
    if (applySettings) Object.assign(state,preferences(meta.settings))
    if (state.tracks.length) state.demo=false
    return {added:library.size-initial, total:ids.length, audio:meta.tracks.filter(t=>t.audio).length}
  } finally { await fsp.rm(folder,{recursive:true,force:true}) }
}
module.exports={writeBackup,importBackup}
