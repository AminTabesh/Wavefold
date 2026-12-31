const $ = (selector) => document.querySelector(selector)
const audio = $('audio'),
  panel = $('#panel')
const pages = {
  Library: 'Library',
  Playlists: 'ListMusic',
  Sources: 'Send',
  Downloads: 'Download',
  'Play queue': 'ListVideo',
  Settings: 'Settings',
}

Object.assign(dictionary, {
  Sources: 'منابع',
  'Connect bot': 'اتصال ربات',
  Disconnect: 'قطع اتصال',
  'Sync now': 'همگام‌سازی',
  'Bot token': 'توکن ربات',
  'Use a separate bot for each device.': 'برای هر دستگاه یک ربات جداگانه بسازید.',
  'Open Telegram and press Start.': 'تلگرام را باز کنید و شروع را بزنید.',
  'Forward songs to your bot. Open Wavefold within 24 hours.':
    'آهنگ‌ها را به ربات بفرستید و تا ۲۴ ساعت بعد برنامه را برای دریافت آن‌ها باز کنید.',
  'Create a separate bot for this device with /newbot in @BotFather.':
    'با دستور ‎/newbot در ‎@BotFather یک ربات اختصاصی برای این دستگاه بسازید.',
  'Copy pairing command': 'کپی دستور اتصال',
  'Pairing command copied': 'دستور اتصال کپی شد',
  'Post link or @channel': 'لینک پست یا نام کاربری کانال',
  'Sync complete': 'همگام‌سازی انجام شد',
  'Both you and the bot must be admins of an unprotected channel.':
    'شما و ربات باید مدیر یک کانال بدون محدودیت ارسال باشید.',
  'New playlist': 'فهرست جدید',
  'Delete playlist': 'حذف فهرست',
  'Playlist name': 'نام فهرست',
  'Start post': 'پست اول',
  'End post': 'پست آخر',
  Resume: 'ادامه',
  Import: 'ورود',
  'Posts will be forwarded to your bot chat.': 'پست‌ها به گفتگوی ربات ارسال می‌شوند.',
  'Remove Telegram tracks and downloads?': 'آهنگ‌ها و دانلودهای تلگرام حذف شوند؟',
  'No matching lyrics': 'متنی یافت نشد',
  Retry: 'تلاش دوباره',
  Pause: 'مکث',
  'Save favorites': 'دانلود علاقه‌مندی‌ها',
  Speed: 'سرعت',
  'Move up': 'بالا',
  'Move down': 'پایین',
  'Play next': 'پخش بعدی',
  Songs: 'آهنگ‌ها',
  Start: 'شروع',
  Remaining: 'باقی مانده',
  Saved: 'ذخیره شده',
  'Download notifications': 'اعلان‌های دانلود',
  Channels: 'کانال‌ها',
  'Pause channel': 'توقف کانال',
  'Show player': 'نمایش پخش‌کننده',
  'Hide player': 'پنهان کردن پخش‌کننده',
  Done: 'انجام شد',
  'Select a track to play': 'یک آهنگ انتخاب کنید',
  'Last sync': 'آخرین همگام‌سازی',
  'Open sources': 'نمایش منابع',
  'Save new songs': 'دانلود خودکار آهنگ‌های جدید',
  'Cancel all': 'لغو همه',
  'Import older posts': 'ورود پست‌های قبلی',
  'Repeat song': 'تکرار آهنگ',
  Select: 'انتخاب',
  'Select all': 'انتخاب همه',
  'Deselect all': 'لغو انتخاب همه',
  'Add to playlist': 'افزودن به فهرست',
  'Search results': 'نتایج جستجو',
  'Entire library': 'کل کتابخانه',
  'Selected songs': 'آهنگ‌های انتخابی',
  'Play selected': 'پخش انتخاب‌ها',
  'Clear queue': 'پاک کردن صف',
  'Clear queue?': 'صف پخش پاک شود؟',
  'Add songs': 'افزودن آهنگ',
  'Drag to reorder': 'برای جابه‌جایی بکشید',
  'Added to playlist': 'به فهرست اضافه شد',
  'Added to queue': 'به صف اضافه شد',
  'Move to end': 'انتقال به انتها',
  'Move to top': 'انتقال به ابتدا',
  'Add channel': 'افزودن کانال',
})
let state,
  page = 'Library',
  list = null,
  channel = null,
  query = '',
  visible = [],
  queue = [],
  original = [],
  current,
  shuffle = false,
  repeat = 0,
  expanded = false,
  timer,
  sleep = 0,
  speed = 1,
  loading = false,
  sequence = 0,
  noticeTimer
let tracks = new Map(),
  progress = {},
  lyrics = new Map(),
  historyPage
