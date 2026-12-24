import {icon} from './icons.js'
import {deviceTracks, deviceFile, storeFiles, removeFile, lyricsFor, saveLyrics, parseLyrics} from './device.js'
import {esc, countSongs, clock, cover, likeButton, more, trackList, collectionPage, devicePage,
  queuePage, browse, searchPage, homePage, libraryItems, libraryPage, links, settingsPage} from './views.js'

const $ = selector => document.querySelector(selector)
const content = $('#content'), audio = $('#audio'), query = $('#query')
function read(key, fallback=[]) {
  try { return JSON.parse(localStorage.getItem('pulse.'+key)) ?? fallback }
  catch { return fallback }
}
const save = (key, data) => localStorage.setItem('pulse.'+key, JSON.stringify(data))
function persist(key, data) {
  try { save(key,data); return true }
  catch { notify('Couldn’t save changes. Check browser storage.'); return false }
}
const library = read('playlists')
let likes = read('likes'), recent = read('recent'), searches = read('searches'), bookmarks = read('bookmarks')
let device=[], deviceUnavailable=false
const loaded=deviceTracks().then(tracks=>device=tracks).catch(()=>deviceUnavailable=true)
let historyEnabled=read('remember',true), grid=read('grid',true), sort=read('sort','recent')
let libraryFilter='All', libraryQuery='', resultFilter='All', results, detail
const session=read('queue',{})
let queue=session.tracks || [], index=session.index || 0, preview=[]
let displayed=[], view, timer, typing, rememberTimer
const current = () => queue[index] || preview[0]
const page = () => location.hash.slice(1) || 'home'
const activeList = () => library.find(p=>'list/'+p.id===page())
const items = () => libraryItems(library,likes,recent,device,bookmarks)
const sheet=$('#sheet'), lyricsDialog=$('#lyrics-dialog')

function notify(message) {
  const host=sheet.open?sheet:player.open?player:document.body
  host.append($('#message'))
  $('#message').textContent = message
  clearTimeout(timer)
  timer = setTimeout(() => $('#message').textContent='', 5000)
}

async function api(path, body, signal) {
  const options = body ? {method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)} : {}
  const res = await fetch('/v1/'+path, {...options,signal})
  const data = await res.json().catch(()=>null)
  if(!data) throw Error('The server is unavailable. Please try again.')
  if (!res.ok) throw Error(typeof data.detail === 'string' ? data.detail : 'Could not load music. Please try again.')
  return data
}

function refresh() {
  const entries=items()
  $('#saved').innerHTML=links(entries)
  if($('.shortcuts')) $('.shortcuts').innerHTML=links(entries.slice(0,6))
  $('#queue-size').textContent=queue.length?String(queue.length-index):''
  document.querySelectorAll('a[href^="#"]').forEach(a => a.classList.toggle('active',
    a.hash==='#'+page() || (a.closest('nav') && a.hash==='#'+page().split('/')[0])))
  const liked=new Set(likes.map(t=>t.id))
  document.querySelectorAll('[data-like]').forEach(el=>el.setAttribute('aria-pressed',liked.has(el.dataset.like)))
  document.querySelectorAll('[data-track]').forEach(el=>el.classList.toggle('playing',
    el.dataset.track===queue[index]?.id && (page()!=='queue' || +el.dataset.play===index)))
  if(page()==='library') filterLibrary()
}

function now() {
  const t=current()
  $('#now').innerHTML=t?`<button class="item" aria-label="Expand ${esc(t.title)}">${cover(t)}
    <span><b>${esc(t.title)}</b><small>${esc(t.artist)}</small></span></button>${likeButton(t)}${more('current',t)}`:
    `<a href="#search" class="item empty-now">${cover(null)}<span>Find music</span></a>`
  $('#now .item').inert=player.open
  $('#duration').textContent=clock(t?.duration_seconds)
  $('#expand').disabled=$('#lyrics').disabled=!t
  if(lyricsDialog.open) showLyrics()
  refresh()
}

function filterLibrary() {
  const target=$('.links')
  if(!target) return
  const entries=items().filter(entry=>(libraryFilter==='All' || entry.kind===libraryFilter) &&
    [entry.name,entry.subtitle].join(' ').toLowerCase().includes(libraryQuery.trim().toLowerCase()))
  if(sort==='name') entries.sort((a,b)=>a.name.localeCompare(b.name))
  if(sort==='size') entries.sort((a,b)=>(b.size || 0)-(a.size || 0))
  target.innerHTML=links(entries) || '<p>No matches in your library. <a href="#search">Browse music</a></p>'
}

function playlistPage(list) {
  displayed=list.tracks.filter(t=>t.id)
  return trackList(list.name,displayed,{
    description:list.description,missing:list.tracks.length-displayed.length,
    extra:`<button class="pill" id="add-songs" aria-label="Add songs" title="Add songs">${icon('plus')}<span>Add songs</span></button>
      <button class="pill outline" id="edit">${icon('edit')}Edit</button>
      <button class="icon" id="remove" aria-label="Remove playlist" title="Remove playlist">${icon('trash')}</button>`
  })
}

