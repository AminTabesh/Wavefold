const test=require('node:test')
const assert=require('node:assert/strict')
const fs=require('node:fs')
const path=require('node:path')
const os=require('node:os')
const {writeBackup,importBackup}=require('./backup.cjs')

function environment(t) {
  const root=fs.mkdtempSync(path.join(os.tmpdir(),'wavefold-transfer-'))
  t.after(()=>fs.rmSync(root,{recursive:true,force:true}))
  for (const area of ['downloads','temp','art']) fs.mkdirSync(path.join(root,area))
  const file=(area,id)=>path.join(root,area,id)
  const local=t=>t.path || file('downloads',t.id)
  const dest=path.join(root,'library.wavefold')
  const state={tracks:[],channels:{},pins:[],lists:[{name:'Favorites',ids:[]}],glass:true}
  return {root,file,local,dest,state}
}

test('backups merge media and playlists, exclude credentials and never repost',async t=>{
  const source=environment(t)
  const target=environment(t)
  const audio=Buffer.alloc(150000,0x4a)
  const song={id:'bot-original',title:'Song',artist:'Artist',seconds:42,fileId:'secret-file'}
  Object.assign(source.state,{
    tracks:[song,{...song,id:'bot-cloud'},{...song,id:'local',path:source.file('downloads','local')}],
    secret:'secret-token',bot:{owner:1,publish:{id:2}},syncHours:6,glass:false,
    lists:[{name:'Favorites',ids:['bot-original','local','bot-cloud']}],
    channels:{1:{title:'Channel',posts:{2:'bot-original'}}},
  })
  fs.writeFileSync(source.local(song),audio)
  fs.writeFileSync(source.file('art',song.id),'cover')
  fs.writeFileSync(source.file('downloads','local'),'existing audio')
  await writeBackup(source.dest,source.state,source.local,source.file)
  assert.ok(!fs.readFileSync(source.dest).includes('secret-'))
  const state=target.state
  state.tracks.push({id:'existing',title:'My edit',path:target.file('downloads','sample')})
  state.bot={publish:{id:5,queue:[]}}
  fs.writeFileSync(state.tracks[0].path,'existing audio')
  state.lists[0].ids.push('existing')
  const restore=settings=>importBackup(source.dest,state,target.root,target.local,target.file,settings)
  assert.equal((await restore(false)).added,2)
  assert.equal(state.glass,true)
  assert.equal((await restore(true)).added,0)
  assert.equal(state.glass,false)
  assert.equal(state.syncHours,6)
  assert.equal(state.tracks[0].title,'My edit')
  assert.deepEqual(state.lists[0].ids,['existing','bot-original','bot-cloud'])
  assert.deepEqual(state.lists[1],{name:'Channel',ids:['bot-original']})
  assert.deepEqual(state.bot.publish,{id:5,queue:[]})
  assert.deepEqual(fs.readFileSync(target.local(song)),audio)
  assert.equal(fs.readFileSync(target.file('art',song.id),'utf8'),'cover')
  const previous=structuredClone(state)
  const bad=fs.readFileSync(source.dest)
  bad[bad.length-1]^=1
  fs.writeFileSync(source.dest,bad)
  await assert.rejects(restore(true))
  assert.deepEqual(state,previous)
  assert.deepEqual(fs.readdirSync(path.join(target.root,'temp')),[])
})

test('shared Android archive restores on desktop',async t=>{
  const {state,root,local,file}=environment(t)
  const result=await importBackup(path.join(__dirname,'../app/src/test/resources/transfer.wavefold'),state,root,local,file)
  assert.equal(result.added,1)
  assert.equal(state.tracks[0].title,'نمونه')
  assert.equal(state.syncHours,6)
  assert.deepEqual(fs.readFileSync(file('downloads','bot-abc')),Buffer.from([1,2,3,4]))
})
