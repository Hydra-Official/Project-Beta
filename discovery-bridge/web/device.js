// Keep large files out of localStorage. Only song metadata is used in playlists and queues.
let connection
function database() {
  if (!connection) connection = new Promise((resolve,reject) => {
    const request = indexedDB.open('beta-library',1)
    request.onupgradeneeded = () => {
      for (const name of ['tracks','files','lyrics']) request.result.createObjectStore(name)
    }
    request.onerror = () => reject(request.error)
    request.onsuccess = () => resolve(request.result)
  })
  return connection
}

async function transact(stores, mode, work) {
  const db = await database()
  return new Promise((resolve,reject) => {
    const tx = db.transaction(stores,mode)
    tx.onabort = () => reject(tx.error)
    const request = work(name => tx.objectStore(name))
    tx.oncomplete = () => resolve(request?.result)
  })
}

export const deviceTracks = () => transact(['tracks'],'readonly',s => s('tracks').getAll())
export const deviceFile = id => transact(['files'],'readonly',s => s('files').get(id))
export const lyricsFor = id => transact(['lyrics'],'readonly',s => s('lyrics').get(id))
export const saveLyrics = (id,lines) => transact(['lyrics'],'readwrite',s => s('lyrics').put(lines,id))
export const removeFile = id => transact(['tracks','files','lyrics'],'readwrite',s => {
  for (const name of ['tracks','files','lyrics']) s(name).delete(id)
})

export async function storeFiles(files) {
  const items = [...files].filter(f => f.size && (/^audio\//.test(f.type) ||
    /\.(mp3|wav|aac|m4a|flac|oga|ogg|opus|webm)$/i.test(f.name)))
  if (!items.length) throw Error('Choose audio files to add to your library.')
  await transact(['tracks','files'],'readwrite',s => {
    for (const file of items) {
      const name = file.name.replace(/\.[^.]+$/,'')
      const parts = name.split(' - ')
      const artist = parts.length > 1 ? parts.shift() : 'On this device'
      const id = 'local:'+file.name+':'+file.size+':'+file.lastModified
      s('tracks').put({id, title:parts.join(' - '), artist, local:true}, id)
      s('files').put(file, id)
    }
  })
}

export function parseLyrics(text) {
  const plain = [], timed = []
  const offset = Number(text.match(/\[offset:([+-]?\d+)\]/i)?.[1] || 0)/1000
  for (const line of text.split(/\r?\n/)) {
    const stamps = [...line.matchAll(/\[(\d+):(\d{1,2}(?:\.\d+)?)\]/g)]
    const words = line.replace(/^(?:\[[^\]]+\]\s*)+/,'').trim()
    if (!words) continue
    plain.push({words})
    for (const [,min,sec] of stamps) timed.push({words, at:Math.max(0, Number(min)*60+Number(sec)-offset)})
  }
  return timed.length ? timed.sort((a,b)=>a.at-b.at) : plain
}