function localResults(q) {
  return device.filter(t=>[t.artist,t.title].join(' ').toLowerCase().includes(q.toLowerCase()))
}
function serverTrack(file) {
  const parts=file.name.replace(/\.[^.]+$/,'').split(' - ')
  const artist=parts.length>1?parts.shift():'Your library'
  return {id:'server:'+file.id,title:parts.join(' - '),artist,server:true}
}
function serverSignIn() {
  return `<h1>Private library</h1><p>Enter the key set for your server library.</p>
    <form id="server-signin"><input type="password" name="key" class="field" required
      autocomplete="off" aria-label="Library key" placeholder="Library key">
      <button class="green pill">Connect</button></form><p role="status" id="server-error"></p>`
}
function serverPage(tracks) {
  return trackList('Private library',tracks,{type:'Your uploaded files',
    description:'Choose your audio files to add them to this server.',
    extra:`<label class="pill outline" for="server-files">Add audio files</label>
      <input id="server-files" type="file" accept="audio/*,.flac,.m4a,.opus" multiple hidden>`})
}
content.addEventListener('submit',async e=>{
  if(e.target.id!=='server-signin') return
  e.preventDefault()
  const field=e.target.elements.key
  const response=await fetch('/v1/library/session',{method:'POST',headers:{'Content-Type':'application/json'},
    body:JSON.stringify({token:field.value})})
  field.value=''
  if(response.ok) render()
  else $('#server-error').textContent=response.status===401?'Invalid library key.':'Library unavailable.'
})
content.addEventListener('change',async e=>{
  if(e.target.id!=='server-files') return
  const files=[...e.target.files]
  e.target.value=''
  for(const file of files) {
    try {
      const created=await fetch('/v1/library/uploads',{method:'POST',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({name:file.name,size:file.size})})
      if(!created.ok) throw Error('Could not start upload.')
      const {id}=await created.json()
      const task=fetch('/v1/library/uploads/'+id,{method:'PUT',body:file})
      const item=serverTrack({id,name:file.name})
      if(page()==='server') { displayed=[...displayed,item]; redraw(serverPage(displayed)) }
      queue=[item]
      play(0)
      const completed=await task
      if(!completed.ok) throw Error('Upload failed. Check the file and retry.')
      notify('Saved '+file.name)
    } catch(error) { notify(error.message) }
  }
})
function showResults() {
  const result=searchPage(results,localResults(results.term),resultFilter)
  displayed=result.tracks
  return result.html
}

function redraw(html) {
  const top=$('main').scrollTop
  content.innerHTML=html
  refresh()
  $('main').scrollTop=top
}

function redrawQueue() {
  displayed=queue
  redraw(queuePage(queue,index))
}

async function render() {
  clearTimeout(typing)
  clearTimeout(rememberTimer)
  if(matchDialog.open) matchDialog.close()
  if(sheet.open) sheet.close()
  view?.abort()
  view=new AbortController()
  const {signal}=view
  const get=path=>api('catalog/'+path,null,signal)
  const [route,id]=page().split('/')
  displayed=[]
  results=detail=null
  $('main').scrollTop=0
  if(route!=='search') query.value=''
  content.innerHTML='<div class="loading" role="status">Loading…</div>'
  refresh()
  try {
    await loaded
    if(signal.aborted) return
    let html
    const term=decodeURIComponent(id || '')
    if(route==='search') {
      if(query.value.trim()!==term) query.value=term
      if(!term) {
        query.focus()
        html=browse(searches)
      } else {
        let data
        if(localResults(term).length) {
          results={term,tracks:[],pending:true}
          resultFilter='All'
          redraw(showResults())
        }
        try { data=await get('search?q='+encodeURIComponent(term)) }
        catch(error) { data={tracks:[],error:error.message} }
        if(signal.aborted) return
        if(!results?.pending) resultFilter='All'
        results={...data,term}
        html=showResults()
        if(!data.error) rememberTimer=setTimeout(()=>rememberSearch(term),1200)
      }
    } else if(route==='library') {
      html=libraryPage(libraryFilter,grid,sort)
    } else if(route==='list') {
      const list=activeList()
      if(!list) throw Error('Playlist not found in this browser.')
      html=playlistPage(list)
    } else if(route==='device') {
      displayed=device
      html=devicePage(device)+(deviceUnavailable?'<p>Allow site storage in your browser to keep local files.</p>':'')
    } else if(route==='server') {
      const response=await fetch('/v1/library/tracks',{signal})
      if(response.status===401) html=serverSignIn()
      else if(response.status===404) html='<h1>Private library</h1><p>The server library is disabled.</p>'
      else {
        if(!response.ok) throw Error('Could not open the private library.')
        const data=await response.json()
        displayed=data.tracks.map(serverTrack)
        html=serverPage(displayed)
      }
    } else if(route==='likes' || route==='recent') {
      displayed=route==='likes'?likes:recent
      html=trackList(route==='likes'?'Liked Songs':'Recently played',displayed,{
        type:'Your library', image:cover(null,route==='likes'?'heart':'recent'),
        extra:route==='recent' && recent.length?'<button class="pill outline" id="clear-recent">Clear history</button>':''
      })
    } else if(route==='queue') {
      displayed=queue
      html=queuePage(queue,index)
    } else if(route==='settings') {
      html=settingsPage(historyEnabled)
    } else if(['collections','artists'].includes(route)) {
      const data=await get(route+'/'+encodeURIComponent(term))
      if(signal.aborted) return
      detail=data
      displayed=data.tracks
      html=collectionPage(data,bookmarks.some(t=>t.path===page()))
    } else {
      let data
      try { data=await get('home'+(term?'?genre='+encodeURIComponent(term):'')) }
      catch(error) { data={tracks:[],error:error.message} }
      if(signal.aborted) return
      displayed=data.tracks
      if(route==='mix' && data.error) throw Error(data.error)
      html=route==='mix'?trackList(term?term+' Mix':'Daily Mix',displayed,{type:'Beta mix'}):homePage(data,term,items())
      if(!queue.length && displayed.length) { preview=displayed; now() }
    }
    content.innerHTML=html
    if($('#filter-library')) $('#filter-library').value=libraryQuery
    const selected=$('.genres-nav [aria-current]')
    if(selected) selected.parentNode.scrollLeft=selected.offsetLeft-selected.parentNode.offsetLeft-16
    animatePage()
    refresh()
  } catch(error) {
    if(!signal.aborted) content.innerHTML=`<p>${esc(error.message)}</p><button class="pill" id="retry">Try again</button>`
  }
}

function rememberSearch(q) {
  clearTimeout(rememberTimer)
  searches=[q,...searches.filter(s=>s.toLowerCase()!==q.toLowerCase())].slice(0,12)
  persist('searches',searches)
}

