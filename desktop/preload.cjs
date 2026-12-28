const { contextBridge, ipcRenderer } = require('electron')
contextBridge.exposeInMainWorld('wave', {
  mac: process.platform==='darwin',
  call: (...args) => ipcRenderer.invoke('command', ...args),
  listen: (name, fn) => {
    if (['control','progress', 'notice', 'library'].includes(name)) ipcRenderer.on(name, (_, data) => fn(data))
  },
})