const text = (s) => (state?.fa && Object.hasOwn(dictionary, s) ? dictionary[s] : s)
const esc = (s) =>
  String(s ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
const tr = (s) => esc(text(s))
const norm = (s) => s.toLowerCase().trim().replaceAll('ي', 'ی').replaceAll('ك', 'ک')
const time = (s) => Math.floor((s || 0) / 60) + ':' + String(Math.floor((s || 0) % 60)).padStart(2, '0')
const count = (n) => (state.fa ? n + ' آهنگ' : n + (n === 1 ? ' track' : ' tracks'))
const icon = (key) => `<svg viewBox="0 0 24 24" aria-hidden="true" class="i ${key}">${icons[key]}</svg>`
const attrs = (action, arg = '') => `data-action="${action}" data-arg="${esc(arg)}"`
const button = (action, key, label, arg = '', cls = '') =>
  `<button ${attrs(action, arg)} class="${cls}" title="${tr(label)}" aria-label="${tr(label)}">${icon(key)}</button>`
const link = (action, label, arg = '', cls = '') =>
  `<button ${attrs(action, arg)} class="link ${cls}">${tr(label)}</button>`
const cover = (t, cls = '') => `<img class="${cls}" src="${art(t)}" loading="lazy" draggable="false" alt="">`
const info = (t) =>
  `<span class="info"><strong dir="auto">${esc(t.title)}</strong><small dir="auto">${tr(t.artist)}${t.album?' · '+esc(t.album):''}</small></span>`
const favorite = (id) => state.lists[0].ids.includes(id)
const available = (t) => t && (!state.offline || t.status !== 'cloud')
const playable = t => available(t) && !t.missing && (!t.large || !!t.linked)
const pending = (t) => state.pins.includes(t.id) && t.status !== 'saved'
function notice(message) {
  $('output').textContent = text(message)
  clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => ($('output').textContent = ''), 4200)
}
async function call(...args) {
  const { result, error } = await wave.call(...args)
  if (error) throw Error(error)
  return result
}
window.onunhandledrejection = (event) => notice(event.reason.message)
function update(data) {
  state = data
  const demoTracks = demos.map((t, index) => ({...t, ...data.demoArtwork?.[index]}))
  tracks = new Map([...data.tracks, ...demoTracks].map((t) => [t.id, t]))
  queue = queue.filter((id) => tracks.has(id))
  if (current && !tracks.has(current)) {
    stop()
    expanded = false
  }
  if (channel && !state.channels[channel]) channel = null
  document.documentElement.lang = state.fa ? 'fa' : 'en'
  document.documentElement.dir = state.fa ? 'rtl' : 'ltr'
  render()
 if(panel.matches(':popover-open') && panel.dataset.match)matching(matchId)
}
function go(next, idx = null, id = null) {
  resetSelection()
  if (next === 'Play queue' && page !== 'Play queue') historyPage = [page, list, channel]
  featuredId = null
  page = next
  list = idx
  channel = id
  query = ''
  expanded = false
  render()
  $('section').scrollTop = 0
}
function render() {
  const focus = document.activeElement
  const editing = focus.tagName === 'INPUT' && !panel.matches(':popover-open') && focus.type !== 'range'
  const start = editing ? focus.selectionStart : null
  const values = Object.fromEntries(
    [...document.querySelectorAll('main input[id]')].map((i) => [i.id, i.value]),
  )
  $('nav').innerHTML =
    `<div class="brand">${icon('AudioLines')}Wavefold</div>` +
    Object.entries(pages)
      .map(
        ([name, key]) =>
          `<button ${attrs('go', name)} class="${page === name ? 'active' : ''}" title="${tr(name)}">${icon(key)}<span>${tr(name)}</span></button>`,
      )
      .join('')
  const nested = list != null || channel != null || page === 'Play queue'
  const library = nested || page === 'Library'
  const title = channel
    ? esc(state.channels[channel]?.title)
    : list != null
      ? tr(state.lists[list]?.name)
      : tr(page)
  $('header').innerHTML =
    (nested ? button('back', 'ArrowLeft', 'Back') : '') +
    `<h1>${title}</h1>` +
    (state.offline ? icon('CloudOff') : '') +
    (page === 'Play queue'
      ? link('addSongs', 'Add songs') + button('clearQueue', 'Trash2', 'Clear queue')
      : '') +
    (library && page !== 'Play queue'
      ? `<label class="search">${icon('Search')}<input type="search" id="search" value="${esc(query)}" placeholder="${tr('Search songs and artists')}"></label>`
      : '') +
    (list!=null?button('listArt','Image','Choose playlist cover',list):'') +
    (list > 0
      ? button('delete', 'Trash2', 'Delete playlist')
      : !nested && page === 'Library'
        ? button('pick', 'Plus', 'Import audio')
        : page === 'Playlists' && !nested
          ? sortButton('playlistSort') + button('create', 'Plus', 'New playlist')
          : '')
  if (library) renderLibrary()
  else
    $('section').innerHTML = {
      Playlists: playlists,
      Sources: sources,
      Settings: settings,
      Downloads: downloads,
    }[page]()
  for (const [id, value] of Object.entries(values))
    if (id !== 'search' && $('#' + id)) $('#' + id).value = value
  if (editing && focus.id && $('#' + focus.id)) {
    const field = $('#' + focus.id)
    field.focus({ preventScroll: true })
    if (start != null) field.setSelectionRange(start, start)
  }
  player()
}
function download(t) {
  if (!t.bot) return ''
 if(t.large)return t.linked?button('match','CircleCheck','Linked file',t.id,'green'):button('match','FolderOpen',t.choices?.length?'Choose a match':'Locate file',t.id)
  if (t.status === 'saved') return button('cancel', 'CircleCheck', 'Remove download', t.id, 'green')
  if (pending(t)) return button('cancel', 'CircleX', 'Cancel download', t.id, 'green')
  return button('pin', 'Download', 'Download', t.id)
}
function row(t) {
  const editing = selecting && page !== 'Downloads'
  const inQueue = page === 'Play queue'
  return `<div class="row ${editing && chosen.has(t.id) ? 'chosen' : ''} ${current === t.id ? 'selected' : ''}" data-track="${esc(t.id)}">
    ${editing ? button('choose', chosen.has(t.id) ? 'SquareCheck' : 'Square', 'Select', t.id) : inQueue ? `<span draggable="true" class="grip" title="${tr('Drag to reorder')}">${icon('GripVertical')}</span>` : ''}
    <button class="song" ${attrs(editing ? 'choose' : 'play', t.id)}>${cover(t)}${info(t)}
    ${t.status === 'cached' ? icon('Cloud') : ''}<small dir="ltr">${t.seconds ? time(t.seconds) : ''}</small></button>
    <small class="percent">${progress[t.id] != null ? progress[t.id] + '%' : ''}</small>
    ${editing ? '' : inQueue ? button('unqueue', 'X', 'Remove from queue', t.id) : button('favorite', 'Heart', 'Favorite', t.id, 'heart ' + (favorite(t.id) ? 'liked' : ''))}${editing || inQueue ? '' : download(t)}
    ${editing ? '' : button('menu', 'EllipsisVertical', 'Options', t.id)}</div>`
}
function channelKeys(c) {
  return [...new Set(Object.values(c.posts).reverse())]
}
let featuredId = null
const resizeArt = new ResizeObserver(([entry]) => {
  const { width, height } = entry.contentRect
  const song=tracks.get(entry.target.closest(".hero")?.dataset.arg)
  if (width && height && song && !song.cover)
    entry.target.src = landscape(song, true, width / height)
})
function renderLibrary() {
  resizeArt.disconnect()
  const c = state.channels[channel]
  const ids = page === 'Play queue' ? queue : c ? channelKeys(c) : state.lists[list]?.ids
  visible = (ids ? ids.map((id) => tracks.get(id)) : [...state.tracks, ...(state.demo ? demos.map(t => tracks.get(t.id)) : [])]).filter(
    (t) => available(t) && norm(t.title + ' ' + t.artist+' '+(t.album||'')).includes(norm(query)),
  )
  if (page !== 'Play queue') sortItems(visible, songSortKey())
  chosen = new Set(visible.filter((t) => chosen.has(t.id)).map((t) => t.id))
  const choices=visible.filter(playable)
  const featured = choices.find(song => song.id === featuredId) || choices[Math.floor(Math.random() * choices.length)] || visible[0]
  if (!query && !selecting) featuredId = featured?.id
  const nowPlaying = page === 'Library' && list == null && !channel && !query && !selecting && tracks.get(current)
  const t = nowPlaying || featured
  if (!t) {
    $('section').innerHTML =
      (selecting ? selectionBar() : '') +
      `<div class="empty">${icon('Music')}<h2>${tr(query ? 'No matching songs' : 'No tracks yet')}</h2>
      ${query ? '' : page === 'Play queue' ? link('addSongs', 'Add songs', '', 'primary') : link('go', list != null ? 'Browse library' : 'Open sources', list != null ? 'Library' : 'Sources', 'primary')}</div>`
    return
  }
  const label =
    (nowPlaying && 'Now playing') ||
    c?.title ||
    state.lists[list]?.name ||
    (t.demo ? 'Demo collection' : t.bot ? 'Telegram' : 'On this device')
  const hero =
    selecting || query || page === 'Play queue'
      ? ''
      : `<button class="hero" ${attrs(nowPlaying ? 'heroToggle' : 'start', t.id)}
           aria-label="${tr(nowPlaying ? (loading ? 'Cancel' : heroTransport()) : 'Play')} · ${esc(t.title)}">
    <img alt="" src="${state.lists[list]?.image||art(t,true)}">${icon('Music')}
    <span class="headline"><small>${tr(label)}</small>${info(t)}</span><b>${icon(nowPlaying ? heroTransport() : 'Play')}</b></button>`
  $('section').innerHTML =
    hero +
    (selecting
      ? selectionBar()
      : `<div class="summary song-actions"><h3>${count(visible.length)}</h3>
    ${t.demo && !state.bot && !query && page === 'Library' && list == null ? link('go', 'Connect Telegram', 'Sources') : ''}
    ${visible.some((t) => t.bot) && !state.offline ? button('all', 'Download', 'Download all') : ''}
    ${page === 'Play queue' ? '' : sortButton(songSortKey())}${link('select', 'Select')}${button('mix', 'Shuffle', 'Shuffle', '', 'green')}</div>`) +
    visible.map(row).join('')
  if (hero && !t.cover && !state.lists[list]?.image) resizeArt.observe($('.hero img'))
}
function playlists() {
  function entry(name, ids, action, arg) {
    const t = tracks.get(ids[0])
    const tiles=ids.slice(0,4).map(id=>tracks.get(id)).filter(Boolean)
    const mosaic=tiles.length===4?'<span class="mosaic">'+tiles.map(t=>cover(t)).join('')+'</span>':''
    const image=action==='list'&&state.lists[arg]?.image
    return `<button class="entry" ${attrs(action, arg)}>${image?'<img src="'+image+'" alt="">':mosaic || (t ? cover(t) : icon(arg === 0 ? 'Heart' : 'ListMusic'))}
      <span class="info"><strong>${tr(name)}</strong><small>${count(ids.length)}</small></span></button>`
  }
  const entries = [
    ...state.lists.map((l, i) => ({ title: l.name, ids: l.ids, action: 'list', arg: i })),
    ...Object.values(state.channels).map((c) => ({
      title: c.title,
      ids: channelKeys(c),
      action: 'openChannel',
      arg: c.id,
    })),
  ]
  sortItems(entries, 'playlistSort')
  return (
    '<div class="grid">' +
    entries.map((item) => entry(item.title, item.ids, item.action, item.arg)).join('') +
    link('create', '+  New playlist') +
    '</div>'
  )
}
function sources() {
  const bot = state.bot
  return `<div class="options"><div class="group"><div class="line">${icon('Send')}<strong>${tr('Getting started')}</strong>${link('guide', 'Open guide', 'bot', 'primary')}</div></div>
    <div class="group"><div class="line">${icon('FolderOpen')}<strong>${tr('On this device')}</strong>${link('pick', 'Import audio')}</div></div>
    <h3>${tr('Smart Local Matching')}</h3><div class="group"><p>${tr('Save Telegram audio over 20 MB in a folder and select it here.')}</p>
    ${matchingReview()}${state.folder?'<strong>'+esc(state.folder)+'</strong>':''}<div class="wrap">${link('folder','Choose folder')}${state.folder?link('scan','Scan now')+link('stopFolder','Stop scanning','','danger'):''}</div></div>
    <h3>${tr('Telegram')}</h3><div class="group">
    ${
      !bot
        ? `<p>${tr('Create a separate bot for this device with /newbot in @BotFather.')}</p><form data-form="connect"><input id="token" type="password" placeholder="${tr('Bot token')}" required><button class="link primary">${tr('Connect bot')}</button></form>`
        : `<strong>@${esc(bot.name)}</strong><p>${tr(bot.paired ? 'Forward songs to your bot. Open Wavefold within 24 hours.' : 'Open Telegram and press Start.')}</p>
    ${bot.last ? `<small>${tr('Last sync')} · ${new Date(bot.last).toLocaleTimeString()}</small>` : ''}
    <div class="wrap">${bot.paired ? '' : link('open', 'Open Telegram', '', 'primary') + link('copy', 'Copy pairing command')}${link('sync', 'Sync now')}${link('disconnect', 'Disconnect', '', 'danger')}</div>`
    }</div>
    ${
      bot?.paired
        ? `<h3>${tr('Automatic sync')}</h3><div class="group">
    <div class="wrap">${[[0,'Live'],[1,'1 hour'],[6,'6 hours'],[24,'Daily']].map(([h,label])=>link('syncHours',label,h,(state.syncHours||0)===h?'primary':'')).join('')}</div>
    <small>${state.fa?'ربات و کانال‌ها هنگام اجرای برنامه بررسی می‌شوند.':'Checks your bot and channels while Wavefold is running.'}</small>
    ${state.syncHours===24?`<p>${tr('Telegram keeps updates for 24 hours. Daily sync may miss posts.')}</p>`:''}</div>
    <h3>${tr('Channels')}</h3><div class="group"><p>${tr('Both you and the bot must be admins of an unprotected channel.')}</p>
    <form data-form="channel"><input id="address" placeholder="${tr('Post link or @channel')}" required><button class="link primary">${tr('Add channel')}</button></form>
    ${Object.values(state.channels)
      .map((c) => {
        const r = c.run
        return `<div class="line"><strong>${esc(c.title)}</strong>${button(c.enabled ? 'disable' : 'enable', c.enabled ? 'Pause' : 'Play', c.enabled ? 'Pause channel' : 'Resume', c.id)}</div>
      ${c.enabled?`<button class="line" ${attrs('posting',c.id)} role="switch" aria-checked="${bot.posting===c.id}"><strong>${tr('Post new songs here')}</strong><i></i></button>`:''}
      ${bot.posting===c.id && bot.queued?`<small>${tr('Queued')} · ${bot.queued}</small>
        ${bot.postError?`<p>${tr(bot.postError)} ${tr('Check the channel before retrying.')}</p><div class="wrap">${link('postRetry','Retry')}${link('postRetry','Skip','skip')}</div>`:''}`:''}
      <div class="wrap">${link('openChannel', 'View', c.id)}${c.enabled ? link('range', 'Import older posts', c.id) : ''}
      ${r ? `<small>${r.next - r.first} / ${r.last - r.first + 1} · ${count(r.audio)}</small>` : ''}
      ${state.running == c.id ? link('pause', 'Pause') : c.enabled && r?.next <= r?.last ? link('resume', 'Resume', c.id) : ''}</div>`
      })
      .join('')}</div>`
        : ''
    }</div>`
}
function downloads() {
  const saved = state.tracks.filter((t) => t.status === 'saved'),
    waiting = state.pins.map(id=>tracks.get(id)).filter(t=>t&&pending(t))
  visible = saved
  return (
    `<div class="summary"><h3>${tr('Saved')} · ${count(saved.length)}</h3>${button('storage','HardDrive','Storage')}<small>${(saved.reduce((n, t) => n + t.bytes, 0) / 1048576).toFixed(1)} MB</small></div>` +
    (waiting.length
      ? `<div class="summary">${tr('Remaining')} · ${waiting.length}${link('downloadsPause',state.paused?'Resume':'Pause')}${state.paused?'':link('retry','Retry')}${link('cancel', 'Cancel all')}</div>` +
        waiting.map(t=>'<div class="waiting">'+row(t)+button('priority','ArrowUp','Download next',t.id)+'</div>').join('')
      : '') +
    saved.map(row).join('') +
    (!waiting.length && !saved.length
      ? `<p>${tr('Use the download arrow on a Telegram song to keep it here.')}</p>`
      : '')
  )
}
let importSettings=true, transferMessage='', transferBusy=false
function settings() {
  const toggle = (k, label, key) =>
    `<button class="line" ${attrs('setting', k)} role="switch" aria-checked="${!!state[k]}">${icon(key)}<strong>${tr(label)}</strong><i></i></button>`
  return `<div class="options">${appearanceSettings(toggle)}<h3>${tr('Listening')}</h3><div class="group">
    <div class="line">${icon('Keyboard')}${link('keys','Keyboard shortcuts')}${link('verse','Lyrics style')}</div>
    ${toggle('shuffleCover',state.fa?'پخش تصادفی از کاور':'Shuffle from cover','Shuffle')}<small>${state.fa?'پس از آهنگ روی کاور، بقیه تصادفی پخش شوند':'Shuffle the remaining songs after the featured track'}</small>
    ${toggle('dynamicColor',state.fa?'رنگ‌بندی بر اساس کاور':'Artwork colors','Image')}<small>${state.fa?'رنگ اصلی برنامه از کاور آهنگ در حال پخش گرفته شود':'Use the playing song’s colors throughout Wavefold'}</small>
    ${toggle('lyrics', 'Online lyrics', 'ListMusic')}<small>${tr('Search LRCLIB by title and artist')}</small>
    ${toggle('offline', 'Offline mode', 'CloudOff')}${toggle('demo', 'Demo tracks', 'Play')}
    <button class="line" ${attrs('setting', 'fa')}>${icon('Globe')}<strong>${tr('Language')}</strong>${state.fa ? 'English' : 'فارسی'}</button></div>
    <h3>${tr('Transfer library')}</h3><div class="group">
    <p>${tr('Back up songs, artwork, playlists and settings. Only audio on this device is included. Keep the file private.')}</p>
    <small>${tr('Imports merge with your library and keep existing songs.')}</small>
    <button class="line" ${attrs('importSettings')} role="switch" aria-checked="${importSettings}">${icon('Settings')}<strong>${tr('Import settings')}</strong><i></i></button>
    <div class="wrap">${transferBusy?'<progress></progress>':link('exportLibrary','Export','','primary')+link('importLibrary','Import')}</div>
    ${transferMessage?`<small role="status">${esc(transferMessage)}</small>`:''}</div>
    <h3>${tr('Downloads & storage')}</h3><div class="group">
    ${toggle('auto', 'Save new songs', 'Download')}${toggle('favorites', 'Save favorites', 'Heart')}
    ${toggle('wifi', 'Wi-Fi only', 'Wifi')}${toggle('notifications', 'Download notifications', 'Bell')}
    <div class="line">${icon('HardDrive')}<strong>${tr('Temporary cache')}</strong>${link('clear', 'Clear cache')}</div>
    <div class="wrap">${[512, 1024, 2048, 4096, 5120].map((n) => link('limit', n === 512 ? '512 MB' : n / 1024 + ' GB', n, state.limit === n ? 'primary' : '')).join('')}</div></div></div>`
}