function search(submit=false) {
  const q=query.value.trim()
  if(q.length===1) {
    if(submit) notify('Enter at least two characters.')
    if(page().startsWith('search/')) {
      view.abort()
      results=null
      displayed=[]
      content.innerHTML='<p>Enter at least two characters to search.</p>'
    }
    return
  }
  if(submit && q) rememberSearch(q)
  const path=q?'search/'+encodeURIComponent(q):'search'
  if(page()===path) { if(q && (!results || results.pending)) render(); return }
  if(page().startsWith('search/')) {
    history.replaceState(null,'','#'+path)
    render()
  } else location.hash=path
}
query.oninput=()=>{
  clearTimeout(typing)
  clearTimeout(rememberTimer)
  if(page().startsWith('search/')) view.abort()
  typing=setTimeout(search,query.value?300:0)
}
$('#search').onsubmit=e=>{e.preventDefault();clearTimeout(typing);search(true)}
$('#back').onclick=()=>history.back()
$('#forward').onclick=()=>history.forward()
window.addEventListener('hashchange',render)

content.addEventListener('input',e=>{
  const field=e.target
  if(field.id==='filter-library') {
    libraryQuery=field.value
    filterLibrary()
  } else if(field.id==='filter-songs') {
    let found=false
    content.querySelectorAll('.row').forEach(row=>{
      row.hidden=!row.textContent.toLowerCase().includes(field.value.toLowerCase().trim())
      found ||= !row.hidden
    })
    $('#no-songs').hidden=found
  } else if(field.id==='sort') {
    sort=field.value
    persist('sort',sort)
    filterLibrary()
  } else if(field.id==='history-enabled') {
    historyEnabled=field.checked
    persist('remember',historyEnabled)
  }
})

// All edits share the original playlist array, including gaps from imports.
function updateLibrary(next) {
  if(!persist('playlists',next)) return false
  library.splice(0,library.length,...next)
  if(activeList()) redraw(playlistPage(activeList()))
  else refresh()
  return true
}
function updateList(list) {
  return updateLibrary(library.map(p=>p.id===list.id?list:p))
}

function showSheet(title,body) {
  document.body.append($('#message'))
  sheet.innerHTML=`<button class="icon close" aria-label="Close">${icon('close')}</button>
    <h2 id="sheet-title">${esc(title)}</h2>${body}`
  $('#sheet .close').onclick=()=>sheet.close()
  if(!sheet.open) sheet.showModal()
  sheet.scrollTop=0
}
sheet.addEventListener('click',e=>{
  if(e.target!==sheet) return
  const box=sheet.getBoundingClientRect()
  if(e.clientX<box.left || e.clientX>box.right || e.clientY<box.top || e.clientY>box.bottom) sheet.close()
})

function editList(list,track) {
  showSheet(list?'Edit playlist':'New playlist',`<form id="playlist-form">
    <label>Name<input name="name" required maxlength="100" placeholder="My playlist" value="${esc(list?.name)}"></label>
    <label>Description <small>Optional</small>
      <textarea name="description" maxlength="400" rows="3" placeholder="What’s this playlist for?">${esc(list?.description)}</textarea></label>
    <button class="pill green" type="submit">${list?'Save changes':track?'Create and add song':'Create playlist'}</button></form>`)
  const editor=$('#playlist-form')
  const name=editor.elements.namedItem('name')
  name.focus()
  name.oninput=()=>name.setCustomValidity('')
  editor.onsubmit=e=>{
    e.preventDefault()
    if(!name.value.trim()) {
      name.setCustomValidity('Enter a playlist name.')
      return name.reportValidity()
    }
    const updated={...(list || {id:'mix-'+(crypto.randomUUID?.() || crypto.getRandomValues(new Uint32Array(4)).join('-')),tracks:track?[track]:[]}),
      name:name.value.trim(),description:editor.elements.description.value.trim()}
    if(!(list?updateList(updated):updateLibrary([updated,...library]))) return
    sheet.close()
    if(track) notify('Added to '+updated.name)
    else location.hash='list/'+updated.id
  }
}

function choosePlaylist(track) {
  showSheet('Add to playlist',`<button class="item new-list">${icon('plus')} New playlist</button>
    ${library.map((p,i)=>{
      const exists=p.tracks.some(t=>t.id===track.id)
      return `<button class="item" data-list="${i}" ${exists?'disabled':''}>${cover(p.tracks.find(t=>t.id))}
        <span><b>${esc(p.name)}</b><small>${exists?'Already added':countSongs(p.tracks.length)}</small></span></button>`
    }).join('')}`)
  $('#sheet .new-list').onclick=()=>editList(null,track)
  sheet.querySelectorAll('[data-list]').forEach(btn=>{
    const target=library[btn.dataset.list]
    btn.onclick=()=>{
      const latest=library.find(p=>p.id===target.id)
      if(!latest) return choosePlaylist(track)
      if(!updateList({...latest,tracks:[...latest.tracks,track]})) return
      sheet.close()
      notify('Added to '+latest.name)
    }
  })
}

function addSongs() {
  const list=activeList()
  if(!list) return
  showSheet('Add songs',`<small>Adding to ${esc(list.name)}</small>
    <input type="search" id="add-query" aria-label="Find songs to add" placeholder="Search for songs" maxlength="160" autocomplete="off">
    <div id="suggestions"></div>`)
  const field=$('#add-query'), suggestions=$('#suggestions')
  let waiting, request
  function cancel() {
    clearTimeout(waiting)
    request?.abort()
  }
  function choices(tracks,message='') {
    const latest=activeList()
    if(!latest || latest.id!==list.id) return sheet.close()
    const included=new Set(latest.tracks.map(t=>t.id))
    const unique=[...new Map(tracks.map(t=>[t.id,t])).values()]
    suggestions.innerHTML=(message?`<p role="status">${esc(message)}</p>`:'')+unique.map((track,i)=>{
      const selected=included.has(track.id)
      return `<button class="item match-row" data-add="${i}" ${selected?'disabled':''}>
        ${cover(track)}<span><b>${esc(track.title)}</b><small>${esc(track.artist)}</small></span>
        ${icon(selected?'check':'plus')}</button>`
    }).join('')
    suggestions.onclick=e=>{
      const button=e.target.closest('[data-add]')
      if(!button) return
      const track=unique[button.dataset.add]
      const target=activeList()
      if(!target || target.id!==list.id) return sheet.close()
      if(!target.tracks.some(t=>t.id===track.id) && !updateList({...target,tracks:[...target.tracks,track]})) return
      button.disabled=true
      button.lastElementChild.outerHTML=icon('check')
    }
  }
  field.oninput=()=>{
    cancel()
    const q=field.value.trim()
    if(q.length<2) {
      const suggested=[...likes,...recent,...device].slice(0,20)
      choices(suggested,suggested.length?'From your library':'Enter a song or artist to find songs.')
      return
    }
    const local=localResults(q)
    choices(local,'Searching…')
    request=new AbortController()
    const {signal}=request
    waiting=setTimeout(async()=>{
      try {
        const {tracks}=await api('catalog/search?q='+encodeURIComponent(q),null,signal)
        if(!signal.aborted) choices([...tracks,...local],tracks.length || local.length?'':'No songs found.')
      } catch {
        if(!signal.aborted) choices(local,'Online search is unavailable. Try again shortly.')
      }
    },280)
  }
  sheet.addEventListener('close',cancel,{once:true})
  field.oninput()
  field.focus()
}

