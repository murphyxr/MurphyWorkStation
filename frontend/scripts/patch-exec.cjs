// Preloaded with `node --require` BEFORE Vite is imported.
// Vite's windowsSafeRealPathSync() runs `exec("net use")` purely as an optimisation to
// learn about network drive mappings. In this sandbox child_process spawning raises
// EPERM synchronously (spawn failure), which crashes the build. Swallowing it makes Vite
// fall back to plain fs.realpathSync, which is correct for local drives.
const cp = require('child_process')

cp.exec = function (command, options, callback) {
  const cb = typeof options === 'function' ? options : callback
  if (typeof cb === 'function') {
    process.nextTick(() => cb(new Error('exec disabled by build shim: ' + command), '', ''))
  }
  const { EventEmitter } = require('events')
  const fake = new EventEmitter()
  fake.stdout = new EventEmitter()
  fake.stderr = new EventEmitter()
  fake.stdin = null
  fake.kill = () => {}
  return fake
}

if (process.env.DSH_BUILD_SHIM_VERBOSE === '1') {
  console.log('[shim] child_process.exec stubbed')
}
