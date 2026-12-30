const shortcuts = {toggle:'Space',prev:'ArrowLeft',next:'ArrowRight',favorite:'KeyF',search:'Slash',mini:'KeyM',islandMode:'KeyI',fullscreen:'KeyV',...JSON.parse(localStorage.keysWave||'{}')}
const keyLabels={toggle:'Play / Pause',prev:'Previous',next:'Next',favorite:'Favorite',search:'Search',mini:'Mini player',islandMode:'Dynamic Island',fullscreen:'Full screen'}
const verseStyle = {size:20,offset:0,align:'start',color:'#ffffff',...JSON.parse(localStorage.verseStyle||'{}')}
function applyVerse(){
  for(const [key,value] of Object.entries(verseStyle))
    document.body.style.setProperty('--verse-'+key,value+(key==='size'?'px':''))
  localStorage.verseStyle=JSON.stringify(verseStyle)
}
applyVerse()
function keyMenu(){
  showPanel('Keyboard shortcuts',Object.entries(shortcuts).map(([action,key])=>
    '<label class="line"><strong>'+tr(keyLabels[action])+'</strong><input readonly class="capture" data-key="'+action+'" value="'+esc(key)+'"></label>').join('')+'<small>Click a key, then press its replacement.</small>')
}
function verseMenu(){
  showPanel('Lyrics style',`
    <label>Text size · ${verseStyle.size} px</label>
    <div class="presets">${[16,20,24,28,32].map(n=>link('verseSize',String(n),n,n===verseStyle.size?'primary':'')).join('')}</div>
    <div class="wrap">${link('verseAlign','Alignment')}${link('verseColor','Color')}</div>
    <label>Timing · ${verseStyle.offset} ms</label>
    <div class="wrap">${[-250,0,250].map(n=>link('verseTime',n===0?'Reset':String(n),n)).join('')}</div>`)
}
function editDetails(id){
  const t=tracks.get(id)
  showPanel('Edit details','<form class="details" data-form="edit" data-id="'+esc(id)+'">'+
    ['title','artist','album'].map(key=>`<label>${tr(key[0].toUpperCase()+key.slice(1))}<input name="${key}" maxlength="200" value="${esc(t[key])}" ${key==='title'?'required':''}></label>`).join('')+
    '<button class="link primary">Save</button></form>'+link('songArt','Choose artwork',id))
}
function storageReport(){
  const rows=state.tracks.filter(t=>t.stored)
  const total=items=>(items.reduce((sum,t)=>sum+t.stored,0)/1048576).toFixed(1)+' MB'
  const line=(name,items)=>`<div class="line"><strong>${esc(name)}</strong><small>${total(items)}</small></div>`
  const group=Object.groupBy(rows,t=>t.fileName?.split('.').at(-1)?.toUpperCase()||t.mime||'Audio')
  showPanel('Storage',line('Telegram',rows)+'<h3>Format</h3>'+Object.entries(group).map(([k,v])=>line(k,v)).join('')+
    '<h3>Playlists & sources</h3>'+[...state.lists,...Object.values(state.channels).map(c=>({name:c.title,ids:channelKeys(c)}))].map(l=>line(l.name,rows.filter(t=>l.ids.includes(t.id)))).join('')+
    '<small>Saved and cached audio only. Playlists can overlap.</small>')
}
function matchingReview(){
  const items=state.tracks.filter(t=>t.large&&!t.linked)
  return items.length?`<details><summary>Review unmatched · ${items.length}</summary>${items.map(t=>`<div class="line">${info(t)}${button('match','FolderOpen','Locate file',t.id)}</div>`).join('')}</details>`:''
}

document.body.classList.toggle('mac',wave.mac)
function lyricDirection(line){
  return /[ء-يپچژگکیۀآ]/u.test(line)?'rtl':'auto'
}
function playerAccent(tint){
  if(!tint)return '#35f47b'
  const rgb=tint.startsWith('#')?tint.slice(1).match(/../g).map(x=>parseInt(x,16)):tint.match(/[0-9]+/g).map(Number)
  const min=Math.min(...rgb),span=Math.max(...rgb)-min
  if(span<9)return '#dbe6ef'
  const base=rgb.map(v=>(v-min)/span)
  const floor=base[1]<.35?148:92
  return '#'+base.map(v=>Math.round(floor+v*(255-floor)).toString(16).padStart(2,'0')).join('')
}
let primaryColor='#35f47b'
function applyAccent(tint){
  primaryColor=playerAccent(state.dynamicColor?tint:null)
  const style=document.documentElement.style
  style.setProperty('--green',primaryColor)
  style.setProperty('--sea',state.dynamicColor&&tint?'color-mix(in srgb,var(--green) 78%,white)':'#56ef99')
}