function toggleLike(track) {
  if(!track) return
  const liked=likes.some(t=>t.id===track.id)
  const next=liked?likes.filter(t=>t.id!==track.id):[track,...likes]
  if(!persist('likes',next)) return
  likes=next
  if(page()==='likes') render()
  else refresh()
  notify(liked?'Removed from Liked Songs':'Saved to Liked Songs')
}

function songOptions(pos) {
  const fromPlayer=pos==='current'
  const track=fromPlayer?current():displayed[pos]
  if(!track) return
  const liked=likes.some(t=>t.id===track.id)
  const actions=[
    ['add','Add to playlist',()=>choosePlaylist(track)],
    ['heart',liked?'Remove from Liked Songs':'Save to Liked Songs',()=>toggleLike(track)],
    ['next','Play next',()=>enqueue([track],true)],
    ['queue','Add to queue',()=>enqueue([track])]
  ]
  const list=activeList()
  if(list && !fromPlayer) {
    const positions=list.tracks.flatMap((t,i)=>t.id?[i]:[])
    const position=positions[pos]
    function change(direction) {
      if(activeList()!==list) return notify('Playlist changed. Open the menu again.')
      const tracks=[...list.tracks]
      if(!direction) tracks.splice(position,1)
      else {
        const to=positions[Number(pos)+direction]
        tracks[position]=tracks[to]
        tracks[to]=track
      }
      updateList({...list,tracks})
    }
    if(+pos>0) actions.push(['up','Move up',()=>change(-1)])
    if(+pos<positions.length-1) actions.push(['down','Move down',()=>change(1)])
    actions.push(['close','Remove from playlist',()=>change(0)])
  }
  if(track.artist_id) actions.push(['artist','Go to artist',()=>navigate('artists/'+encodeURIComponent(track.artist_id))])
  if(track.album_id) actions.push(['album','Go to album',()=>navigate('collections/'+encodeURIComponent(track.album_id))])
  if(track.local && page()==='device' && !fromPlayer)
    actions.push(['trash','Remove from this browser',()=>forgetFile(track)])
  showSheet(track.title,`<div class="song-detail">${cover(track)}<small>${esc(track.artist)}</small></div>
    ${actions.map(([symbol,label],i)=>`<button class="item" data-option="${i}">${icon(symbol)}${label}</button>`).join('')}`)
  sheet.querySelectorAll('[data-option]').forEach(btn=>btn.onclick=()=>{
    sheet.close()
    actions[btn.dataset.option][2]()
  })
}

function navigate(path) {
  if(player.open) minimizePlayer()
  location.hash=path
}

function toggleBookmark() {
  const saved=bookmarks.some(t=>t.path===page())
  const entry={...(detail.artist || detail.collection),path:page()}
  const next=saved?bookmarks.filter(t=>t.path!==page()):[entry,...bookmarks]
  if(!persist('bookmarks',next)) return
  bookmarks=next
  redraw(collectionPage(detail,!saved))
  notify(saved?'Removed from your library':'Saved to your library')
}

$('#local-files').onchange=async e=>{
  const input=e.target
  if(!input.files.length) return
  try {
    await storeFiles(input.files)
    device=await deviceTracks()
    deviceUnavailable=false
    if(page()==='device') render()
    else location.hash='device'
    notify('Songs saved in this browser')
  } catch(error) {
    notify(error.name==='Error'?error.message:'Couldn’t add files. Check available browser storage.')
  } finally { input.value='' }
}

async function forgetFile(track) {
  if(!confirm('Remove this file from Beta, including its playlist entries? The original file on your device will stay intact.')) return
  try { await removeFile(track.id) }
  catch { return notify('Unable to remove file.') }
  const without=tracks=>tracks.filter(t=>t.id!==track.id)
  device=without(device)
  likes=without(likes)
  recent=without(recent)
  persist('likes',likes)
  persist('recent',recent)
  updateLibrary(library.map(list=>({...list,tracks:without(list.tracks)})))
  if(current()?.id===track.id) {
    audio.pause()
    resetSource()
  }
  const before=without(queue.slice(0,index)).length
  queue=without(queue)
  index=Math.min(before,Math.max(0,queue.length-1))
  saveQueue()
  now()
  render()
}