function player() {
  const t = tracks.get(current)
  updateAppearance(t)
  document.body.classList.toggle('playing', !!t)
  document.body.classList.toggle('expanded', !!t && expanded)
  if (!t) {
    applyAccent(null)
    sharePlayer()
    if(document.body.classList.contains('mini'))act('mini')
    $('aside').innerHTML = $('footer').innerHTML = ''
    return
  }
  document.body.style.setProperty('--tint',t.tint||'#'+colors[(t.demo?Number(t.id.slice(-1)):Math.abs([...t.title].reduce((n,c)=>(n*31+c.charCodeAt(0))|0,0)))%colors.length][1])
  applyAccent(document.body.style.getPropertyValue('--tint'))
  $('aside').innerHTML =
    `<div class="deck"><div class="summary">${button('expand', expanded ? 'ChevronDown' : 'Maximize2', expanded ? 'Minimize' : 'Show player')}<h3>${tr('Now playing')}</h3>
    <small>${queue.indexOf(current) + 1} / ${queue.length}</small>${button('menu', 'EllipsisVertical', 'Options', current)}</div>
    <div class="carousel">${cover(t, 'big')}</div><div class="summary trackDetails">${info(t)}${download(t)}
    ${button('favorite', 'Heart', 'Favorite', current, favorite(current) ? 'liked' : '')}</div>
    <div class="tools" dir="ltr">${button('tools', 'Gauge', 'Playback tools', '', speed !== 1 ? 'green' : '')}
    <button ${attrs('skip', -10)}>−10</button><button ${attrs('skip', 10)}>+10</button>
    ${button('mini','PictureInPicture2','Mini player')}${button('islandMode','Pill','Dynamic Island','',state.island?'green':'')}${button('fullscreen','Fullscreen','Full screen')}
    ${button('tools', 'Timer', 'Sleep timer', '', sleep ? 'green' : '')}</div></div><div id="lyrics"></div>`
  $('footer').innerHTML = `<button class="song" ${attrs('expand')}>${cover(t)}${info(t)}</button>
    <div class="transport" dir="ltr"><div class="controls">
    ${button('shuffle', 'Shuffle', 'Shuffle', '', shuffle ? 'green' : '')}
    ${button('prev', 'SkipBack', 'Previous')}
    ${button('toggle', audio.paused ? 'Play' : 'Pause', audio.paused ? 'Play' : 'Pause', '', 'primary')}
    ${button('next', 'SkipForward', 'Next')}
    ${button('repeat', repeat === 2 ? 'Repeat1' : 'Repeat', ['Repeat off', 'Repeat queue', 'Repeat song'][repeat], '', repeat ? 'green' : '')}</div>
    <div class="seek"><small id="elapsed"></small><div class="timeline"><canvas></canvas><input type="range" min="0" step=".01" id="position" aria-label="${tr('Seek')}"></div><small id="duration"></small></div></div>
    <div class="extras">${button('tools', 'Volume2', 'Playback tools')}
    <input id="volume" type="range" min="0" max="1" step=".01" value="${audio.volume}" aria-label="${tr('Player volume')}">
    ${button('queue', 'ListVideo', 'Play queue')}${button('expand', expanded ? 'Minimize2' : 'Maximize2', expanded ? 'Hide player' : 'Show player')}</div>`
  if(document.body.classList.contains('mini')){
    const footer=$('footer')
    footer.querySelector('.song').replaceWith(...footer.querySelector('.song').children)
    footer.querySelector('.extras').innerHTML=button('islandMode','Pill','Dynamic Island')+button('favorite','Heart','Favorite',current,favorite(current)?'liked':'')+button('mini','Maximize2','Restore player')
    footer.querySelector('.seek').dir='ltr'
    footer.insertAdjacentHTML('afterbegin',cover(t,'miniGlow'))
  }
  bindSlider(t)
  sharePlayer()
  tick()
  if (state.lyrics && !t.demo && !state.offline) showLyrics(t)
}
async function showLyrics(t) {
  const box = $('#lyrics')
  if (!lyrics.has(t.id)) lyrics.set(t.id, call('lyrics', t.id))
  try {
    const data = await lyrics.get(t.id)
    if (!box.isConnected) return
    const lines = []
    const stamp = /\[(\d+):(\d{2})(?:[.:](\d+))?\]/g
    for (const line of (data.syncedLyrics || '').split('\n')) {
      for (const [, m, s, f] of line.matchAll(stamp))
        lines.push([+m * 60 + Number(s + '.' + (f || 0)), line.replace(stamp, '').trim()])
    }
    lines.sort((a, b) => a[0] - b[0])
    box.innerHTML =
      `<h3>${tr('Lyrics')} · LRCLIB</h3><div class="verses">` +
      (lines.length
        ? lines.map(([ms, line]) => `<button ${attrs('seek', ms)} dir="${lyricDirection(line)}">${esc(line)}</button>`).join('')
         : (data.plainLyrics || text('No matching lyrics')).split('\n').map(line=>`<div dir="${lyricDirection(line)}">${esc(line)||'&nbsp;'}</div>`).join('')) +
      '</div>'
    tick()
  } catch {
    lyrics.delete(t.id)
    box.innerHTML = link('lyrics', 'Retry')
  }
}
function tick() {
 if($('#remaining'))$('#remaining').textContent=sleep?time(Math.max(0,Math.ceil((sleep-Date.now())/1000))):''
  if (!current || !$('#position')) return
  const duration = Number.isFinite(audio.duration) ? audio.duration : tracks.get(current).seconds
  $('#position').max = duration
  if (!scrubbing) $('#position').value = audio.currentTime
  drawTimeline()
  if(state.island)wave.islandTime(islandProgress())
  $('#elapsed').textContent = loading ? '…' : time(Number($('#position').value))
  $('#duration').textContent = time(duration)
  for (const node of document.querySelectorAll('input[type=range]'))
    node.style.setProperty('--value', (100 * node.value) / node.max + '%')
  const verse = [...document.querySelectorAll('#lyrics button[data-action=seek]')].findLast(
    (b) => Number(b.dataset.arg) <= audio.currentTime+verseStyle.offset/1000,
  )
  const prior = $('#lyrics .active')
  if (verse !== prior) {
    prior?.classList.remove('active')
    if (verse) {
      verse.classList.add('active')
      verse.parentNode.scrollTop = verse.offsetTop - 70
    }
  }
}
function stop() {
  sequence++
  loading = false
  current = null
  audio.pause()
  if (audio.src.startsWith('blob:')) URL.revokeObjectURL(audio.src)
  audio.removeAttribute('src')
  audio.load()
  navigator.mediaSession.metadata = null
  call('play', null)
}
function shuffled(ids, id) {
  const copy = ids.filter((key) => key !== id)
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[copy[i], copy[j]] = [copy[j], copy[i]]
  }
  return [id, ...copy]
}
function toggleQueueShuffle() {
  shuffle = !shuffle
  queue = shuffle
    ? shuffled(queue, current)
    : [...original.filter((id) => queue.includes(id)), ...queue.filter((id) => !original.includes(id))]
  render()
}
async function play(id, advance = null) {
  const t = tracks.get(id)
  if (!t) return
  if(t.large&&!t.linked)return matching(id)
  const outgoing = $('.big')
  const direction = slideDirection || (queue.indexOf(id) < queue.indexOf(current) ? -1 : 1)
  slideDirection = 0
  stop()
  const run = sequence
  current = id
  loading = true
  render()
  if (outgoing && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
    const carousel = $('.carousel')
    const previous = outgoing.cloneNode()
    previous.className = 'previous'
    carousel.append(previous)
    const off = direction * 100
    previous.animate(
      [
        { transform: outgoing.style.transform || 'translateX(0)' },
        { transform: 'translateX(' + -off + '%)', opacity: 0 },
      ],
      300,
    ).onfinish = () => previous.remove()
    $('.big').animate(
      [
        { transform: 'translateX(' + off + '%)', opacity: 0 },
        { transform: 'translateX(0)', opacity: 1 },
      ],
      300,
    )
  }
  try {
    const url = t.demo ? demoUrl(+id.at(-1)) : await call('play', id)
    if (run !== sequence) return
    audio.src = url
    audio.playbackRate = speed
    navigator.mediaSession.metadata = new MediaMetadata({ title: t.title, artist: t.artist })
    await audio.play()
  } catch (error) {
    if (run !== sequence)return
    if(advance && t.large){
      const next=advance.find(key=>playable(tracks.get(key)))
      if(next)return play(next,advance.slice(advance.indexOf(next)+1))
    }
    notice(error.message)
  } finally {
    if (run === sequence) {
      loading = false
      refreshHeroTransport()
      sharePlayer()
      tick()
    }
  }
}
function start(id, mix = false, items = visible) {
  resetSelection()
  if(tracks.get(id)?.large&&!tracks.get(id).linked)return matching(id)
  original = (mix?items.filter(playable):items).map((t) => t.id)
  if (!original.includes(id)) original.unshift(id)
  shuffle = mix
  queue = mix ? shuffled(original, id) : [...original]
  return play(id)
}
function move(delta, ended = false) {
  if (!current) return
  const ids = queue.filter((id) => playable(tracks.get(id)) || id === current)
  const index = ids.indexOf(current) + delta
  if (ended && repeat === 2) {
    audio.currentTime = 0
    return audio.play()
  }
  if (ended && !repeat && index >= ids.length) {
    audio.currentTime = 0
    return
  }
  slideDirection = delta
  const ordered=delta<0?[...ids].reverse():ids
  const i=ordered.indexOf(current)
  const next=ordered.slice(i+1)
  if(!ended || repeat===1)next.push(...ordered.slice(0,i+1))
  if(next.length)return play(next[0],next.slice(1))
}
function heroTransport() {
  return loading ? 'X' : audio.paused ? 'Play' : 'Pause'
}
function refreshHeroTransport() {
  const hero = $('.hero[data-action=heroToggle]')
  const song = tracks.get(current)
  if (!hero || !song || hero.dataset.arg !== current) return
  const transport = heroTransport()
  hero.querySelector('b').innerHTML = icon(transport)
  hero.setAttribute('aria-label', text(transport === 'X' ? 'Cancel' : transport) + ' · ' + song.title)
}
function toggle() {
  if (!current) {
    const first = queue.find((id) => playable(tracks.get(id)))
    return first ? play(first) : visible.length && start(visible[0].id)
  }
  if (loading) {
    stop()
    expanded = false
    render()
    return
  }
  if (!audio.src || audio.error) return play(current)
  if (audio.paused) return audio.play()
  audio.pause()
}
audio.ontimeupdate = tick
audio.onpause = audio.onplay = () => {
  refreshHeroTransport()
  sharePlayer()
  const control = $('footer [data-action=toggle]')
  if (control)
    control.outerHTML = button(
      'toggle',
      audio.paused ? 'Play' : 'Pause',
      audio.paused ? 'Play' : 'Pause',
      '',
      'primary',
    )
}
audio.onended = () => move(1, true)
audio.onerror = () => {
  if (current) notice("Can't play this audio file")
}
for (const [action, handler] of Object.entries({
  play: () => audio.play(),
  pause: () => audio.pause(),
  previoustrack: () => move(-1),
  nexttrack: () => move(1),
  seekto: (e) => (audio.currentTime = e.seekTime),
  seekbackward: () => (audio.currentTime -= 10),
  seekforward: () => (audio.currentTime += 10),
})) {
  navigator.mediaSession.setActionHandler(action, handler)
}
let panelOrigin, matchId
function showPanel(title,content){
 delete panel.dataset.match
 panel.setAttribute('aria-label',title)
 panel.innerHTML=`<div class="panelHead"><strong dir="auto">${esc(title)}</strong>${button('close','X','Done')}</div>`+content
 if(!panel.matches(':popover-open'))panel.showPopover()
 place(panel,panelOrigin || {x:innerWidth/2,y:innerHeight/2,above:innerHeight/2})
 panel.querySelector('input:not([type=range])')?.focus()
}
function tools(){
 showPanel(text('Playback'),`
 <label for="level">${icon('Volume2')}${tr('Player volume')}</label>
 <input type="range" id="level" min="0" max="1" step=".01" value="${audio.volume}">
 <label>${icon('Gauge')}${tr('Speed')}</label>
 <div class="presets" dir="ltr">${[0.5,0.75,1,1.25,1.5,1.75,2].map(n=>link('speed',n+'×',n,speed===n?'primary':'')).join('')}</div>
 <label>${icon('Timer')}${tr('Sleep timer')} <small id="remaining"></small></label>
 <div class="presets">${[0,5,10,15,30,45,60].map(n=>link('sleep',n?n+(state.fa?' دقیقه':' min'):'Turn off',n,!sleep&&!n?'primary':'')).join('')}</div>`)
 tick()
}
function matching(id){
 const t=tracks.get(id)
 if(!t?.large)return panel.hidePopover()
 matchId=id
 showPanel(t.title,`<p>${t.linked?esc(t.linked):tr('Save the song from Telegram, then locate the file or choose its folder.')}</p>
 <div class="menu">${t.choices?.length?'<strong>'+tr('Choose a match')+'</strong>'+t.choices.map(name=>link('candidate',name,name)).join(''):''}
 ${option('locate','FolderOpen','Locate file',id)}
 ${t.linked?option('unlink','CircleX','Unlink file',id,'danger'):
 (!state.offline&&state.bot?.paired?option('resend','Download',state.fa?'ارسال دوباره به چت تلگرام من':'Resend to my Telegram chat',id):'')+
 option('openBot','Send','Open Telegram')+(t.blocked?option('automatic','RefreshCw','Find automatically',id):state.folder?option('scan','RefreshCw','Scan now'):option('folder','FolderOpen','Choose folder'))}</div>`)
 panel.dataset.match=id
}
function back() {
  if (selecting) {
    resetSelection()
    return render()
  }
  if (expanded) {
    expanded = false
    player()
  } else if (page === 'Play queue') go(...(historyPage || ['Library']))
  else if (channel != null || list != null) go('Playlists')
  else go('Library')
}
async function act(action, arg) {
  if (state.offline && ['open', 'range', 'resume', 'enable'].includes(action))
    return notice('Offline mode is on')
  switch (action) {
    case 'artistMix':{
      const song=tracks.get(arg)
      if(!song)return
      if(song.large&&!song.linked)return matching(arg)
      if(!available(song))return notice('Offline mode is on')
      const artist=norm(song.artist)
      const others=[...tracks.values()].filter(t=>t.id!==arg && !!t.demo===!!song.demo && available(t) && (!t.large||t.linked) && norm(t.artist)===artist)
      if(!others.length || ['','telegram','unknown','unknown artist','on this device'].includes(artist))
        return notice(state.fa?'آهنگ دیگری از این خواننده پیدا نشد':'No other available songs by this artist')
      original=[arg,...others.map(t=>t.id)]
      queue=shuffled(original,arg)
      shuffle=true
      if(repeat===2)repeat=0
      if(arg!==current)return play(arg)
      render()
      return notice(count(queue.length)+' · '+song.artist)
    }
    case 'guide': return showGuide(arg === 'player')
    case 'guideDone':
      panel.hidePopover()
      if (arg === 'bot') $('#token')?.focus()
      return
    case 'storage':return storageReport()
    case 'keys':return keyMenu()
    case 'verse':return verseMenu()
    case 'verseTime':case 'verseSize':case 'verseAlign':case 'verseColor':
      if(action==='verseTime')verseStyle.offset=+arg?Math.max(-10000,Math.min(10000,verseStyle.offset+(+arg))):0
      if(action==='verseSize')verseStyle.size=+arg
      if(action==='verseAlign')verseStyle.align=verseStyle.align==='start'?'center':'start'
      if(action==='verseColor')verseStyle.color=verseStyle.color==='#ffffff'?'#56ef99':'#ffffff'
      applyVerse()
      return verseMenu()
    case 'listArt':
      return showPanel('Playlist cover',link('pickCover','Choose artwork',arg)+link('autoCover','Automatic',arg))
    case 'pickCover':case 'autoCover':
      panel.hidePopover()
      return call('artwork',{index:+arg,reset:action==='autoCover'})
    case 'songArt':
      if(panel.matches(':popover-open'))panel.hidePopover()
      return call('artwork',{id:arg})
    case 'edit':return editDetails(arg)
    case 'islandMode':
      if(!current)return
      if(state.islandHidePaused && audio.paused)return notice(state.fa?'ابتدا پخش را شروع کنید':'Resume playback to show the island')
      return call('showIsland')
    case 'mini':
      if(!current&&!document.body.classList.contains('mini'))return
      document.body.classList.toggle('mini',await call('mini'))
      $('output').textContent=''
      return player()
    case 'fullscreen':
      if(!current)return
      expanded=true
      player()
      return call('fullscreen')
    case 'select':
      selecting = true
      return renderLibrary()
    case 'selectAll':
      chosen = chosen.size === visible.length ? new Set() : new Set(visible.map((t) => t.id))
      return renderLibrary()
    case 'done':
      resetSelection()
      return renderLibrary()
    case 'playlist':
      return showPanel(
        text('Add to playlist'),
        '<div class="menu">' +
          state.lists.map((l) => link('addPlaylist', l.name, l.name)).join('') +
          link('create', 'New playlist', 'bulk') +
          '</div>',
      )
    case 'addPlaylist':
      return addPlaylist(arg)
    case 'enqueue':
    case 'insert':
      return enqueue(selectedIds(), action === 'insert')
    case 'addSongs':
      go('Library')
      selecting = true
      return renderLibrary()
    case 'removeChosen':
      return removeQueue(selectedIds())
    case 'clearQueue':
      return showPanel(text('Clear queue?'), link('emptyQueue', 'Clear queue', '', 'danger'))
    case 'emptyQueue':
      return removeQueue(queue)
    case 'scope':
      panel.hidePopover()
      return shuffleTracks(
        arg === 'library'
          ? libraryTracks()
          : arg === 'results'
            ? visible
            : visible.filter((t) => chosen.has(t.id)),
      )
    case 'go':
      return go(arg)
    case 'back':
      return back()
    case 'list':
      return go('Playlists', +arg)
    case 'openChannel':
      return go('Playlists', null, arg)
    case 'queue':
      return page === 'Play queue' ? back() : go('Play queue')
    case 'expand':
      if(expanded)call('exitFullscreen')
      expanded = !expanded
      player()
      return
    case 'play':
      if (page === 'Play queue') return play(arg)
      if (arg === current) {
        expanded = true
        return player()
      }
      return start(arg)
    case 'start':{
      const items=visible.filter(playable)
      if(!items.length)return matching(arg)
      const i=items.findIndex(t=>t.id===arg)
      if(i<0)return matching(arg)
      return start(arg,state.shuffleCover,state.shuffleCover?items:items.slice(i).concat(items.slice(0,i)))
    }
    case 'playSelected': {
      const songs = visible.filter((t) => chosen.has(t.id) && playable(t))
      if (songs.length) return start(songs[0].id, false, songs)
      return
    }
    case 'mix':
      return chooseShuffle()
    case 'heroToggle':
    case 'toggle':
      return toggle()
    case 'prev':
      return move(-1)
    case 'next':
      return move(1)
    case 'repeat':
      repeat = (repeat + 1) % 3
      return player()
    case 'shuffle':
      if (selecting && norm(query) && chosen.size) return chooseShuffle()
      return toggleQueueShuffle()
    case 'skip':
      audio.currentTime += +arg
      return
    case 'seek':
      audio.currentTime = Math.max(0,+arg-verseStyle.offset/1000)
      return
    case 'lyrics':
      return player()
    case 'resend':{
      const btn=panel.querySelector('[data-action=resend]')
      if(btn)btn.disabled=true
      try{
        await call('resend',arg)
        notice(state.fa?'فایل را از چت ربات در پوشهٔ انتخابی ذخیره کنید':'Save the file from your bot chat into your matching folder.')
        if(panel.matches(':popover-open') && matchId===arg)await call('openBot')
      }catch(error){if(btn)btn.textContent=error.message}
      finally{if(btn)btn.disabled=false}
      return
    }
    case 'match':return matching(arg)
    case 'candidate':await call(action,[matchId,arg]);return panel.hidePopover()
    case 'locate':if(await call(action,arg))panel.hidePopover();return
    case 'unlink':await call(action,arg);return panel.hidePopover()
    case 'folder':
    case 'scan':
    case 'automatic':
      if(await call(action,arg))notice('Scan complete')
      if(panel.matches(':popover-open')&&panel.dataset.match)matching(matchId)
      return
    case 'tools':
      return tools()
    case 'speed':
      speed = audio.playbackRate = +arg
      tools()
      return player()
    case 'sleep':
      clearTimeout(timer)
      sleep = +arg ? Date.now() + arg * 60000 : 0
      if (sleep)
        timer = setTimeout(() => {
          sleep = 0
          audio.pause()
          player()
        }, arg * 60000)
      panel.hidePopover()
      return player()
    case 'close':
      return panel.hidePopover()
    case 'nextUp':
    case 'top':
    case 'end':
    case 'append':
    case 'unqueue':
    case 'up':
    case 'down':
      return reorder(action, arg)
    case 'favorite':
      return call('toggle', [0, arg])
    case 'create':
      showPanel(
        text('New playlist'),
        `<form data-form="create" data-id="${esc(arg)}"><input required maxlength="120" placeholder="${tr('Playlist name')}"><button class="link primary">${tr('Create')}</button></form>`,
      )
      return
    case 'remove':
      panel.hidePopover()
      return call('remove', arg)
    case 'delete':
      return showPanel(text('Delete playlist?'), link('confirmDelete', 'Delete', '', 'danger'))
    case 'confirmDelete':
      panel.hidePopover()
      await call('delete', list)
      return go('Playlists')
    case 'setting':
      return call('settings', { [arg]: !state[arg] })
    case 'limit':
      return call('settings', { limit: +arg })
    case 'clear':
      await call('clear')
      return notice('Cache cleared')
    case 'pin':
      return call('pin', [arg])
    case 'all':
      return call(
        'pin',
        visible.filter((t) => t.bot).map((t) => t.id),
      )
    case 'retry':return call('retry')
    case 'sync':
      if (state.offline) return notice('Offline mode is on')
      await call('sync')
      return notice('Sync complete')
    case 'copy':
      await call('copy')
      return notice('Pairing command copied')
    case 'disconnect':
      return showPanel(text('Remove Telegram tracks and downloads?'), link('forget', 'Disconnect', '', 'danger'))
    case 'forget':
      panel.hidePopover()
      return call('disconnect')
    case 'importSettings':
      importSettings=!importSettings
      return render()
    case 'exportLibrary':
    case 'importLibrary': {
      if (transferBusy) return
      transferBusy=true
      transferMessage=''
      render()
      try {
        const result=await call(action,importSettings)
        if (!result) return
        const {added,audio,total}=result
        transferMessage=action==='exportLibrary'
          ? (state.fa?`${audio} از ${total} فایل صوتی ذخیره شد`:`Saved ${audio} audio files for ${total} tracks`)
          : (state.fa?`${added} آهنگ تازه از ${total} آهنگ`:`Added ${added} new tracks from ${total} entries`)
        notice(transferMessage)
      } catch(error) { transferMessage=error.message }
      finally { transferBusy=false; render() }
      return
    }
    case 'syncHours':
      return call('syncHours', +arg)
    case 'posting':
      if (state.bot.posting===+arg) return call('postChannel', null)
      if (state.offline) return notice('Offline mode is on')
      return showPanel(state.channels[arg].title,
        `<p>${tr('Post new local imports and private bot songs here? This replaces any previous destination and clears its queue.')}</p>${link('confirmPosting','Enable posting',arg,'primary')}`)
    case 'confirmPosting':
      panel.hidePopover()
      return call('postChannel',arg)
    case 'disable':
      return call('pauseChannel', arg)
    case 'enable':
      return call('channel', arg)
    case 'range':
      return showPanel(
        state.channels[arg].title,
        `<p>${tr('Posts will be forwarded to your bot chat.')}</p>
      <form data-form="range" data-id="${arg}"><label>${tr('Start post')}<input type="number" min="1" required value="1"></label>
      <label>${tr('End post')}<input type="number" min="1" required value="${state.channels[arg].latest || ''}"></label>
      <button class="link primary">${tr('Import')}</button></form>`,
      )
    case 'resume':
      return call('history', [arg])
    default:
      return call(action, arg)
  }
}
document.onclick = (event) => {
  const node = event.target.closest('[data-action]')
  if (node && popup.contains(node)){panelOrigin=popupOrigin;return popupAction(node)}
 if(node&&!panel.contains(node)){
 const box=node.getBoundingClientRect()
 panelOrigin={x:state.fa?box.right:box.left,y:box.bottom+3,above:box.top-3}
 }
  if (node?.dataset.action === 'menu') return trackMenu(node.dataset.arg, node)
  if (node?.dataset.action === 'sort') return sortMenu(node.dataset.arg, node)
  if (
    node &&
    node.dataset.action === 'play' &&
    (event.ctrlKey || event.metaKey || event.shiftKey) &&
    page !== 'Downloads'
  ) {
    selecting = true
    choose(node.dataset.arg, event.shiftKey)
  } else if (node?.dataset.action === 'choose') choose(node.dataset.arg, event.shiftKey)
  else if (node) act(node.dataset.action, node.dataset.arg)

}
document.oncontextmenu = (event) => {
  const row = event.target.closest('[data-track]')
  if (row && !panel.matches(':popover-open')) {
    event.preventDefault()
    trackMenu(row.dataset.track, row, event)
  }
}
document.onsubmit = async (event) => {
  event.preventDefault()
  const form = event.target,
    [input, end] = form.elements
  const value = input.value.trim(),
    id = form.dataset.id
  if(form.dataset.form==='edit'){
    lyrics.delete(id)
    await call('edit',{id,...Object.fromEntries(new FormData(form))})
    return panel.hidePopover()
  }
  if (state.offline && form.dataset.form !== 'create') return notice('Offline mode is on')
  switch (form.dataset.form) {
    case 'create':
      if (!value || state.lists.some((l) => l.name === value)) return input.select()
      if (id === 'bulk') return addPlaylist(value, true)
      if (id) await call('addSelection', { name: value, ids: [id], create: true })
      else await call('create', value)
      panel.hidePopover()
      break
    case 'connect':
      input.value = ''
      await call('connect', value)
      break
    case 'channel':
      await call('channel', value)
      $('#address').value = ''
      break
    case 'range':
      if (+end.value < +value) return end.focus()
      await call('history', [id, +value, +end.value])
      panel.hidePopover()
      break
  }
}
document.oninput = ({ target }) => {
  if (target.id === 'search') {
    chosen.clear()
    anchor = null
    query = target.value
    renderLibrary()
    $('section').scrollTop = 0
  }
  if (target.id === 'position' && !scrubbing) audio.currentTime = +target.value
  if (['volume', 'level'].includes(target.id)) audio.volume = $('#volume').value = target.value
  tick()
}
document.onkeydown = (e) => {
  if(e.target.matches?.('.capture') && !['Escape','Tab'].includes(e.key)){
    e.preventDefault()
    if(Object.values(shortcuts).includes(e.code))return notice('Key already in use')
    if(!/^(Key[A-Z]|Digit[0-9]|Space|Arrow(Left|Right|Up|Down)|Slash)$/.test(e.code))return
    shortcuts[e.target.dataset.key]=e.target.value=e.code
    localStorage.keysWave=JSON.stringify(shortcuts)
    return
  }
  if (popup.matches(':popover-open')) return popupKeys(e)
  if (panel.matches(':popover-open')) return
  if ((e.metaKey || e.ctrlKey) && e.key === 'f') return $('#search')?.focus()
  if (['INPUT','SELECT'].includes(e.target.tagName)) return
  if (e.key === 'Delete' && page === 'Play queue' && chosen.size) return removeQueue(selectedIds())
  if ((e.ctrlKey || e.metaKey) && e.key === 'a' && $('.song-actions,.selection')) {
    e.preventDefault()
    selecting = true
    chosen = new Set(visible.map((t) => t.id))
    return renderLibrary()
  }
  if (e.key === 'Escape') {
    if(document.body.classList.contains('mini'))return act('mini')
    if(expanded)call('exitFullscreen')
    return back()
  }
  if(e.metaKey||e.ctrlKey||e.altKey)return
  const key=Object.keys(shortcuts).find(k=>shortcuts[k]===e.code)
  if(!key)return
  e.preventDefault()
  if(key==='search')return $('#search')?.focus()
  if(key==='favorite'&&!current)return
  if(!e.repeat)act(key,current)
}
wave.listen('control',key=>act(key))
wave.listen('notice', notice)
wave.listen('library', update)
wave.listen('progress', ({ id, percent }) => {
  progress[id] = percent
  for (const row of document.querySelectorAll('[data-track]'))
    if (row.dataset.track === id)
      row.querySelector('.percent').textContent = percent == null ? '' : percent + '%'
})
call('init').then(update)

