function paintTimeline(canvas,fraction,seed,scrubbing,primaryColor){
  const w = canvas.clientWidth,
    h = canvas.clientHeight,
    span = w - 16
  if (span <= 0) return
  const ratio = devicePixelRatio
  canvas.width = w * ratio
  canvas.height = h * ratio
  const ctx = canvas.getContext('2d')
  ctx.scale(ratio, ratio)
  const x = 8 + span * fraction,
    y = h / 2
  const n = Math.max(2, Math.round(span / 4)),
    emphasis = (scrubbing ? 1.3 : 1) * Math.min(1, h / 48)
  ctx.lineWidth = 2.3
  ctx.lineCap = 'round'
  for (let i = 0; i <= n; i++) {
    const bar = 8 + (span * i) / n
    const wave = Math.abs(
      Math.sin(i * 0.23 + seed) * 0.52 + Math.cos(i * 0.49) * 0.25 + Math.sin(i * 1.63) * 0.23,
    )
    const half = (3 + wave * 14) * emphasis
    ctx.strokeStyle = bar <= x ? primaryColor : '#ffffff45'
    ctx.beginPath()
    ctx.moveTo(bar, y - half)
    ctx.lineTo(bar, y + half)
    ctx.stroke()
  }
  for (const [radius, color] of [
    [11 * emphasis, primaryColor+'33'],
    [6 * emphasis, primaryColor],
    [2, '#0a0d0b'],
  ]) {
    ctx.fillStyle = color
    ctx.beginPath()
    ctx.arc(x, y, radius, 0, Math.PI * 2)
    ctx.fill()
  }
}