document.addEventListener('click',e=>{
  const btn=e.target.closest('button')
  if(!btn) return
  const d=btn.dataset
  if(btn.id==='show-missing') {
    if(activeList()) showMissing(activeList())
  } else if(d.missing!=null) {
    if(activeList()) openMatch(activeList(), Number(d.missing))
  } else if(d.step) {
    const cards=btn.closest('section').querySelector('.cards')
    cards.scrollBy({left:Number(d.step)*cards.clientWidth,behavior:reducedMotion.matches?'instant':'smooth'})
  } else if(d.play!=null || 'mix' in d) {
    if(results) rememberSearch(results.term)
    if(page()!=='queue') queue=[...displayed]
    if('mix' in d) shuffleQueue(0)
    play(Number(d.play || 0))
  } else if(d.like) toggleLike([...displayed,current()].find(t=>t?.id===d.like))
  else if(d.more!=null) songOptions(d.more)
  else if('create' in d) editList()
  else if('append' in d) enqueue(displayed)
  else if('files' in d) $('#local-files').click()
  else if('import' in d) $('header .import').click()
  else if(d.up || d.down || d.drop) {
    const i=Number(d.up || d.down || d.drop)
    if(i<=index || i>=queue.length) return
    const [moved]=queue.splice(i,1)
    if(!d.drop) queue.splice(i+(d.up?-1:1),0,moved)
    saveQueue()
    redrawQueue()
  } else if(d.forget!=null || btn.id==='clear-searches') {
    searches=d.forget!=null?searches.filter((q,i)=>i!==Number(d.forget)):[]
    persist('searches',searches)
    if(page()==='search') redraw(browse(searches))
    else notify('Recent searches cleared')
  } else if(d.result) {
    resultFilter=d.result
    redraw(showResults())
    $('.chips [aria-pressed=true]').scrollIntoView({inline:'nearest',block:'nearest'})
  } else if(d.library || btn.id==='layout') {
    if(d.library) libraryFilter=d.library
    else { grid=!grid; persist('grid',grid) }
    redraw(libraryPage(libraryFilter,grid,sort))
    $('#filter-library').value=libraryQuery
  } else if(btn.id==='bookmark') toggleBookmark()
  else if(btn.id==='clear-queue') {
    queue=queue.slice(0,index+1)
    saveQueue()
    redrawQueue()
  } else if(btn.id==='clear-recent' && confirm('Clear recently played songs in this browser?')) {
    recent=[]
    persist('recent',recent)
    render()
    notify('Listening history cleared')
  } else if(btn.id==='retry') render()
  else if(btn.id==='add-songs') addSongs()
  else if(btn.id==='edit') editList(activeList())
  else if(btn.id==='remove' && confirm('Remove this playlist from this browser?')) {
    const list=activeList()
    if(updateLibrary(library.filter(p=>p!==list))) location.hash='library'
  }
})

function saveQueue() {
  persist('queue',{tracks:queue,index})
}
function enqueue(tracks,next=false) {
  const empty=!queue.length
  if(empty) index=0
  queue.splice(next?index+1:queue.length,0,...tracks)
  saveQueue()
  if(empty) now()
  if(page()==='queue') redrawQueue()
  else refresh()
  notify((next?'Playing next':'Added to queue')+' · '+(tracks.length===1?tracks[0].title:countSongs(tracks.length)))
}

// Shuffle upcoming tracks once so Play next, manual edits and Back all respect the displayed queue.
function shuffleQueue(start) {
  for(let i=queue.length-1;i>start;i--) {
    const j=start+Math.floor(Math.random()*(i-start+1))
    const swap=queue[j]
    queue[j]=queue[i]
    queue[i]=swap
  }
}

let localUrl, playAttempt=0
function resetSource() {
  playAttempt++
  $('#toggle').removeAttribute('aria-busy')
  audio.removeAttribute('src')
  audio.load()
  if(localUrl) URL.revokeObjectURL(localUrl)
  localUrl=null
}

async function play(i) {
  if(!queue.length) queue=[...preview]
  if(!queue[i]) return
  const changed=index!==i
  index=i
  const attempt=++playAttempt
  // Start opening the selected file before serializing or rendering a large queue.
  startSelection(current(),changed,attempt)
  saveQueue()
  now()
  if(page()==='queue') redrawQueue()
}

async function startSelection(t,changed,attempt) {
  const started=performance.now()
  $('#toggle').setAttribute('aria-busy','true')
  try {
    let src
    if(t.local) {
      if(audio.dataset.local===t.id && localUrl) src=localUrl
      else {
        audio.pause()
        const file=await deviceFile(t.id)
        if(attempt!==playAttempt) return
        if(!file) throw Error('File missing')
        if(localUrl) URL.revokeObjectURL(localUrl)
        src=localUrl=URL.createObjectURL(file)
        audio.dataset.local=t.id
      }
    } else {
      if(localUrl) URL.revokeObjectURL(localUrl)
      localUrl=null
      src=t.server?'/v1/library/tracks/'+encodeURIComponent(t.id.slice(7))+'/stream':
        '/v1/catalog/tracks/'+encodeURIComponent(current().id)+'/stream'
    }
    if(audio.getAttribute('src')!==src) audio.src=src
    else if(changed || audio.ended) audio.currentTime=0
    await audio.play()
    if(attempt===playAttempt) {
      performance.clearMeasures('beta-play-start')
      performance.measure('beta-play-start',{start:started,end:performance.now()})
    }
  } catch(e) {
    if(attempt===playAttempt && e.name!=='AbortError') notify('Unable to play this song. Try another track.')
  } finally {
    if(attempt===playAttempt) $('#toggle').removeAttribute('aria-busy')
  }
}

let repeat=read('repeat',0)
function updateRepeat() {
  audio.loop=repeat===2
  $('#repeat').ariaPressed=String(repeat!==0)
  $('#repeat').dataset.mode=repeat
  $('#repeat').ariaLabel=$('#repeat').title=['Repeat off','Repeat all','Repeat one'][repeat]
}
updateRepeat()
function move(direction,auto=false) {
  if(!queue.length) queue=[...preview]
  if(!queue.length) return
  const next=index+direction
  if(auto && next===queue.length && repeat===0) return
  play((next+queue.length)%queue.length)
}