// Selection is scoped to the visible collection and keyed by stable track IDs.
let selecting = false,
  chosen = new Set(),
  anchor
function resetSelection() {
  selecting = false
  chosen.clear()
  anchor = null
}
function selectedIds() {
  return visible.filter((t) => chosen.has(t.id)).map((t) => t.id)
}
function choose(id, range) {
  const first = visible.findIndex((t) => t.id === anchor),
    last = visible.findIndex((t) => t.id === id)
  if (range && first >= 0) {
    for (const t of visible.slice(Math.min(first, last), Math.max(first, last) + 1)) chosen.add(t.id)
  } else if (chosen.has(id)) chosen.delete(id)
  else chosen.add(id)
  anchor = id
  renderLibrary()
}
function selectionBar() {
  return `<div class="selection">
    ${button('selectAll', chosen.size === visible.length ? 'SquareMinus' : 'SquareCheck', chosen.size === visible.length ? 'Deselect all' : 'Select all', '', 'green')}
    <strong>${count(chosen.size)}</strong>
    ${
      chosen.size
        ? button('playSelected', 'Play', 'Play selected') +
          button('playlist', 'ListPlus', 'Add to playlist') +
          (page === 'Play queue'
            ? button('removeChosen', 'Trash2', 'Remove from queue')
            : button('enqueue', 'ListEnd', 'Add to queue')) +
          (current ? button('insert', 'ListStart', 'Play next') : '') +
          button('mix', 'Shuffle', 'Shuffle', '', 'green')
        : ''
    }
    ${button('done', 'X', 'Done')}</div>`
}
async function addPlaylist(name, create = false) {
  await call('addSelection', { name, ids: selectedIds(), create })
  panel.hidePopover()
  resetSelection()
  render()
  notice('Added to playlist')
}
function libraryTracks() {
  return [...state.tracks, ...(state.demo ? demos.map(t => tracks.get(t.id)) : [])].filter(available)
}
function chooseShuffle() {
  if (!norm(query)) return shuffleTracks(selecting ? visible.filter((t) => chosen.has(t.id)) : visible)
  showPanel(
    text('Shuffle'),
    `<div class="menu">
    ${selecting && chosen.size !== visible.length ? link('scope', 'Selected songs', 'chosen') : ''}
    ${link('scope', 'Search results', 'results')}${link('scope', 'Entire library', 'library')}</div>`,
  )
}
function shuffleTracks(items) {
  const first=items[0]
  items=items.filter(playable)
  if(!items.length && first?.large)return matching(first.id)
  if (items.length) return start(items[Math.floor(Math.random() * items.length)].id, true, items)
}
function editQueue(ids) {
  if (ids.length !== queue.length || ids.some((id, i) => queue[i] !== id)) {
    queue = ids
    original = [...ids]
    shuffle = false
  }
  resetSelection()
  panel.hidePopover()
}
function enqueue(ids, next = false) {
  const additions = ids.filter((id) => id !== current)
  const updated = next ? queue.filter((id) => !additions.includes(id)) : [...queue]
  if (next) updated.splice(updated.indexOf(current) + 1, 0, ...additions)
  else updated.push(...additions.filter((id) => !queue.includes(id)))
  editQueue(updated)
  render()
  notice('Added to queue')
}
function removeQueue(ids) {
  const index = queue.indexOf(current)
  const after = queue.slice(index + 1).find((id) => !ids.includes(id) && available(tracks.get(id)))
  const removed = ids.includes(current)
  const resume = !audio.paused || loading
  editQueue(queue.filter((id) => !ids.includes(id)))
  if (removed) {
    stop()
    expanded = false
    const next = after || queue.find((id) => playable(tracks.get(id)))
    if (resume && next) return play(next)
  }
  render()
}
function reorder(action, id) {
  if (action === 'append' || action === 'nextUp') return enqueue([id], action === 'nextUp')
  if (action === 'unqueue') return removeQueue([id])
  const index = queue.indexOf(id)
  const to = action === 'top' ? 0 : action === 'end' ? queue.length - 1 : index + (action === 'up' ? -1 : 1)
  moveQueue(id, to)
}
function moveQueue(id, to) {
  if (!queue.includes(id) || to < 0 || to >= queue.length) return
  const rest = queue.filter((k) => k !== id)
  rest.splice(to, 0, id)
  editQueue(rest)
  render()
}
const scroller = $('section')
let dragged
scroller.addEventListener('dragstart', (e) => {
  if (!e.target.matches('.grip')) return
  const row = e.target.closest('.row')
  dragged = row.dataset.track
  e.dataTransfer.effectAllowed = 'move'
  e.dataTransfer.setData('text/plain', dragged)
  e.dataTransfer.setDragImage(row, 20, 30)
  row.classList.add('moving')
})
function clearDrop() {
  for (const node of scroller.querySelectorAll('.before,.after,.moving'))
    node.classList.remove('before', 'after', 'moving')
  dragged = null
}
scroller.addEventListener('dragend', clearDrop)
scroller.addEventListener('dragover', (e) => {
  if (!dragged || page !== 'Play queue') return
  e.preventDefault()
  const bounds = scroller.getBoundingClientRect()
  if (e.clientY < bounds.top + 60) scroller.scrollTop -= 16
  if (e.clientY > bounds.bottom - 60) scroller.scrollTop += 16
  const row = e.target.closest('.row')
  scroller.querySelector('.before,.after')?.classList.remove('before', 'after')
  if (row && row.dataset.track !== dragged)
    row.classList.add(queue.indexOf(dragged) < queue.indexOf(row.dataset.track) ? 'after' : 'before')
})
scroller.addEventListener('drop', (e) => {
  e.preventDefault()
  const target = e.target.closest('.row')
  if (dragged && target && page === 'Play queue') moveQueue(dragged, queue.indexOf(target.dataset.track))
  clearDrop()
})

