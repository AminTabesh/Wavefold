const fs=require('node:fs/promises')
const path=require('node:path')
const large=t=>!!t?.fileId && t.bytes>20*1024*1024
const key=s=>s?.trim().toLowerCase().replaceAll('ي','ی').replaceAll('ك','ک')
function matches(t,name,size,{title,artist,seconds}){
 if(!large(t)||size!==t.bytes)return false
 const close=t.seconds && seconds && Math.abs(t.seconds-seconds)<=2
 if(t.seconds && seconds && !close)return false
 if(t.fileName && key(name)===key(t.fileName))return true
 if(!key(t.title)||key(t.title)==='audio')return false
 if(!t.fileName && key(t.title)===key(name))return true
 return key(title)===key(t.title) && !!(close || (artist && key(artist)===key(t.artist)))
}
async function fingerprint(location){
 const hash=require('node:crypto').createHash('sha256')
 for await(const chunk of require('node:fs').createReadStream(location))hash.update(chunk)
 return hash.digest('hex')
}
async function scanFolder(root,tracks,read){
 const results=new Map(), sizes=new Map()
 for(const t of tracks){
 if(!sizes.has(t.bytes))sizes.set(t.bytes,[])
 sizes.get(t.bytes).push(t)
 }
 const folders=[root]
 while(folders.length){
 const dir=folders.pop()
 for(const entry of await fs.readdir(dir,{withFileTypes:true})){
 const location=path.join(dir,entry.name)
 if(entry.isDirectory()) folders.push(location)
 if(!entry.isFile()||!/\.(mp3|wav|ogg|m4a|aac|flac|opus|webm)$/i.test(entry.name))continue
 const stat=await fs.stat(location).catch(()=>null)
 const possible=sizes.get(stat?.size)
 if(!possible)continue
 const meta=await read(location).catch(()=>null)
 if(!meta)continue
 const hash=possible.some(t=>t.fingerprint)?await fingerprint(location).catch(()=>null):null
 for(const t of possible)if(t.fingerprint?t.fingerprint===hash:matches(t,entry.name,stat.size,meta)){
 if(!results.has(t.id))results.set(t.id,[])
 results.get(t.id).push(location)
 }
 }
 }
 return results
}
module.exports={fingerprint,large,matches,scanFolder}
