const $=s=>document.querySelector(s)
const pill=$('main'),slider=$('input'),meter=$('canvas')
let options={},track,pressed=false,hover=false,peek,collapseTimer,lastHit=false
const time=sec=>Math.floor(sec/60)+':'+String(Math.floor(sec%60)).padStart(2,'0')

let drag, suppressClick=false
const point=e=>({x:e.screenX,y:e.screenY})
pill.addEventListener('pointerdown',e=>{
  suppressClick=false
  if(!options.anchor || e.button!==0 || e.target.closest('button,input'))return
  if(pill.classList.contains('open') && !e.target.closest('#top'))return
  drag=point(e)
  e.target.setPointerCapture(e.pointerId)
  island.input('drag-start',{...drag,width:pill.offsetWidth,height:pill.offsetHeight})
})
pill.addEventListener('pointermove',e=>{
  if(!drag)return
  if(!suppressClick && Math.hypot(e.screenX-drag.x,e.screenY-drag.y)<4)return
  suppressClick=true
  pill.classList.add('dragging')
  island.input('drag',point(e))
})
function finishDrag(){
  if(!drag)return
  drag=null
  pill.classList.remove('dragging')
  island.input('drag-end')
}
pill.addEventListener('lostpointercapture',finishDrag)

const settings=$('#settings')
let page='layout'
function showSettings(visible){
  if(visible===!settings.inert)return
  if(visible){
    page='layout'
    renderSettings()
  }
  $('#player').inert=visible
  settings.inert=!visible
  $('[data-key=settings]').setAttribute('aria-expanded',String(visible))
}

function renderSettings(){
  const label=(en,fa)=>options.fa?fa:en
  function add(parent,tag,text){
    const el=document.createElement(tag)
    if(text)el.textContent=text
    parent.append(el)
    return el
  }
  function symbol(parent,name){
    parent.insertAdjacentHTML('beforeend','<svg viewBox="0 0 24 24" aria-hidden="true">'+icons[name]+'</svg>')
  }
  function change(key,value){
    if(options[key]===value)return
    island.input('setting',{key,value})
    options[key]=value
    renderSettings()
  }
  function row(name,icon,tag='div'){
    const el=add(settings,tag)
    el.className='setting-row'
    symbol(el,icon)
    add(el,'span',name)
    return el
  }
  function toggle(key,name,icon){
    const button=row(name,icon,'button')
    button.dataset.option=key
    button.setAttribute('role','switch')
    button.setAttribute('aria-checked',String(options[key]))
    button.onclick=()=>change(key,!options[key])
  }
  function select(key,name,icon,values){
    const group=add(row(name,icon),'div')
    group.className='segments'
    group.dataset.option=key
    group.setAttribute('role','group')
    group.setAttribute('aria-label',name)
    for(const [value,title] of values){
      const button=add(group,'button')
      button.dataset.value=value
      button.setAttribute('aria-pressed',String(options[key]===value))
      if(key==='islandPosition'){
        button.title=title
        button.setAttribute('aria-label',title)
        if(value==='free')button.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 2v20M2 12h20M8 6l4-4 4 4M8 18l4 4 4-4M6 8l-4 4 4 4M18 8l4 4-4 4"/></svg>'
        else add(button,'span')
      }else button.textContent=title
      button.onclick=()=>change(key,value)
    }
  }
  settings.dir=options.fa?'rtl':'ltr'
  settings.replaceChildren()
  const header=add(settings,'header')
  const display=label('Display','نمایشگر')
  if(page==='display'){
    const back=add(header,'button')
    symbol(back,options.fa?'ChevronRight':'ChevronLeft')
    add(back,'span',display)
    back.onclick=()=>{page='layout';renderSettings()}
  }else{
    for(const [id,title] of [['layout',label('Layout','چیدمان')],['behavior',label('Behavior','رفتار')]]){
      const tab=add(header,'button',title)
      tab.dataset.page=id
      tab.setAttribute('aria-pressed',String(page===id))
      tab.onclick=()=>{page=id;renderSettings()}
    }
  }
  const done=add(header,'button',label('Done','تمام'))
  done.className='done'
  done.onclick=()=>showSettings(false)
  const monitors=[{id:'primary',label:label('Primary display','نمایشگر اصلی')},...options.displays]
  const current=monitors.find(d=>d.id===options.islandMonitor)||monitors[0]
  if(page==='display'){
    const list=add(settings,'div')
    list.className='values'
    for(const d of monitors){
      const button=add(list,'button',d.label)
      if(d===current)symbol(button,'Check')
      button.onclick=()=>{
        page='layout'
        if(options.islandMonitor===d.id)renderSettings()
        else change('islandMonitor',d.id)
      }
    }
  }else if(page==='layout'){
    select('islandPosition',label('Position','موقعیت'),'Pill',[
      ['top',label('Top center','بالا')],['edge',label('Top edge','لبهٔ بالا')],
      ['bottom',label('Bottom center','پایین')],['free',label('Free (drag anywhere)','آزاد (قابل جابه‌جایی)')],
    ])
    select('islandSize',label('Size','اندازه'),'Maximize2',[
      ['small',label('Small','کوچک')],['standard',label('Standard','معمولی')],['large',label('Large','بزرگ')],
    ])
    const monitor=row(display,'Monitor','button')
    monitor.dataset.option='islandMonitor'
    add(monitor,'em',current.label)
    symbol(monitor,options.fa?'ChevronLeft':'ChevronRight')
    monitor.onclick=()=>{page='display';renderSettings()}
    toggle('islandPinned',label('Pin on top','همیشه در بالا'),'Pin')
  }else{
    toggle('islandHover',label('Expand on hover','باز شدن با نشانگر'),'Maximize2')
    toggle('islandPeek',label('Preview song changes','پیش‌نمایش آهنگ'),'Music')
    toggle('islandHidePaused',label('Hide when paused','مخفی هنگام مکث'),'Pause')
    toggle('islandTint',label('Match cover colors','رنگ کاور'),'Image')
    toggle('islandHideFull',label('Hide in full screen','مخفی در تمام صفحه'),'Fullscreen')
  }
}
settings.onclick=e=>e.stopPropagation()

