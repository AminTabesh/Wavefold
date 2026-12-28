const demos = ['Midnight tide', 'Soft rain', 'Alpine air', 'Pink horizon', 'Breakwater'].map((title, i) => ({
  id: 'demo' + i,
  title,
  artist: 'Wavefold • Soundscapes',
  seconds: 30,
  demo: true,
}))
const colors = [
  ['064438', '31ce82', 'dcffa4', '073324'],
  ['154464', '44aaa9', 'c9ffce', '0f4053'],
  ['8c3f6b', 'fa987b', 'ffdc90', '642557'],
  ['532a8b', 'f086bd', 'ffd6c6', '492469'],
  ['174a98', '70bcfd', 'f4e3bf', '162b68'],
]
function landscape(t, wide, ratio = 960 / 280) {
  let seed = t.demo ? +t.id.at(-1) : [...t.title].reduce((n, c) => (n * 31 + c.charCodeAt(0)) | 0, 0)
  const [sky, mid, sun, land] = colors[Math.abs(seed) % 5].map((c) => '#' + c)
  const rand = () => (seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 4294967296
  const w = wide ? Math.round(ratio * 280) : 400,
    h = wide ? 280 : 400
  const x = w * (wide ? 0.755 : 0.38 + rand() * 0.28),
    y = h * 0.37
  const stars = Array.from(
    { length: 75 },
    () =>
      `<circle cx="${rand() * w}" cy="${rand() * h * 0.48}" r="${0.4 + rand()}" fill="white" opacity="${rand() * 0.75}"/>`,
  ).join('')
  let hills = ''
  for (let layer = 0; layer < 5; layer++) {
    const phase = rand() * 6
    let path = 'M0 ' + h
    for (let j = 0; j <= 180; j++) {
      const a = j / 180
      const b =
        0.49 +
        layer * 0.106 +
        0.085 * Math.sin(a * 6 + phase) +
        0.029 * Math.sin(a * 17 + phase) +
        0.011 * Math.sin(a * 39 + phase) +
        0.009 * rand()
      path += 'L' + (a * w).toFixed(1) + ' ' + (b * h).toFixed(1)
    }
    path += 'L' + w + ' ' + h + 'Z'
    hills += `<path fill="${mid}" d="${path}"/><path fill="${land}" opacity="${0.28 + layer * 0.18}" d="${path}"/>`
  }
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${w} ${h}" preserveAspectRatio="none">
  <defs><linearGradient id="sky" x2="0" y2=".7"><stop stop-color="${sky}"/><stop offset=".5" stop-color="${mid}"/><stop offset="1" stop-color="${sun}"/></linearGradient>
  <radialGradient id="glow"><stop stop-color="${sun}" stop-opacity=".6"/><stop offset="1" stop-color="${sun}" stop-opacity="0"/></radialGradient></defs>
  <rect width="100%" height="100%" fill="url(#sky)"/><circle cx="${x}" cy="${y}" r="${h * 0.4}" fill="url(#glow)"/>
  <circle cx="${x}" cy="${y}" r="${h * 0.166}" fill="${sun}"/>${stars}${hills}</svg>`
  return 'data:image/svg+xml;base64,' + btoa(svg)
}
const pictures = new Map()
function art(t, wide = false) {
  if (t.cover) return 'wave://art/' + t.id + '?v=' + (t.custom||0)
  const key = t.id + wide
  if (!pictures.has(key)) pictures.set(key, landscape(t, wide))
  return pictures.get(key)
}

// Port of Wave.soundscape for the five offline demos.
function demoUrl(index) {
  const data = new ArrayBuffer(960044)
  const view = new DataView(data)
  for (const [offset, text] of [
    [0, 'RIFF'],
    [8, 'WAVEfmt '],
    [36, 'data'],
  ])
    for (let i = 0; i < text.length; i++) view.setUint8(offset + i, text.charCodeAt(i))
  for (const [offset, value] of [
    [4, 960036],
    [16, 16],
    [20, 65537],
    [24, 16000],
    [28, 32000],
    [32, 1048578],
    [40, 960000],
  ])
    view.setUint32(offset, value, true)
  const smooth = [0.08, 0.52, 0.025, 0.18, 0.12][index]
  let low = 0
  for (let i = 0; i < 480000; i++) {
    const t = i / 16000
    low += (Math.random() * 2 - 1 - low) * smooth
    const level =
      (0.62 + 0.26 * Math.sin(t * (0.8 + index * 0.23)) + 0.1 * Math.sin(3.1 * t)) *
      Math.min(1, t * 3, (30 - t) * 3)
    view.setInt16(44 + i * 2, (low * level * 16000) / Math.sqrt(smooth * 5), true)
  }
  return URL.createObjectURL(new Blob([data], { type: 'audio/wav' }))
}
