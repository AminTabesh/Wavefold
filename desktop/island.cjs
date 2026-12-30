const {app, BrowserWindow, ipcMain, screen} = require('electron')
const path = require('node:path')
const {spawn} = require('node:child_process')

const defaults = {
  island: false, islandHover: true, islandPeek: true, islandHidePaused: false,
  islandHideFull: false, islandTint: true, islandSize: 'standard',
  islandPinned: true, islandPosition: 'top', islandMonitor: 'primary',
}
const scales = {small: .85, standard: 1, large: 1.15}

function islandSettings(state) {
  const values = {}
  for (const [key, fallback] of Object.entries(defaults)) {
    values[key] = typeof state[key] === typeof fallback ? state[key] : fallback
  }
  return values
}

function displays() {
  return screen.getAllDisplays().map((d,i)=>({id:String(d.id),label:d.label || 'Display '+(i+1)}))
}

function setIslandOptions(state, patch) {
  for (const [key,value] of Object.entries(patch)) {
    if (!Object.hasOwn(defaults,key)) continue
    if (typeof defaults[key]==='boolean' && typeof value==='boolean') state[key]=value
    if (key==='islandSize' && Object.hasOwn(scales,value)) state[key]=value
    if (key==='islandPosition' && ['top','bottom','edge','free'].includes(value)) state[key]=value
    if (key==='islandMonitor' && (value==='primary' || displays().some(d=>d.id===value))) state[key]=value
  }
}

// Report only whether the foreground window covers this monitor. No screen or window content is read.
function watchFullscreen(display, change) {
  const {x,y,width,height}=screen.dipToScreenRect(null,display.bounds)
  const script=`
    $ErrorActionPreference="Stop"
    Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
public static class WindowBounds {
  [StructLayout(LayoutKind.Sequential)] public struct Rect { public int Left,Top,Right,Bottom; }
  [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out Rect r);
  [DllImport("user32.dll")] public static extern IntPtr GetShellWindow();
  [DllImport("user32.dll")] public static extern bool IsZoomed(IntPtr h);
  [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
}
'@
    [void][WindowBounds]::SetProcessDPIAware()
    $r=New-Object WindowBounds+Rect
    $last=$null
    $owner=[System.Diagnostics.Process]::GetProcessById(${process.pid})
    while (!$owner.HasExited) {
      $h=[WindowBounds]::GetForegroundWindow()
      $full=($h -ne [WindowBounds]::GetShellWindow()) -and (![WindowBounds]::IsZoomed($h)) -and [WindowBounds]::GetWindowRect($h,[ref]$r) -and ($r.Left -eq ${x}) -and ($r.Top -eq ${y}) -and ($r.Right -eq ${x+width}) -and ($r.Bottom -eq ${y+height})
      if ($full -ne $last) { [Console]::WriteLine([int]$full); $last=$full }
      Start-Sleep -Milliseconds 750
    }`
  const shell=path.join(process.env.SystemRoot||'C:\\Windows','System32','WindowsPowerShell','v1.0','powershell.exe')
  const child=spawn(shell,['-NoProfile','-NonInteractive','-Command',script],{
    windowsHide:true,stdio:['ignore','pipe','ignore'],
  })
  child.stdout.setEncoding('utf8')
  child.stdout.on('data',data=>{
    const value=data.trim().at(-1)
    if(value==='1'||value==='0')change(value==='1')
  })
  child.on('error',()=>change(false))
  child.on('exit',()=>change(false))
  return ()=>child.kill()
}