$('#toggle').onclick=()=>current()?audio.paused?play(index):audio.pause():navigate('home')
$('#next').onclick=()=>move(1)
$('#prev').onclick=()=>audio.currentTime>4?audio.currentTime=0:move(-1)
$('#shuffle').onclick=()=>{
  if(!queue.length) queue=[...preview]
  if(queue.length-index<3) return notify('Add at least two upcoming songs to shuffle.')
  shuffleQueue(index+1)
  saveQueue()
  if(page()==='queue') redrawQueue()
  notify('Shuffled upcoming songs')
}
$('#shuffle').removeAttribute('aria-pressed')
$('#shuffle').title='Shuffle upcoming songs'
$('#repeat').onclick=()=>{
  repeat=(repeat+1)%3
  persist('repeat',repeat)
  updateRepeat()
  notify($('#repeat').title)
}
audio.onended=()=>move(1,true)
audio.onplaying=()=>{
  const t=current()
  if(!historyEnabled || !t) return
  recent=[t,...recent.filter(r=>r.id!==t.id)].slice(0,50)
  persist('recent',recent)
  refresh()
}
audio.onplay=audio.onpause=()=>{
  $('#toggle').innerHTML=icon(audio.paused?'play':'pause')
  $('#toggle').ariaLabel=audio.paused?'Play':'Pause'
}
function fill(input) {
  input.style.setProperty('--fill',(input.value/input.max*100)+'%')
}
audio.ontimeupdate=audio.ondurationchange=()=>{
  syncLines()
  $('#elapsed').textContent=clock(audio.currentTime)
  $('#duration').textContent=clock(audio.duration || current()?.duration_seconds)
  $('#seek').value=audio.currentTime/audio.duration*100 || 0
  fill($('#seek'))
}
$('#seek').oninput=e=>{if(Number.isFinite(audio.duration)) audio.currentTime=audio.duration*e.target.value/100}
$('#mute').onclick=()=>audio.muted=!audio.muted
$('#volume').oninput=e=>{audio.muted=false;audio.volume=Number(e.target.value)}
audio.onvolumechange=()=>{
  persist("volume",audio.volume)
  const silent=audio.muted || !audio.volume
  $('#volume').value=silent?0:audio.volume
  fill($('#volume'))
  $('#mute').innerHTML=icon(silent?'muted':'volume')
  $('#mute').ariaLabel=silent?'Unmute':'Mute'
}
audio.volume=read("volume",1)
$("#volume").value=audio.volume
fill($('#volume'))

// One set of transport controls stays mounted while the compact player expands.
const compact=matchMedia('(max-width:760px)')
const reducedMotion=matchMedia('(prefers-reduced-motion:reduce)')
const footer=$('footer'), player=$('#expanded-player')
const tabs=['home','search','library']
const tabIndex=()=>tabs.indexOf(page().split('/')[0])
let lastTab=tabIndex()
function animatePage() {
  const next=tabIndex()
  if(!page().includes('/') && next>=0 && lastTab>=0 && next!==lastTab && compact.matches && !reducedMotion.matches) {
    content.animate([{transform:`translateX(${next>lastTab?42:-42}px)`,opacity:.45},
      {transform:'none',opacity:1}],{duration:230,easing:'ease-out'})
  }
  lastTab=next
}

function expandPlayer() {
  if(!current() || player.open) return
  $('#now .item').inert=true
  player.append(footer)
  player.showModal()
}
let collapsing=false
async function minimizePlayer() {
  if(!player.open || collapsing) return
  collapsing=true
  if(compact.matches && !reducedMotion.matches) {
    const exit=player.animate([{transform:getComputedStyle(player).transform},{transform:'translateY(100%)'}],
      {duration:220,easing:'ease-out'})
    await exit.finished
  }
  document.body.append($('#message'))
  player.close()
  player.before(footer)
  collapsing=false
  const item=$('#now .item')
  if(item) {
    item.inert=false
    item.focus({preventScroll:true})
  }
}
$('#minimize').onclick=minimizePlayer
player.oncancel=e=>{e.preventDefault();minimizePlayer()}
function searchPrompt() {
  query.placeholder=compact.matches?'Search music':'What do you want to play?'
}
searchPrompt()
compact.onchange=()=>{
  searchPrompt()
  if(!compact.matches) minimizePlayer()
  now()
}
$('#now').addEventListener('click',e=>{
  if(e.target.closest('.item')) expandPlayer()
})
window.addEventListener('hashchange',minimizePlayer)

$('#expand').onclick=expandPlayer
$('.extras a').addEventListener('click',minimizePlayer)
document.addEventListener('keydown',e=>{
  if(e.ctrlKey || e.altKey || e.metaKey || e.target.closest('input,textarea,select') ||
    document.querySelector('dialog[open]:not(#expanded-player)')) return
  if(e.key==='/' && !player.open) query.focus()
  else if(e.code==='Space' && !e.target.closest('button,a,summary')) $('#toggle').click()
  else if(e.shiftKey && e.key==='ArrowRight') move(1)
  else if(e.shiftKey && e.key==='ArrowLeft') move(-1)
  else if(e.key.toLowerCase()==='m') $('#mute').click()
  else if(e.key.toLowerCase()==='f') player.open?minimizePlayer():expandPlayer()
  else return
  e.preventDefault()
})

function swipeSong(track,saveSong) {
  if(!track?.id) return
  if(!saveSong) return enqueue([track])
  if(likes.some(t=>t.id===track.id)) return notify('Already in Liked Songs')
  toggleLike(track)
}

