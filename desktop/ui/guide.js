Object.assign(dictionary, {
  'Open guide': 'باز کردن راهنما',
  'Choose a track or press Play on the Library card. Use the waveform to seek and the player controls to skip. Press M for the mini-player or I for Dynamic Island.':
    'آهنگ یا دکمهٔ پخش کارت کتابخانه را انتخاب کنید. برای جابه‌جایی در آهنگ از موج صدا و برای تغییر آهنگ از کنترل‌های پخش استفاده کنید. کلید M پخش‌کنندهٔ کوچک و I جزیرهٔ پویا را باز می‌کند.',
})

function showGuide(player) {
  const steps = player ? [
    ['Add music', 'For local files, use Sources → Import audio. You can also try the built-in demos straight from Library.'],
    ['Play and skip', 'Choose a track or press Play on the Library card. Use the waveform to seek and the player controls to skip. Press M for the mini-player or I for Dynamic Island.'],
    ['Make it yours', 'Open a track’s three-dot menu to change its artwork, add it to a playlist, or manage its place in the queue.'],
    ['Listen offline', 'Download Telegram tracks to keep them offline. For tracks over 20 MB, save the file in Telegram and use Locate file or Smart Local Matching in Wavefold.'],
  ] : [
    ['Create your bot', 'Open the verified @BotFather in Telegram. Send /newbot, choose a display name and a username ending in bot, then copy the full token.', link('botFather', 'Open BotFather')],
    ['Connect in Sources', 'Paste the token into Bot token and select Connect bot. Keep the token private and use a separate bot for each Wavefold installation.'],
    ['Pair your Telegram account', 'In Sources, select Open Telegram, then press Start in your bot’s chat. If Start already ran, use Copy pairing command and send the exact command to your bot. Return to Wavefold and check pairing.'],
    ['Send your first song', 'Forward or send an audio track to your bot from the paired account. Return within 24 hours and select Sync now. Your tracks will appear in Library.'],
  ]
  const switches = [['bot', 'Connect a bot'], ['player', 'Use Wavefold']].map(([key, label]) => {
    const selected = key === (player ? 'player' : 'bot')
    return `<button class="link${selected ? ' primary' : ''}" ${attrs('guide', key)} aria-pressed="${selected}">${tr(label)}</button>`
  }).join('')
  showPanel(text('Getting started'), `
    <div class="guideTabs" role="group" aria-label="${tr('Getting started')}">${switches}</div>
    <ol class="guideSteps">${steps.map(([title, body, action = '']) => `<li><strong>${tr(title)}</strong><p>${tr(body)}</p>${action}</li>`).join('')}</ol>
    ${!player ? `<p>${tr('If pairing is unavailable, turn off Offline mode in Settings.')}</p>` : ''}
    <div class="guideActions">${link('guideDone', 'Back to Sources', player ? 'player' : 'bot')}</div>`)
  panel.querySelector('[aria-pressed="true"]')?.focus()
}
