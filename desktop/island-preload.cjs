const {contextBridge,ipcRenderer}=require('electron')
contextBridge.exposeInMainWorld('island',{
  on(event,fn){
    if(['configure','position','track','time','suspend'].includes(event))ipcRenderer.on(event,(_,value)=>fn(value))
  },
  input:(action,arg)=>ipcRenderer.send('island-input',action,arg),
})