function bindSwipe(element, controls) {
  let start, axis, moving, ignoreClick=false
  function reset() {
    if(start?.row) {
      start.row.style.removeProperty('--drag')
      delete start.row.dataset.action
    }
    start=null
    axis=null
    if(moving) {
      const from=moving.style.transform
      moving.style.removeProperty('transform')
      if(!collapsing && !reducedMotion.matches) {
        moving.animate([{transform:from},{transform:'none'}],{duration:175,easing:'ease-out'})
      }
      moving=null
    }
  }
  element.addEventListener('pointerdown',e=>{
    ignoreClick=false
    if(!e.isPrimary) return reset()
    if(collapsing || !compact.matches || e.pointerType==='mouse' || e.target.closest('input,.cards,.chips,.transport,.progress,.extras,[data-like],[data-more]')) return
    if(!controls && (tabIndex()<0 || e.clientX<22 || e.clientX>innerWidth-22)) return
    const miniItem=controls && !player.open && e.target.closest('#now .item')
    const row=!controls && page().startsWith('search/') && e.target.closest('.row')
    const song=row && displayed[Number(row.querySelector('[data-play]').dataset.play)]
    start={x:e.clientX,y:e.clientY,id:e.pointerId,miniItem,row,song}
  })
  element.addEventListener('pointermove',e=>{
    if(!start || e.pointerId!==start.id) return
    const dx=e.clientX-start.x, dy=e.clientY-start.y
    if(!axis) {
      if(Math.hypot(dx,dy)<10) return
      if(Math.abs(dx)>1.35*Math.abs(dy)) axis='x'
      else if(controls && Math.abs(dy)>1.35*Math.abs(dx) && (player.open?dy>0:dy<0)) axis='y'
      else return reset()
      element.setPointerCapture(e.pointerId)
      ignoreClick=true
    }
    if(start.row) {
      start.row.dataset.action=dx<0?'Save':'Queue'
      start.row.style.setProperty('--drag',Math.max(-112,Math.min(112,dx))+'px')
    } else if(controls && !reducedMotion.matches) {
      moving=axis==='y' && player.open ? player : footer
      if(axis==='x') moving.style.transform=`translateX(${dx*.22}px)`
      else moving.style.transform=`translateY(${player.open?Math.max(0,dy):Math.min(0,dy*.35)}px)`
    }
  })
  element.addEventListener('pointercancel',reset)
  element.addEventListener('pointerup',e=>{
    if(!start || e.pointerId!==start.id) return
    const dx=e.clientX-start.x, dy=e.clientY-start.y, horizontal=axis==='x'
    const vertical=axis==='y' && Math.abs(dy)>1.35*Math.abs(dx)
    if(vertical && dy>=72) minimizePlayer()
    // Browsers can suppress the synthetic click just after a drag.
    const tap=!axis && start.miniItem && start.miniItem.contains(e.target) && Math.hypot(dx,dy)<10
    const expand=tap || (vertical && dy<=-32 && !player.open)
    const {row,song}=start
    reset()
    if(row) {
      if(horizontal && Math.abs(dx)>=72 && Math.abs(dx)>1.35*Math.abs(dy) && row.isConnected)
        swipeSong(song,dx<0)
      return
    }
    if(horizontal && Math.abs(dx)>=56 && Math.abs(dx)>1.35*Math.abs(dy)) {
      const step=dx<0?1:-1
      if(controls) move(step)
      else {
        const destination=tabs[tabIndex()+step]
        if(destination) location.hash=destination
      }
    } else if(expand) expandPlayer()
  })
  element.addEventListener('click',e=>{
    if(ignoreClick && e.detail!==0) {
      e.preventDefault()
      e.stopImmediatePropagation()
      ignoreClick=false
    }
  },true)
}
bindSwipe(content,false)
bindSwipe(footer,true)
bindSwipe($('.player-heading'),true)

function matchRow(track, position, candidate) {
  const detail=[track.artist,track.album,clock(track.duration_seconds ?? track.duration_ms/1000)]
    .filter(Boolean).join(' • ')
  return `<button class="item match-row" data-${candidate?'choice':'missing'}="${position}">
    ${cover(track)}<span><b>${esc(track.title)}</b><small>${esc(detail)}</small></span>
    ${icon(candidate?'plus':'search')}</button>`
}

const matchDialog=$('#match-dialog')
const matchQuery=$('#match-query'), matchStatus=$('#match-status'), matchResults=$('#match-results')
const missingRows=$('#missing-rows'), matchList=$('#match-list'), matchSearch=$('#match-search')
let cancelSearch, selectedPosition, listScroll=0

function showMissing(list, returning=false) {
  cancelSearch?.()
  const missing=list.tracks.flatMap((track,position)=>track.id?[]:[matchRow(track,position,false)])
  if(!missing.length) {
    matchDialog.close()
    $('#content h1').focus({preventScroll:true})
    return
  }
  $('#match-heading').textContent=`Needs a match (${missing.length})`
  matchDialog.setAttribute('aria-labelledby','match-heading')
  matchSearch.hidden=true
  matchList.hidden=false
  missingRows.innerHTML=missing.join('')
  if(!matchDialog.open) matchDialog.showModal()
  missingRows.scrollTop=returning?listScroll:0
  const focus=returning && missingRows.querySelector(`[data-missing="${selectedPosition}"]`)
  ;(focus || $('#match-list .close')).focus({preventScroll:true})
}

function backToMissing() {
  const list=library.find(p=>'list/'+p.id===page())
  if(list) showMissing(list,true)
  else matchDialog.close()
}

$('#match-dialog .close').onclick=()=>matchDialog.close()
$('#match-back').onclick=backToMissing
matchDialog.oncancel=e=>{
  if(!matchSearch.hidden) {
    e.preventDefault()
    backToMissing()
  }
}
matchDialog.onclose=()=>{
  cancelSearch?.()
  cancelSearch=null
  missingRows.replaceChildren()
  matchResults.replaceChildren()
  matchResults.onclick=null
  matchQuery.oninput=null
  matchQuery.onkeydown=null
}

function openMatch(list, position) {
  const original=list.tracks[position]
  if(!original || original.id || !matchDialog.open) return
  listScroll=missingRows.scrollTop
  selectedPosition=position
  matchDialog.setAttribute('aria-labelledby','search-heading')
  matchList.hidden=true
  matchSearch.hidden=false
  $('#match-original').textContent=[original.title,original.artist].filter(Boolean).join(' • ')
  matchQuery.value=[original.title,original.artist].filter(Boolean).join(' ').slice(0,160)
  let request, debounce
  function cancel() {
    clearTimeout(debounce)
    request?.abort()
  }
  cancelSearch=cancel
  function search(wait=0) {
    cancel()
    matchResults.replaceChildren()
    const term=matchQuery.value.trim()
    if(term.length<2) {
      matchStatus.textContent='Enter at least two characters.'
      return
    }
    matchStatus.textContent='Searching…'
    request=new AbortController()
    const {signal}=request
    debounce=setTimeout(async()=>{
      try {
        const data=await api('catalog/search?q='+encodeURIComponent(term), null, signal)
        if(signal.aborted) return
        const songs=data.tracks.filter(t=>t.id)
        matchStatus.textContent=songs.length?'Choose a recording':'No results. Try a different title or artist.'
        matchResults.innerHTML=songs.map((t,i)=>matchRow(t,i,true)).join('')
        matchResults.scrollTop=0
        matchResults.onclick=e=>{
          const button=e.target.closest('[data-choice]')
          if(!button || !matchDialog.open || signal.aborted) return
          const choice=songs[Number(button.dataset.choice)]
          let saved
          try {
            // Use the original index even when multiple placeholders have the same title.
            const next=read('playlists')
            saved=next.find(p=>p.id===list.id)
            if(!saved || JSON.stringify(saved.tracks[position])!==JSON.stringify(original)) {
              matchStatus.textContent='Playlist changed. Reload the page to see the latest version.'
              return
            }
            saved.tracks[position]=choice
            save('playlists',next)
            library.splice(0,library.length,...next)
          } catch {
            matchStatus.textContent='Couldn’t save the match. Check browser storage and try again.'
            return
          }
          const scrollTop=$('main').scrollTop
          content.innerHTML=playlistPage(saved)
          refresh()
          $('main').scrollTop=scrollTop
          showMissing(saved,true)
          if(!matchDialog.open) notify('Matched '+choice.title)
        }
      } catch {
        if(signal.aborted) return
        matchStatus.innerHTML='Search unavailable. <button class="pill outline">Retry</button>'
        matchStatus.querySelector('button').onclick=()=>search()
      }
    },wait)
  }
  matchQuery.oninput=()=>search(300)
  matchQuery.onkeydown=e=>{
    if(e.isComposing) return
    if(e.key==='Enter') search()
    if(e.key==='Escape') {
      e.preventDefault()
      backToMissing()
    }
  }
  matchQuery.focus({preventScroll:true})
  search()
}

