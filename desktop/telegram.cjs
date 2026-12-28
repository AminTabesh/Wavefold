const { randomBytes } = require('node:crypto')
const { setTimeout: wait } = require('node:timers/promises')

function audio(message) {
  if (!message || message.has_protected_content) return
  const doc = message.document
  const file =
    message.audio ||
    (doc &&
      (/^audio\//.test(doc.mime_type) || /\.(mp3|wav|flac|m4a|ogg|opus|aac)$/i.test(doc.file_name)) &&
      doc)
  if (!file?.file_id) return
  return {
    id: 'bot-' + file.file_unique_id,
    fileId: file.file_id,
    document: !message.audio,
    fileName:file.file_name || "",
    bytes: file.file_size || 0,
    title: file.title || file.file_name || 'Audio',
    artist: file.performer || 'Telegram',
    seconds: file.duration || 0,
  }
}

function pairingId(message, bot) {
  if (
    !bot.nonce ||
    message?.chat?.type !== 'private' ||
    !message.from?.id ||
    message.from.is_bot ||
    message.chat.id !== message.from.id
  )
    return
  const [cmd, value, extra] = (message.text || '').trim().split(/\s+/)
  if (
    !extra &&
    value === bot.nonce &&
    ['/start', '/start@' + bot.name.toLowerCase()].includes(cmd.toLowerCase())
  )
    return message.from.id
}

function channelRef(input) {
  const clean = input.trim().split('?')[0].replace(/\/$/, '')
  if (/^-100\d{5,16}$/.test(clean)) return [clean, 0]
  const match = clean.match(/^(?:(?:https?:\/\/)?t\.me\/)?@?([a-z][\w]{3,31}|c\/\d{5,16})(?:\/(\d+))?$/i)
  if (!match) throw Error('Enter a channel username or a Telegram post link')
  return [match[1].startsWith('c/') ? '-100' + match[1].slice(2) : '@' + match[1], Number(match[2]) || 0]
}

class Telegram {
  constructor(token, state, save, merge) {
    this.token = token
    this.state = state
    this.save = save
    this.merge = merge
    this.controller = new AbortController()
  }

  async call(method, params = {}) {
    if (this.state.offline) throw Error('Offline')
    const signal = AbortSignal.any([this.controller.signal, AbortSignal.timeout(30000)])
    const response = await fetch('https://api.telegram.org/bot' + this.token + '/' + method, {
      method: 'POST',
      body: new URLSearchParams(params),
      redirect: 'error',
      signal,
    })
    const data = await response.json()
    signal.throwIfAborted()
    if (!data.ok) {
      const error = Error((data.description || 'Telegram error').replaceAll(this.token, '…'))
      error.code = data.error_code
      error.retry = data.parameters?.retry_after
      throw error
    }
    return data.result
  }

  async resend(track) {
    const owner=this.state.bot?.owner
    if(!owner || !track.fileId || this.state.offline)throw Error('Connect your bot first')
    const send=document=>this.call(document?'sendDocument':'sendAudio',{
      chat_id:owner,[document?'document':'audio']:track.fileId,disable_notification:'true'
    })
    try{await send(track.document===true)}
    catch(error){
      if(track.document!=null || error.code!==400)throw error
      await send(true)
    }
  }

  async connect() {
    if (!/^\d+:[\w-]{20,}$/.test(this.token)) throw Error('Check the bot token')
    const me = await this.call('getMe')
    return { name: me.username, id: me.id, nonce: randomBytes(24).toString('hex'), offset: 0 }
  }

  async verify(id) {
    const { bot, channels } = this.state
    const chat = await this.call('getChat', { chat_id: id })
    const role = async (user_id) => (await this.call('getChatMember', { chat_id: chat.id, user_id })).status
    if (
      chat.type !== 'channel' ||
      chat.has_protected_content ||
      (await role(bot.id)) !== 'administrator' ||
      !['creator', 'administrator'].includes(await role(bot.owner))
    ) {
      throw Object.assign(Error('Both you and the bot must be admins of an unprotected channel.'), {
        code: 403,
      })
    }
    const channel = (channels[chat.id] ||= { id: chat.id, posts: {}, latest: 0, enabled: true })
    channel.title = chat.title
    return channel
  }

  async add(input) {
    const [address, post] = channelRef(input)
    const channel = await this.verify(address)
    channel.enabled = true
    channel.latest = Math.max(channel.latest, post)
    this.save()
  }

  post(channel, number, track) {
    if (!channel?.enabled || !number) return
    channel.latest = Math.max(channel.latest, number)
    if (track) channel.posts[number] = track.id
    else delete channel.posts[number]
  }

  async sync() {
    if (this.busy) return
    this.busy = true
    const { bot, channels } = this.state
    try {
      let updates
      do {
        updates = await this.call('getUpdates', {
          offset: bot.offset,
          allowed_updates: JSON.stringify([
            'message',
            'channel_post',
            'edited_channel_post',
            'my_chat_member',
          ]),
        })
        const incoming = []
        const checked = new Set()
        for (const update of updates) {
          const message = update.message
          if (!bot.owner) {
            bot.owner = pairingId(message, bot)
            if (bot.owner) delete bot.nonce
          }
          if (!bot.owner) continue
          if (message?.chat.type === 'private' && message.from?.id === bot.owner) {
            const track = audio(message)
            if (!track) continue
            incoming.push(track)
            const origin = message.forward_origin
            const chat=origin?.chat || origin?.sender_chat || message.forward_from_chat
            if(chat?.id && chat.title)track.origin={id:chat.id,title:chat.title}
            if (origin?.type === 'channel') this.post(channels[origin.chat.id], origin.message_id, track)
          }
          const post = update.channel_post || update.edited_channel_post || update.my_chat_member
          if (post?.chat.type !== 'channel') continue
          const id = post.chat.id
          if (channels[id]?.enabled === false) continue
          if (!checked.has(id)) {
            try {
              await this.verify(id)
            } catch (e) {
              if (![400, 403].includes(e.code)) throw e
              if (channels[id]) channels[id].enabled = false
              continue
            }
            checked.add(id)
          }
          const track = audio(post)
          this.post(channels[id], post.message_id, track)
          if (track && channels[id].enabled) incoming.push(track)
        }
        this.controller.signal.throwIfAborted()
        this.merge(incoming)
        const prior = bot.offset
        if (updates.length) bot.offset = updates.at(-1).update_id + 1
        bot.last = Date.now()
        try {
          this.save()
        } catch (error) {
          bot.offset = prior
          throw error
        }
      } while (updates.length === 100)
    } finally {
      this.busy = false
    }
  }

  async history(id, first, last) {
    if (this.running) throw Error('Pause the current import first')
    const channel = this.state.channels[id]
    if (!channel?.enabled) return
    if (
      first &&
      (!Number.isInteger(first) || !Number.isInteger(last) || first < 1 || first > last || last > 2147483646)
    )
      throw Error('Invalid post range')
    this.running = id
    this.paused = false
    const signal = this.controller.signal
    try {
      await this.verify(id)
      if (first) channel.run = { first, last, next: first, audio: 0, other: 0, skipped: 0 }
      const run = channel.run
      while (run && channel.enabled && !this.paused && run.next <= run.last) {
        try {
          const message = await this.call('forwardMessage', {
            chat_id: this.state.bot.owner,
            from_chat_id: id,
            message_id: run.next,
            disable_notification: true,
          })
          const track = audio(message)
          this.post(channel, run.next, track)
          if (track) this.merge([track])
          run[track ? 'audio' : 'other']++
        } catch (error) {
          if (error.retry) {
            run.until = Date.now() + error.retry * 1000
            this.save()
            await wait(error.retry * 1000, undefined, { signal })
            delete run.until
            continue
          }
          if (
            ![400, 403].includes(error.code) ||
            !/message.*(not found|forwarded|invalid|protected|service message)|forwards_restricted/i.test(
              error.message,
            )
          )
            throw error
          run.skipped++
        }
        run.next++
        this.save()
        await wait(1200, undefined, { signal })
      }
    } finally {
      this.running = null
      this.save()
    }
  }
}
module.exports = { Telegram, audio, pairingId, channelRef }
