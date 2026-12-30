const fs = require('node:fs')
const lucide = require('lucide')
const { PNG } = require('pngjs')
const res = '../app/src/main/res/'
fs.copyFileSync(res + 'font/noto_sans_arabic.ttf', 'ui/noto_sans_arabic.ttf')
fs.copyFileSync('../app/src/main/assets/licenses/NotoSansArabic.txt', 'ui/NotoSansArabic-OFL.txt')
fs.copyFileSync('../LICENSE', 'ui/Wavefold-LICENSE.txt')
const dictionary = {}
for (const file of fs.readdirSync('../app/src/main/java/studio/wavefold').filter((f) => f.endsWith('.kt'))) {
  const code = fs.readFileSync('../app/src/main/java/studio/wavefold/' + file, 'utf8')
  for (const [, en, fa] of code.matchAll(
    /(?:tr\()?"([^"\n$]+)"(?: to |,\s*)"([^"\n$]*[\u0600-\u06ff][^"\n$]*)"/g,
  ))
    dictionary[en.trim()] = fa.trim()
}
const icons = {}
for (const key of 'Pill Pin Layers Monitor Ellipsis Maximize Minimize Pencil Image PictureInPicture2 Fullscreen Keyboard ArrowDownWideNarrow SquareMinus ChevronRight ChevronLeft GripVertical SquareCheck Square AudioLines Library ListMusic Send Settings Download Search Plus ArrowLeft Trash2 Play Pause Shuffle Repeat Repeat1 SkipBack SkipForward Heart EllipsisVertical CircleCheck Cloud ListEnd ListPlus ListVideo ChevronDown ChevronUp X Volume2 Timer Gauge Music Check CircleX RefreshCw FolderOpen Wifi HardDrive Globe Bell Headphones Disc3 ListStart ArrowUp ArrowDown CloudOff Maximize2 Minimize2 RotateCcw RotateCw'.split(
  ' ',
)) {
  if (!lucide[key]) throw Error(key)
  icons[key] = lucide[key]
    .map(
      ([tag, props]) =>
        '<' +
        tag +
        ' ' +
        Object.entries(props)
          .map(([k, v]) => k + '="' + v + '"')
          .join(' ') +
        '/>',
    )
    .join('')
}
fs.writeFileSync(
  'ui/icons.js',
  'const icons=' + JSON.stringify(icons) + ', dictionary=' + JSON.stringify(dictionary),
)
fs.mkdirSync('build', { recursive: true })
const png = new PNG({ width: 1024, height: 1024 })
for (let i = 0; i < 1024 * 1024; i++) {
  const x = ((i % 1024) / 1024) * 48 - 24,
    y = (Math.floor(i / 1024) / 1024) * 48 - 24
  const mark = [3, 10, 5, 13, 4].some(
    (h, n) => Math.hypot(x - (n - 2) * 7, Math.max(0, Math.abs(y) - h)) <= 2,
  )
  const corner = Math.hypot(Math.max(0, Math.abs(x) - 13), Math.max(0, Math.abs(y) - 13))
  png.data.set(
    mark ? [53, 244, 123, 255] : [8, 21, 13, Math.round(255 * Math.min(1, Math.max(0, (10 - corner) * 20)))],
    4 * i,
  )
}
fs.writeFileSync('build/icon.png', PNG.sync.write(png))

fs.copyFileSync('build/icon.png','ui/tray.png')
