const test = require('node:test')
const assert = require('node:assert/strict')
const { Telegram, channelRef } = require('./telegram.cjs')

const privateMessage = {
  chat: { id: 45, type: 'private' },
  from: { id: 45 },
}
const audio = { file_id: 'download', file_unique_id: 'song', title: 'Track' }

test('a private start code pairs one sender and only accepts their unprotected audio', async () => {
  const state = { bot: { nonce: 'one-use', name: 'player', offset: 0 }, channels: {} }
  const tracks = []
  const bot = new Telegram(
    'fake',
    state,
    () => {},
    (batch) => tracks.push(...batch),
  )
  const messages = [
    { ...privateMessage, text: '/start wrong' },
    { ...privateMessage, text: '/start one-use', chat: { type: 'group', id: 45 } },
    { ...privateMessage, audio },
    { ...privateMessage, text: '/start@Player one-use' },
    { ...privateMessage, audio, from: { id: 87 } },
    { ...privateMessage, audio, has_protected_content: true },
    { ...privateMessage, audio },
  ]
  bot.call = async () => messages.map((message, index) => ({ message, update_id: index + 10 }))
  await bot.sync()
  assert.equal(state.bot.owner, 45)
  assert.equal(state.bot.nonce, undefined)
  assert.equal(state.bot.offset, 17)
  assert.deepEqual(
    tracks.map((track) => track.id),
    ['bot-song'],
  )
})

test('failed library writes leave the polling offset available for retry', async () => {
  const state = { bot: { owner: 45, offset: 20 }, channels: {} }
  const bot = new Telegram(
    'fake',
    state,
    () => {
      throw Error('disk full')
    },
    () => {},
  )
  bot.call = async () => [{ message: { ...privateMessage, audio }, update_id: 24 }]
  await assert.rejects(bot.sync(), /disk full/)
  assert.equal(state.bot.offset, 20)
  assert.equal(bot.busy, false)
})

test('channel updates require administrator access for both parties', async () => {
  assert.deepEqual(channelRef('https://t.me/c/123456/12?single'), ['-100123456', 12])
  const state = { bot: { owner: 45, id: 99, offset: 0 }, channels: {} }
  const tracks = []
  const bot = new Telegram(
    'fake',
    state,
    () => {},
    (batch) => tracks.push(...batch),
  )
  const chat = { type: 'channel', id: -100123456, title: 'Channel' }
  let ownerRole = 'member'
  bot.call = async (method, args) => {
    if (method === 'getChat') return chat
    if (method === 'getChatMember') return { status: args.user_id === 99 ? 'administrator' : ownerRole }
    return [{ update_id: 2, channel_post: { chat, message_id: 12, audio } }]
  }
  await bot.sync()
  assert.equal(tracks.length, 0)
  ownerRole = 'creator'
  await bot.sync()
  assert.equal(state.channels[chat.id].posts[12], 'bot-song')
  assert.equal(tracks.length, 1)
})

test('resend uses the paired chat and the original Telegram file type', async () => {
  const state={bot:{owner:45}}
  const bot=new Telegram('fake',state,()=>{},()=>{})
  const sent=[]
  bot.call=async(method,params)=>sent.push([method,params])
  await bot.resend({fileId:'audio-id',document:false})
  await bot.resend({fileId:'doc-id',document:true})
  assert.deepEqual(sent,[
    ['sendAudio',{chat_id:45,audio:'audio-id',disable_notification:'true'}],
    ['sendDocument',{chat_id:45,document:'doc-id',disable_notification:'true'}],
  ])
  state.offline=true
  await assert.rejects(bot.resend({fileId:'a'}))
  assert.equal(sent.length,2)
})

test('schedules respect elapsed time while pairing and manual sync remain immediate',async ()=>{
  const state={syncHours:6, bot:{last:1000,owner:45},channels:{}}
  const bot=new Telegram('fake',state,()=>{},()=>{})
  bot.call=async()=>[]
  assert.equal(bot.due(1001),false)
  assert.equal(bot.due(1000+6*3600000),true)
  await bot.sync()
  assert.ok(state.bot.last>1000)
  delete state.bot.owner
  assert.equal(bot.due(state.bot.last),true)
})

test('posting requires write permission and skips repeats, history and channel echoes',async ()=>{
  const chat={type:'channel',id:-100123456,title:'Channel'}
  const channel={...chat,enabled:true,posts:{},latest:0}
  const state={bot:{owner:45,id:99,offset:0},channels:{[chat.id]:channel},tracks:[]}
  const bot=new Telegram('fake',state,()=>{},batch=>state.tracks.push(...batch))
  let allowed=false, updates=[]
  const sent=[]
  bot.call=async(method,args)=>{
    if(method==='getChat') return chat
    if(method==='getChatMember') return {status:'administrator',can_post_messages:allowed}
    if(method==='getUpdates') return updates
    if(method==='sendAudio') { sent.push(args); return {message_id:55} }
    throw Error(method)
  }
  await assert.rejects(bot.enablePosting(chat.id))
  assert.equal(state.bot.publish,undefined)
  allowed=true
  await bot.enablePosting(chat.id)
  const message={...privateMessage,audio,date:state.bot.publish.since+1}
  updates=[{message,update_id:1},{message,update_id:2},
    {channel_post:{chat,message_id:15,audio:{...audio,file_unique_id:'incoming'}},update_id:3}]
  await bot.sync()
  assert.equal(sent.length,1)
  assert.equal(sent[0].chat_id,chat.id)
  assert.equal(channel.posts[55],'bot-song')
  updates=[{channel_post:{chat,message_id:55,audio},update_id:4},{message,update_id:5}]
  await bot.sync()
  assert.equal(sent.length,1)
  assert.equal(channel.posts[15],'bot-incoming')
  assert.equal(state.tracks.filter(t=>t.id==='bot-song').length,3)
  const local={id:'a',path:__filename}
  bot.enqueue([local,local])
  state.tracks.push(local)
  allowed=false
  await bot.flush()
  assert.deepEqual(state.bot.publish.queue,['a'])
  assert.match(state.bot.publish.error,/permission/)
})