const dialog=$('#import-dialog'), form=$('#import'), status=$('#status'), progress=$('progress')
const importBar=$('#import-progress'), stopImport=$('#stop-import'), openImport=$('#open-import')
const importButtons=document.querySelectorAll('.import')
let importing
importButtons.forEach(button=>button.onclick=()=>{
  if(importing) return
  dialog.showModal()
  $('#link').focus()
})
$('#import-dialog .close').onclick=()=>dialog.close()
stopImport.onclick=()=>{
  importing?.abort()
  importBar.hidden=true
}
openImport.onclick=()=>{ importBar.hidden=true }

form.onsubmit=async e=>{
  e.preventDefault()
  if(importing) return
  importing=new AbortController()
  const {signal}=importing
  dialog.close()
  importButtons.forEach(button=>button.disabled=true)
  importBar.hidden=false
  openImport.hidden=true
  stopImport.textContent='Cancel'
  status.textContent='Reading playlist…'
  progress.hidden=false
  progress.removeAttribute('value')
  try {
    // Public links omit offset so the website never needs the personal bridge account.
    const list=await api('imports/spotify',{link:$('#link').value.trim()},signal)
    if(list.total_items==null || list.visible_items!==list.total_items)
      throw Error('Could not read the full playlist. No changes saved. Please retry shortly.')
    if(!list.tracks.length) throw Error('No songs found in this playlist.')
    const tracks=[]
    progress.max=list.tracks.length
    for(let i=0;i<list.tracks.length;i+=4) {
      progress.value=i
      status.textContent=`Matching songs… ${i} of ${list.tracks.length}`
      const batch=await Promise.all(list.tracks.slice(i,i+4).map(async song=>{
        const match=await api('catalog/match',song,signal)
        return match.track || song
      }))
      tracks.push(...batch)
    }
    signal.throwIfAborted()
    const id=list.playlist_id
    const next=[{id,name:list.name,tracks},...library.filter(p=>p.id!==id)]
    save('playlists',next)
    library.splice(0,library.length,...next)
    form.reset()
    refresh()
    if(page()==='list/'+id) render()
    openImport.href='#list/'+id
    openImport.hidden=false
    const missing=tracks.filter(t=>!t.id).length
    const skipped=list.total_items-tracks.length
    status.textContent=[list.name, `Matched ${tracks.length-missing} of ${list.total_items}`,
      missing && `Needs a match (${missing})`, skipped && `${skipped} skipped`].filter(Boolean).join(' • ')
  } catch(error) {
    if(!signal.aborted) status.textContent=error.name==='QuotaExceededError'?'Browser storage is full. Remove a playlist and retry.':error.message
  } finally {
    progress.hidden=true
    stopImport.textContent='Dismiss'
    importButtons.forEach(button=>button.disabled=false)
    importing=null
  }
}

let lines=[], highlighted=-1
function syncLines() {
  if(!lyricsDialog.open || lines[0]?.at==null) return
  const next=lines.findLastIndex(line=>line.at<=audio.currentTime)
  if(highlighted===next) return
  $('#lines .active')?.classList.remove('active')
  highlighted=next
  if(next<0) return
  const element=$('#lines').children[next]
  element.classList.add('active')
  element.scrollIntoView({block:'center',behavior:reducedMotion.matches?'instant':'smooth'})
}

async function showLyrics() {
  const song=current()
  if(!song) return lyricsDialog.close()
  if(!lyricsDialog.open) lyricsDialog.showModal()
  $('#lyric-track').textContent=song.title+' · '+song.artist
  const target=$('#lines')
  target.replaceChildren()
  highlighted=-1
  lines=[]
  try {
    const saved=await lyricsFor(song.id)
    if(current()?.id!==song.id || !lyricsDialog.open) return
    lines=saved || []
    target.innerHTML=lines.map(line=>line.at!=null?
      `<button data-time="${line.at}">${esc(line.words)}</button>`:`<p>${esc(line.words)}</p>`).join('') ||
      '<p>Choose your own .lrc file for synchronized lyrics or .txt for plain text. Lyrics stay in this browser.</p>'
    syncLines()
  } catch { target.textContent='Browser storage is unavailable.' }
}

$('#lines').onclick=e=>{
  if(e.target.dataset.time!=null && Number.isFinite(audio.duration)) audio.currentTime=Number(e.target.dataset.time)
}
$('#lyrics').onclick=showLyrics
$('#lyrics-dialog .close').onclick=()=>lyricsDialog.close()
$('#load-lyrics').onclick=()=>$('#lyric-file').click()
$('#lyric-file').onchange=async e=>{
  const song=current(),file=e.target.files[0]
  if(!file || !song) return
  e.target.value=''
  try {
    if(file.size>512*1024) throw Error('Choose a file under 512 KB.')
    const parsed=parseLyrics(await file.text())
    if(!parsed.length) throw Error('The file contains no lyrics.')
    await saveLyrics(song.id,parsed)
    if(lyricsDialog.open) showLyrics()
  } catch(error) { $('#lines').textContent=error.message }
}

now()
render()