function expand(value) {
  if(drag)return
  clearTimeout(collapseTimer)
  if(!value)showSettings(false)
  pill.classList.toggle('open',value)
}
function leave(){
  if(!pressed && !peek){
    clearTimeout(collapseTimer)
    collapseTimer=setTimeout(()=>{if(!hover&&!pressed)expand(false)},260)
  }
}
function hit(inside){
  if(lastHit!==inside){
    lastHit=inside
    island.input('hit',inside)
  }
}
window.addEventListener('mousemove',e=>{
  const inside=pill.contains(e.target)
  hit(inside||pressed||!!drag)
  if(hover===inside)return
  hover=inside
  if(!inside)leave()
  else if(options.islandHover)expand(true)
  else clearTimeout(collapseTimer)
})
document.addEventListener('mouseleave',()=>{
  hover=false
  if(!pressed&&!drag)hit(false)
  leave()
})
pill.addEventListener('click',e=>{
  if(suppressClick)return
  if(!pill.classList.contains('open'))return expand(true)
  const button=e.target.closest('button')
  if(button?.dataset.key==='settings')return showSettings(true)
  if(button)return island.input(button.dataset.key)
  if(e.target.closest('#top'))island.input('restore')
})
slider.onpointerdown=()=>{pressed=true}
function release(){
  finishDrag()
  pressed=false
  if(!hover){hit(false);leave()}
}
window.addEventListener('pointerup',release)
window.addEventListener('pointercancel',release)
slider.oninput=()=>paint(+slider.value)
slider.onchange=()=>island.input('seek',+slider.value)
function paint(position){
  $('time').textContent=time(position)
  $('time:last-child').textContent=time(+slider.max)
  paintTimeline(meter,position/(+slider.max||1),track?.seed||0,pressed,
    getComputedStyle(pill).getPropertyValue('--accent').trim())
}
new ResizeObserver(()=>paint(+slider.value)).observe(meter)

function icon(key,name,en,fa,on=false){
  const button=$('[data-key='+key+']')
  if(button.dataset.icon!==name){
    button.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true">'+icons[name]+'</svg>'
    button.dataset.icon=name
  }
  button.title=options.fa?fa:en
  button.setAttribute('aria-label',button.title)
  button.classList.toggle('active',on)
}
function render(){
  if(!track)return
  const {title,artist,image,paused,liked,shuffle}=track
  if($('img').getAttribute('src')!==image)$('img').src=image
  $('strong').textContent=title
  $('small').textContent=artist
  pill.classList.add('ready')
  pill.classList.toggle('playing',!paused)
  pill.style.setProperty('--accent',options.islandTint?track.accent:'#56ef99')
  pill.style.setProperty('--tint',options.islandTint?track.tint:'#254837')
  icon('favorite','Heart',liked?'Remove from favorites':'Favorite','علاقه‌مندی',liked)
  icon('shuffle','Shuffle','Shuffle','پخش تصادفی',shuffle)
  icon('prev','SkipBack','Previous','قبلی')
  icon('next','SkipForward','Next','بعدی')
  icon('toggle',paused?'Play':'Pause',paused?'Play':'Pause',paused?'پخش':'مکث')
  icon('settings','Ellipsis','Island settings','تنظیمات جزیره')
  icon('restore','Maximize2','Open Wavefold','باز کردن برنامه')
  icon('mini','PictureInPicture2','Mini player','پخش‌کننده کوچک')
  icon('dismiss','X','Turn off Dynamic Island','خاموش کردن جزیره')
}
island.on('suspend',()=>{
  finishDrag()
  hover=pressed=false
  hit(false)
  clearTimeout(peek)
  peek=null
  expand(false)
})
function position(anchor){
  document.body.classList.toggle('free',!!anchor)
  if(!anchor)return
  for(const axis of ['x','y'])document.body.style.setProperty('--'+axis,100*anchor[axis]+'%')
}
island.on('position',position)
island.on('configure',value=>{
  options=value
  if(!settings.inert)renderSettings()
  position(value.anchor)
  document.documentElement.lang=value.fa?'fa':'en'
  slider.setAttribute('aria-label',value.fa?'جابه‌جایی در آهنگ':'Seek')
  document.body.style.setProperty('--scale',value.scale)
  for(const name of ['bottom','edge','glass'])document.body.classList.toggle(name,value[name])
  render()
})
island.on('track',value=>{
  const changed=track?.id!==value.id
  track=value
  render()
  if(changed){
    clearTimeout(peek)
    peek=null
    if(options.islandPeek){
      expand(true)
      peek=setTimeout(()=>{peek=null;if(!hover&&!pressed)expand(false)},2700)
    }
  }
  progress(value)
})
function progress(value){
  if(pressed||value.id!==track?.id)return
  slider.max=value.duration||0
  slider.value=value.position
  slider.disabled=!value.duration
  paint(value.position)
}
island.on('time',progress)