// Match the title-seeded waveform and drag threshold in Android's Timeline and CoverCarousel.
let scrubbing = false,
  slideDirection = 0,
  seed = 0
const timelineResize = new ResizeObserver(drawTimeline)
function bindSlider(t) {
  seed = 0
  for (let i = 0; i < t.title.length; i++) seed = (31 * seed + t.title.charCodeAt(i)) | 0
  seed %= 31
  scrubbing = false
  timelineResize.disconnect()
  timelineResize.observe($('.timeline'))
  const range = $('#position')
  range.onpointerdown = () => {
    scrubbing = true
  }
  range.onchange = () => {
    scrubbing = false
    if (Number.isFinite(audio.duration)) audio.currentTime = +range.value
    tick()
  }
  range.onpointercancel = () => {
    scrubbing = false
    tick()
  }
  range.onpointerup = () => {
    scrubbing = false
  }
  const image = $('.big')
  const carousel = $('.carousel')
  carousel.onpointerdown = (e) => {
    if (e.button !== 0) return
    for (const animation of carousel.getAnimations({ subtree: true })) animation.finish()
    const width = image.clientWidth
    carousel.setPointerCapture(e.pointerId)
    image.style.transition = 'none'
    carousel.onpointermove = (event) => {
      image.style.transform =
        'translateX(' + Math.max(-width, Math.min(width, event.clientX - e.clientX)) + 'px)'
    }
    carousel.onpointerup = carousel.onpointercancel = (event) => {
      carousel.onpointermove = carousel.onpointerup = carousel.onpointercancel = null
      const dx = event.clientX - e.clientX
      if (event.type === 'pointerup' && Math.abs(dx) > width * 0.17 && queue.length > 1) move(dx < 0 ? 1 : -1)
      else {
        image.style.transition = 'transform .25s ease-out'
        image.style.transform = 'translateX(0)'
      }
    }
  }
}
function drawTimeline() {
  const canvas = $('.timeline canvas'),
    range = $('#position')
  if (!canvas || !current) return
  paintTimeline(canvas,+range.value/(+range.max||1),seed,scrubbing,primaryColor)
}