function createIsland({main,state,send,save,restore,disable,refresh}) {
  let overlay, ready=false, playback, ignored=true, hiddenByOther=false
  let drag, panel
  let stopWatcher, monitorKey, configured, closing=false
  const allowed=new Set(['toggle','prev','next','favorite','shuffle'])
  const isIsland=e=>overlay && e.sender===overlay.webContents

  function visible() {
    const s=islandSettings(state)
    return s.island && playback && !(s.islandHidePaused && playback.paused && !playback.loading)
      && !(s.islandHideFull && (hiddenByOther || main.isFullScreen()))
  }

  function show() {
    if(!overlay || !ready || closing)return
    if(!visible()){
      if(overlay.isVisible()){
        overlay.webContents.send('suspend')
        overlay.hide()
      }
      return
    }
    overlay.webContents.send('track',playback)
    if(!overlay.isVisible())overlay.showInactive()
  }

  // Use the same fractional anchor in the work area, window and pill so
  // expansion grows inward at every edge without clipping any controls.
  function placement(area,width,height,anchor){
    return {
      x:area.x+Math.round((area.width-width)*anchor.x),
      y:area.y+Math.round((area.height-height)*anchor.y),
    }
  }

  function configure() {
    if(closing)return
    const s=islandSettings(state)
    const display=screen.getAllDisplays().find(d=>String(d.id)===s.islandMonitor)||screen.getPrimaryDisplay()
    const area=display.workArea
    const key=process.platform==='win32' && s.island && s.islandHideFull && playback
      ? JSON.stringify([display.id,display.bounds,display.scaleFactor]) : null
    if(key!==monitorKey){
      stopWatcher?.()
      monitorKey=key
      hiddenByOther=false
      stopWatcher=key && watchFullscreen(display,full=>{
        if(!closing && monitorKey===key){hiddenByOther=full;show()}
      })
    }
    if(!s.island || !playback){
      if(overlay)overlay.destroy()
      return
    }
    // macOS panels follow other apps into full-screen Spaces even when
    // visibleOnFullScreen is false. Window type is fixed at creation.
    const usePanel=process.platform==='darwin' && !s.islandHideFull
    if(overlay && panel!==usePanel)overlay.destroy()
    if(!overlay){
      panel=usePanel
      ready=false
      ignored=true
      overlay=new BrowserWindow({
        ...(usePanel ? {type:'panel'} : {}),
        width:440,height:216,show:false,frame:false,transparent:true,backgroundColor:'#00000000',
        hasShadow:false,resizable:false,movable:true,skipTaskbar:true,fullscreenable:false,
        minimizable:false,maximizable:false,acceptFirstMouse:true,focusable:false,
        webPreferences:{preload:path.join(__dirname,'island-preload.cjs'),sandbox:true,contextIsolation:true},
      })
      overlay.setIgnoreMouseEvents(true,{forward:true})
      overlay.setMenu(null)
      overlay.webContents.setWindowOpenHandler(()=>({action:'deny'}))
      overlay.webContents.on('will-navigate',e=>e.preventDefault())
      overlay.on('closed',()=>{drag=null;overlay=null;ready=false;configured=null})
      overlay.webContents.on('did-finish-load',()=>{ready=true;configured=null;configure()})
      overlay.loadFile(path.join(__dirname,'ui','island.html'))
    }
    const scale=Math.min(scales[s.islandSize] || 1,area.width/440,area.height/216)
    const width=Math.round(440*scale),height=Math.round(216*scale)
    const edge=s.islandPosition==='edge'
    const bottom=s.islandPosition==='bottom'
    const bounds={
      width,height,x:Math.round(area.x+(area.width-width)/2),
      y:bottom?area.y+area.height-height:area.y,
    }
    const free=s.islandPosition==='free'
    const anchor=free ? state.islandAnchor || {x:.5,y:0} : null
    if(anchor)Object.assign(bounds,placement(area,width,height,anchor))
    const config={anchor,...s,displays:displays(),glass:state.glass!==false,fa:!!state.fa,scale,edge,bottom}
    const signature=JSON.stringify([bounds,config])
    if(configured!==signature){
      overlay.setAlwaysOnTop(s.islandPinned,'floating')
      overlay.setBounds(bounds)
      if(process.platform==='darwin')overlay.setVisibleOnAllWorkspaces(true,{
        visibleOnFullScreen:!s.islandHideFull,skipTransformProcessType:true,
      })
      if(ready)overlay.webContents.send('configure',config)
      configured=signature
    }
    show()
  }

  ipcMain.on('island-track',(e,value)=>{
    if(e.sender!==main.webContents || !state.island)return
    const changed=!!playback!==!!value
    playback=value
    if(changed || !overlay)configure()
    else show()
  })
  ipcMain.on('island-time',(e,data)=>{
    if(e.sender===main.webContents && ready && overlay?.isVisible())overlay.webContents.send('time',data)
  })
  ipcMain.on('island-input',(e,action,arg)=>{
    if(!isIsland(e))return
    if(action==='setting'){
      const key=arg?.key
      if(typeof key!=='string' || key==='island' || !Object.hasOwn(defaults,key))return
      setIslandOptions(state,{[key]:arg.value})
      configure()
      save()
      return
    }
    if(action==='drag-end'){
      if(drag?.moved)save()
      drag=null
    }else if(action==='drag-start' || action==='drag'){
      if(state.islandPosition!=='free' || !Number.isFinite(arg?.x) || !Number.isFinite(arg?.y))return
      if(action==='drag-start'){
        const bounds=overlay.getBounds()
        const {workArea:area}=screen.getDisplayMatching(bounds)
        const scale=bounds.width/440
        if(!Number.isFinite(arg.width)||!Number.isFinite(arg.height))return
        drag={start:arg,area,bounds,anchor:state.islandAnchor || {x:.5,y:0},
          width:Math.max(1,area.width-arg.width*scale),
          height:Math.max(1,area.height-arg.height*scale)}
      }else if(drag){
        const clamp=n=>Math.min(1,Math.max(0,n))
        state.islandAnchor={
          x:clamp(drag.anchor.x+(arg.x-drag.start.x)/drag.width),
          y:clamp(drag.anchor.y+(arg.y-drag.start.y)/drag.height),
        }
        drag.moved=true
        const {x,y}=placement(drag.area,drag.bounds.width,drag.bounds.height,state.islandAnchor)
        overlay.setPosition(x,y)
        overlay.webContents.send('position',state.islandAnchor)
        configured=null
      }
    }else if(action==='hit'){
      if(ignored===arg){
        ignored=!arg
        overlay.setIgnoreMouseEvents(ignored,ignored?{forward:true}:{})
      }
    }else if(action==='restore'||action==='mini'){
      disable()
      restore(action)
    }else if(action==='dismiss')disable()
    else if(action==='seek' && Number.isFinite(arg))send('island-control',{action,arg})
    else if(allowed.has(action))send('island-control',{action})
  })

  for(const name of ['display-added','display-removed','display-metrics-changed']){
    screen.on(name,()=>{configure();refresh()})
  }
  main.on('enter-full-screen',show)
  main.on('leave-full-screen',show)
  app.on('before-quit',()=>{closing=true;stopWatcher?.()})
  return ()=>{
    if(!state.island)playback=null
    configure()
  }
}

module.exports={createIsland,displays,setIslandOptions,islandSettings}
