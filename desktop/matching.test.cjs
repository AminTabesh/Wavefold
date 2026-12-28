const test = require('node:test')
const assert = require('node:assert/strict')
const { matches } = require('./matching.cjs')

const track = { fileId: 'id', bytes: 22000044, fileName: 'Song.wav',
  title: 'Song', artist: 'Artist', seconds: 300 }

test('automatic links require a large bot track with matching size and compatible duration', () => {
  const match = (t, size, seconds) => matches(t, 'song.wav', size, { seconds })
  assert.ok(match(track, track.bytes, 302))
  assert.equal(match(track, track.bytes, 303), false)
  assert.equal(match(track, track.bytes - 1, 300), false)
  assert.equal(match({ ...track, fileId: null }, track.bytes, 300), false)
  assert.equal(match({ ...track, bytes: 100 }, 100, 300), false)
})

test('renamed files need a matching title and corroborating metadata', () => {
  const match = meta => matches(track, 'renamed.wav', track.bytes, meta)
  assert.ok(match({ title: 'Song', artist: 'Artist' }))
  assert.ok(match({ title: 'Song', seconds: 301 }))
  assert.equal(match({ title: 'Song' }), false)
  assert.equal(match({ title: 'Other', seconds: 300 }), false)
})