const popup = $('#popup')
let popupAnchor, popupOrigin, popupTrack, sortTarget, popupAnchorTop
function songSortKey() {
  return list != null || channel != null ? 'playlistSongsSort' : 'songsSort'
}
function sortButton(key) {
  const active = localStorage.getItem(key)
  return button(
    'sort',
    'ArrowDownWideNarrow',
    key === 'playlistSort' ? 'Sort playlists' : 'Sort songs',
    key,
    active ? 'green' : '',
  )
}
function sortItems(items, key) {
  const mode = localStorage.getItem(key)
  if (!mode) return
  const collator = new Intl.Collator(state.fa ? 'fa' : 'en', { sensitivity: 'base' })
  const compare = (a, b) => collator.compare(norm(a), norm(b))
  const title = (item) => (key === 'playlistSort' ? text(item.title) : item.title)
  items.sort((a, b) => {
    const byName = compare(title(a), title(b))
    switch (mode) {
      case 'title':
        return byName
      case 'titleDesc':
        return -byName
      case 'artist':
        return compare(a.artist, b.artist) || byName
      case 'artistDesc':
        return compare(b.artist, a.artist) || byName
      case 'short':
      case 'long':
        if (!a.seconds || !b.seconds) return Number(!a.seconds) - Number(!b.seconds)
        return mode === 'short' ? a.seconds - b.seconds : b.seconds - a.seconds
      case 'most':
        return b.ids.length - a.ids.length || byName
      case 'fewest':
        return a.ids.length - b.ids.length || byName
      default:
        return 0
    }
  })
}
function option(action, key, label, arg = '', extra = '') {
  return `<button role="menuitem" ${attrs(action, arg)} class="${extra}">${icon(key)}<span>${tr(label)}</span></button>`
}
function showPopup(label, html, anchor, event) {
  if (anchor) {
    popupAnchor = anchor
    const box = anchor.getBoundingClientRect()
    popupAnchorTop = box.top
    popupOrigin =
      event && (event.clientX || event.clientY)
        ? { x: event.clientX, y: event.clientY, above: event.clientY }
        : { x: state.fa ? box.right : box.left, y: box.bottom + 3, above: box.top - 3 }
  }
  popup.hidePopover()
  popup.setAttribute('aria-label', text(label))
  popup.innerHTML = html
  popup.showPopover()
  place(popup,popupOrigin)
 popup.querySelector('button')?.focus({preventScroll:true})
}
function place(surface,origin){
  surface.scrollTop = 0
  const { x, y, above } = origin
  const w = surface.offsetWidth,
    h = surface.offsetHeight
  const left = state.fa ? x - w : x
  const top = y + h > innerHeight - 8 && above >= h + 8 ? above - h : y
  const clamp = (n, max) => Math.max(8, Math.min(n, max - 8))
  const px = clamp(left, innerWidth - w),
    py = clamp(top, innerHeight - h)
  surface.style.left = px + 'px'
  surface.style.top = py + 'px'
  surface.style.transformOrigin = x - px + 'px ' + (y - py) + 'px'

}
function sortMenu(key, anchor) {
  sortTarget = key
  const sets = key === 'playlistSort'
  const choices = sets
    ? { title: 'Name A–Z', titleDesc: 'Name Z–A', most: 'Most songs', fewest: 'Fewest songs' }
    : {
        title: 'Title A–Z',
        titleDesc: 'Title Z–A',
        artist: 'Artist A–Z',
        artistDesc: 'Artist Z–A',
        short: 'Shortest first',
        long: 'Longest first',
      }
  const active = localStorage.getItem(key) || 'original'
  showPopup(
    sets ? 'Sort playlists' : 'Sort songs',
    Object.entries({ original: 'Original order', ...choices })
      .map(([value, label]) =>
        option('sortBy', 'Check', label, value, value === active ? 'green' : 'unchecked'),
      )
      .join(''),
    anchor,
  )
}
function trackMenu(id, anchor, event) {
  const t = tracks.get(id)
  if (!t) return
  popupTrack = id
  const i = queue.indexOf(id)
  const item = (action, key, label, cls = '') => option(action, key, label, id, cls)
  const saved = favorite(id)
  const actions = [
    item('artistMix','Shuffle',state.fa?'پخش تصادفی از این خواننده':'Shuffle this artist','green'),
    item('favorite', 'Heart', saved ? 'Remove from favorites' : 'Add to favorites', saved ? 'liked' : ''),
    item('playlistMenu', 'ListPlus', 'Add to playlist', 'branch'),
    item('create', 'Plus', 'New playlist'),
    !t.demo && item('edit','Pencil','Edit details'),
    item('songArt','Image','Choose artwork'),
    '<hr>',
    current && current !== id && item('nextUp', 'ListStart', 'Play next'),
    i < 0 ? item('append', 'ListEnd', 'Add to queue') : item('unqueue', 'CircleX', 'Remove from queue'),
    i > 0 && item('up', 'ChevronUp', 'Move up'),
    i >= 0 && i < queue.length - 1 && item('down', 'ChevronDown', 'Move down'),
    i > 0 && item('top', 'ArrowUp', 'Move to top'),
    i >= 0 && i < queue.length - 1 && item('end', 'ArrowDown', 'Move to end'),
    t.bot && '<hr>',
    t.bot &&
      (t.large?item('match','FolderOpen',t.linked?'Linked file':'Locate file'):pending(t) || t.status === 'saved'
        ? item('cancel', 'CircleX', pending(t) ? 'Cancel download' : 'Remove download')
        : item('pin', 'Download', 'Download')),
    !t.demo && '<hr>',
    !t.demo && item('remove', 'Trash2', 'Remove from library', 'danger'),
  ]
  showPopup(t.title, actions.filter(Boolean).join(''), anchor, event)
}
function playlistMenu() {
  const entries = state.lists.map((l, i) =>
    option(
      'listToggle',
      l.ids.includes(popupTrack) ? 'Check' : 'ListMusic',
      l.name,
      i,
      l.ids.includes(popupTrack) ? 'green' : '',
    ),
  )
  showPopup(
    'Add to playlist',
    option('rootMenu', state.fa ? 'ChevronRight' : 'ChevronLeft', 'Back') +
      option('create', 'Plus', 'New playlist', popupTrack) +
      '<hr>' +
      entries.join(''),
  )
}
function popupAction(node) {
  const { action, arg } = node.dataset
  if (action === 'playlistMenu') return playlistMenu()
  if (action === 'rootMenu') return trackMenu(popupTrack)
  popup.hidePopover()
  if (action === 'sortBy') {
    if (arg === 'original') localStorage.removeItem(sortTarget)
    else localStorage.setItem(sortTarget, arg)
    anchor = null
    render()
    $('section').scrollTop = 0
    return
  }
  if (action === 'listToggle') return call('toggle', [Number(arg), popupTrack])
  return act(action, arg)
}
function popupKeys(e) {
  const nodes = [...popup.querySelectorAll('button')]
  const i = nodes.indexOf(document.activeElement)
  if (e.key === 'Escape' || e.key === 'Tab') {
    popup.hidePopover()
    popupAnchor?.focus({ preventScroll: true })
    return
  }
  const forward = state.fa ? 'ArrowLeft' : 'ArrowRight'
  const back = state.fa ? 'ArrowRight' : 'ArrowLeft'
  if (e.key === forward && nodes[i]?.dataset.action === 'playlistMenu') return playlistMenu()
  if (e.key === back && nodes[0]?.dataset.action === 'rootMenu') return trackMenu(popupTrack)
  const target = { ArrowUp: i - 1, ArrowDown: i + 1, Home: 0, End: nodes.length - 1 }[e.key]
  if (target != null) {
    e.preventDefault()
    nodes[(target + nodes.length) % nodes.length].focus()
  }
}
for (const name of ['resize', 'blur']) window.addEventListener(name, () => popup.hidePopover())
document.addEventListener(
  'scroll',
  (event) => {
    if (
      popup.matches(':popover-open') &&
      !popup.contains(event.target) &&
      popupAnchor.getBoundingClientRect().top !== popupAnchorTop
    )
      popup.hidePopover()
  },
  true,
)

window.addEventListener('resize',()=>panel.hidePopover())
