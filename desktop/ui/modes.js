// The main audio element owns playback in every window mode.
function islandProgress(){
  return {
    id: current, position: audio.currentTime || 0,
    duration: Number.isFinite(audio.duration) ? audio.duration : tracks.get(current)?.seconds || 0,
  }
}
function sharePlayer(){
  if(!state?.island)return
  const t=tracks.get(current)
  if(!t)return wave.islandTrack(null)
  const tint=document.body.style.getPropertyValue('--tint')
  wave.islandTrack({
    ...islandProgress(), title:t.title, artist:text(t.artist), image:art(t), seed,
    tint, accent:playerAccent(tint), paused:audio.paused, loading, shuffle, liked:favorite(current),
  })
}
function updateAppearance(t){
  const backdrop=$('#ambient')
  const src=state.glass && t ? art(t) : null
  if(src && backdrop.getAttribute('src')!==src)backdrop.src=src
  if(!src)backdrop.removeAttribute('src')
  document.body.classList.toggle('glass',!!state.glass)
}
function appearanceSettings(toggle){
  const label=(en,fa)=>state.fa?fa:en
  function select(key,en,fa,choices){
    const rows=choices.map(([id,name])=>
      `<option value="${esc(id)}" ${id===state[key]?'selected':''}>${esc(name)}</option>`).join('')
    return `<label class="line"><strong>${label(en,fa)}</strong><span class="choice"><select data-option="${key}">${rows}</select>${icon('ChevronDown')}</span></label>`
  }
  return `<h3>${label('Appearance','ظاهر')}</h3>
    <div class="group">
      ${toggle('glass','Liquid Glass','Layers')}
      <small>${label('Translucent controls and softened cover art','کنترل‌های شیشه‌ای با پس‌زمینهٔ محو از کاور آهنگ')}</small>
      ${toggle('island','Dynamic Island','Pill')}
      <small>${label('Show floating playback controls while a track is open.','نمایش کنترل شناور هنگام پخش آهنگ')}</small>
      ${state.island?`<div class="islandSettings">
        ${select('islandSize','Size','اندازه',[['small',label('Small','کوچک')],['standard',label('Standard','معمولی')],['large',label('Large','بزرگ')]])}
        ${select('islandPosition','Position','موقعیت',[['top',label('Top center','بالا')],['edge',label('Attached to top edge','چسبیده به لبهٔ بالا')],['bottom',label('Bottom center','پایین')],['free',label('Free (drag anywhere)','آزاد (قابل جابه‌جایی)')]])}
        ${select('islandMonitor','Display','نمایشگر',[['primary',label('Primary display','نمایشگر اصلی')],...state.displays.map(d=>[d.id,d.label])])}
        ${toggle('islandPinned',label('Pin on top','همیشه روی پنجره‌های دیگر'),'Pin')}
        ${toggle('islandHover',label('Expand on hover','باز شدن با حرکت نشانگر'),'Maximize2')}
        ${toggle('islandPeek',label('Preview song changes','پیش‌نمایش آهنگ بعدی'),'Music')}
        ${toggle('islandHidePaused',label('Hide when paused','مخفی هنگام مکث'),'Pause')}
        ${toggle('islandTint',label('Match cover colors','هماهنگ با رنگ کاور'),'Image')}
        ${toggle('islandHideFull',label('Hide during full screen','مخفی در تمام صفحه'),'Fullscreen')}
      </div>`:''}
    </div>`
}
document.addEventListener('change',e=>{
  const option=e.target.dataset.option
  if(option)call('settings',{[option]:e.target.value})
})
wave.listen('mode',async mode=>{
  if(mode==='restore')expanded=false
  if(document.body.classList.contains('mini')!==(mode==='mini'))await act('mini')
  else player()
})
wave.listen('island-control',({action,arg})=>{
  if(!current)return
  if(action==='seek'){
    if(Number.isFinite(audio.duration))audio.currentTime=Math.max(0,Math.min(audio.duration,arg))
    return
  }
  if(action==='shuffle')return toggleQueueShuffle()
  act(action,current)
})
