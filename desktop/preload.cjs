const { contextBridge, ipcRenderer } = require('electron')
contextBridge.exposeInMainWorld('wave', {
  mac: process.platform==='darwin',
  islandTrack: value=>ipcRenderer.send('island-track',value),
  islandTime: value=>ipcRenderer.send('island-time',value),
  call: (...args) => ipcRenderer.invoke('command', ...args),
  listen: (name, fn) => {
    if (['mode','island-control','control','progress', 'notice', 'library'].includes(name)) ipcRenderer.on(name, (_, data) => fn(data))
  },
})
