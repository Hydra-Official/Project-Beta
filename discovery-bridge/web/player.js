import {icon} from './icons.js'

const $ = selector => document.querySelector(selector)
const content = $('#content'), audio = $('#audio'), query = $('#query')
const esc = value => String(value ?? '').replaceAll('&','&amp;').replaceAll('<','&lt;')
  .replaceAll('>','&gt;').replaceAll('"','&quot;')
const countSongs = n => n+' '+(n===1?'song':'songs')
const clock = sec => Number.isFinite(sec) ? Math.floor(sec/60)+':'+String(Math.floor(sec%60)).padStart(2,'0') : '–:––'
const read = key => JSON.parse(localStorage.getItem('pulse.'+key) || '[]')
const save = (key, data) => localStorage.setItem('pulse.'+key, JSON.stringify(data))
const library = read('playlists')
let likes = read('likes'), recent = read('recent'), searches = read('searches')
let displayed = [], queue = [], index = 0, view, timer
const current = () => queue[index]
const page = () => location.hash.slice(1) || 'home'

function notify(message) {
  $('#message').textContent = message
  clearTimeout(timer)
  timer = setTimeout(() => $('#message').textContent='', 5000)
}

async function api(path, body, signal) {
  const options = body ? {method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)} : {}
  const res = await fetch('/v1/'+path, {...options,signal})
  const data = await res.json()
  if (!res.ok) throw Error(typeof data.detail === 'string' ? data.detail : 'Could not load music. Please try again.')
  return data
}

function cover(item, type='') {
  const src = item?.artwork_url?.replace(/=w\d+-h\d+/, '=w544-h544')
  const img = src?.startsWith('https://') ? `<img src="${esc(src)}" data-original="${esc(item.artwork_url)}" alt="" loading="lazy">` : ''
  const seed = [...(item?.id || item?.title || '')].reduce((n,c)=>(n*31+c.codePointAt(0))%359,0)
  const fallback = item ? `style="--h:${seed};--x:${20+seed%60}%;--y:${15+seed%70}%"` : ''
  return `<span class="cover ${type}" ${fallback}>${icon(type || 'note')}${img}</span>`
}
document.addEventListener('load', e => {
  if(e.target.matches?.('.cover img')) e.target.classList.add('loaded')
},true)
document.addEventListener('error', e => {
  const image=e.target
  if(!image.matches?.('.cover img')) return
  const original=image.dataset.original
  if(original && image.src!==original) image.src=original
  else image.remove()
},true)

function libraryLinks() {
  const link = (path, image, title, count) => `<a href="#${path}" class="item">${image}<span><b>${esc(title)}</b><small>${countSongs(count)}</small></span></a>`
  return link('likes',cover(null,'heart'),'Liked Songs',likes.length) +
    link('recent',cover(null,'recent'),'Recently played',recent.length) +
    library.map(p=>link('list/'+p.id, cover(p.tracks.find(t=>t.id)),p.name,p.tracks.length)).join('')
}

function refresh() {
  $('#saved').innerHTML=libraryLinks()
  document.querySelectorAll('a[href^="#"]').forEach(a => a.classList.toggle('active',
    a.hash==='#'+page() || (a.hash==='#search' && page().startsWith('search/'))))
  document.querySelectorAll('[data-like]').forEach(el=>el.setAttribute('aria-pressed',likes.some(t=>t.id===el.dataset.like)))
  document.querySelectorAll('[data-track]').forEach(el=>el.classList.toggle('playing',
    el.dataset.track===current()?.id && (page()!=='queue' || +el.dataset.play===index)))
}

function likeButton(track) {
  return track?.id ? `<button class="icon" data-like="${esc(track.id)}" aria-label="Like ${esc(track.title)}">${icon('heart')}</button>` : ''
}

function now() {
  const t = current()
  const tag=compact.matches?'button':'div'
  $('#now').innerHTML = t ? `<${tag} class="item">${cover(t)}<span><b>${esc(t.title)}</b><small>${esc(t.artist)}</small></span></${tag}>${likeButton(t)}` : ''
  if(t) $('#now .item').inert=player.open
  $('#duration').textContent = clock(t?.duration_seconds)
  refresh()
}

function rows(tracks) {
  return tracks.map((t,i)=>`<div class="row">
    <button class="item" data-play="${i}" data-track="${esc(t.id)}" ${t.id?'':'disabled'}>
    <span class="number">${i+1}</span>${cover(t)}
    <span><b>${esc(t.title)}</b><small>${esc(t.artist)}</small></span>
    <span class="album">${esc(t.album)}</span><time>${t.id?clock(t.duration_seconds):'Unavailable'}</time></button>
    ${likeButton(t)}</div>`).join('')
}

function shelf(title, items, kind) {
  if (!items?.length) return ''
  const cards = items.map((t,i)=>{
    const name = t.name || t.title
    const subtitle = t.artist || t.description || (kind==='artists'?'Artist':'Playlist')
    const tag = kind==='songs' ? 'button' : 'a'
    const action = tag==='button' ? `data-play="${i}" data-track="${esc(t.id)}"` : `href="#${kind}/${encodeURIComponent(t.id)}"`
    return `<${tag} ${action} class="card ${kind}">${cover(t)}<b>${esc(name)}</b><small>${esc(subtitle)}</small></${tag}>`
  }).join('')
  return `<section class="shelf"><div class="heading"><h2>${title}</h2>
    <button class="icon" data-step="-1" aria-label="Scroll left">${icon('back')}</button>
    <button class="icon" data-step="1" aria-label="Scroll right">${icon('forward')}</button></div>
    <div class="cards">${cards}</div></section>`
}

function hero(tracks) {
  // A continuous ribbon of sine waves, drawn at the viewport's native resolution.
  const paths = Array.from({length:76},(_,i)=>{
    const t=i/75
    return `<path d="M 0 220 C 190 205 330 ${110+235*t} 500 ${175-55*t} S 690 ${228+70*t} 840 ${152-62*t} S 1000 ${180+200*t} 1160 110" stroke="hsl(${145+24*t} 90% ${48+t*28}%)"/>`
  }).join('')
  const subtitle = [...new Set(tracks.map(t=>t.artist.split(',')[0]))].slice(0,3).join(', ')
  return `<section class="hero">
    <svg viewBox="0 0 1100 300" preserveAspectRatio="none" aria-hidden="true" fill="none" stroke-width="1.1">${paths}</svg>
    <div><strong>${icon('wave')} BETA MIX</strong><h1>Daily Mix</h1>
    <p>${esc(subtitle)} and more</p>
    <button class="green pill" data-play="0">${icon('play')} Play mix</button>
    <a class="pill outline" href="#mix">View songs</a></div></section>`
}

function trackList(name, tracks, extra='', missing=0) {
  displayed=tracks
  const start=tracks.findIndex(t=>t.id)
  const body=rows(tracks) || (missing ? '<p>No playable songs yet. Tap the match count to find them.</p>'
    : '<p>Nothing here yet. <a href="#search">Find music</a></p>')
  const indicator=missing ? `<button id="show-missing" aria-haspopup="dialog" aria-controls="match-dialog">
    ${missing} ${missing===1?'needs':'need'} a match ${icon('forward')}</button>` : ''
  return `<h1 tabindex="-1">${esc(name)}</h1><div class="actions">
    ${start<0?'':`<button class="green pill" data-play="${start}">${icon('play')} Play</button>`}
    <span class="playlist-count">${countSongs(tracks.length)}${indicator}</span>${extra}</div>`+body
}

function playlistPage(list) {
  const songs=list.tracks.filter(t=>t.id)
  return trackList(list.name,songs,'<button class="pill outline" id="remove">Remove playlist</button>',
    list.tracks.length-songs.length)
}

async function render() {
  if(matchDialog.open) matchDialog.close()
  view?.abort()
  view = new AbortController()
  const signal=view.signal
  const get=path=>api('catalog/'+path,null,signal)
  const [route,id]=page().split('/')
  displayed=[]
  $('main').scrollTop=0
  query.value=''
  content.innerHTML='<div class="loading" role="status">Loading music…</div>'
  refresh()
  try {
    let html
    if(route==='search') {
      query.value=decodeURIComponent(id || '')
      if(!id) {
        query.focus()
        html='<h2>Recent searches</h2>'+(searches.map(q=>`<a class="item" href="#search/${encodeURIComponent(q)}">${icon('recent')}${esc(q)}</a>`).join('') || '<p>Search for a song, album or artist.</p>')
      } else {
        const data=await get('search?q='+encodeURIComponent(query.value))
        displayed=data.tracks
        html=(displayed.length?'<h2>Songs</h2>'+rows(displayed):'')+
          shelf('Albums & playlists',data.collections,'collections')+shelf('Artists',data.artists,'artists')
        if(!html) html='<h2>No results found</h2><p>Try a different song or artist.</p>'
      }
    } else if(route==='library') {
      html='<h1>Your Library</h1><div class="links">'+libraryLinks()+'</div>'
    } else if(route==='list') {
      const list=library.find(p=>p.id===id)
      if(!list) throw Error('Playlist not found in this browser.')
      html=playlistPage(list)
    } else if(['likes','recent','queue'].includes(route)) {
      html=trackList(...({likes:['Liked Songs',likes],recent:['Recently played',recent],queue:['Play queue',queue]})[route])
    } else if(['collections','artists'].includes(route)) {
      const data=await get(route+'/'+encodeURIComponent(id))
      html=trackList(data.artist?.name || data.collection.title,data.tracks)+shelf('Releases',data.collections,'collections')
    } else {
      const data=await get('home')
      displayed=data.tracks
      html=route==='mix'? trackList('Daily Mix',displayed) :
        (displayed.length?hero(displayed):'')+shelf('Trending now',displayed,'songs')+
        shelf('Popular playlists',data.playlists,'collections')+shelf('Albums',data.albums,'collections')
      if(!html) throw Error('The catalog is empty. Please try again.')
      if(!current() && displayed.length) { queue=displayed; now() }
    }
    content.innerHTML=html
    animatePage()
    refresh()
  } catch(error) {
    if(!signal.aborted) content.innerHTML=`<p>${esc(error.message)}</p><button class="pill" id="retry">Try again</button>`
  }
}

$('#search').onsubmit=e=>{
  e.preventDefault()
  const q=query.value.trim()
  if(q.length<2) return notify('Enter at least two characters.')
  searches=[q,...searches.filter(s=>s!==q)].slice(0,12)
  save('searches',searches)
  location.hash='search/'+encodeURIComponent(q)
}
$('#back').onclick=()=>history.back()
$('#forward').onclick=()=>history.forward()
window.addEventListener('hashchange',render)

document.addEventListener('click',e=>{
  const btn=e.target.closest('button')
  if(!btn) return
  if(btn.id==='show-missing') {
    const list=library.find(p=>'list/'+p.id===page())
    if(list) showMissing(list)
  } else if(btn.dataset.missing!=null) {
    const list=library.find(p=>'list/'+p.id===page())
    if(list) openMatch(list, Number(btn.dataset.missing))
  } else if(btn.dataset.step) {
    const cards=btn.closest('section').querySelector('.cards')
    cards.scrollBy({left:Number(btn.dataset.step)*cards.clientWidth,behavior:'smooth'})
  } else if(btn.dataset.play!=null) {
    queue=displayed
    play(Number(btn.dataset.play))
  } else if(btn.dataset.like) {
    const id=btn.dataset.like
    const track=[...displayed,current()].find(t=>t?.id===id)
    likes=likes.some(t=>t.id===id)?likes.filter(t=>t.id!==id):[track,...likes]
    save('likes',likes)
    if(['likes','library'].includes(page())) render()
    else refresh()
  } else if(btn.id==='retry') render()
  else if(btn.id==='remove' && confirm('Remove this playlist from this browser?')) {
    const i=library.findIndex(p=>'list/'+p.id===page())
    if(i>=0) library.splice(i,1)
    save('playlists',library)
    location.hash='library'
  }
})

async function play(i) {
  index=i
  now()
  const src='/v1/catalog/tracks/'+encodeURIComponent(current().id)+'/stream'
  if(audio.getAttribute('src')!==src) audio.src=src
  try { await audio.play() }
  catch(e) { if(e.name!=='AbortError') notify('Unable to play this song. Try another track.') }
}

function move(direction,auto=false) {
  const ids=queue.flatMap((song,i)=>song.id?[i]:[])
  if(!ids.length) return
  const next=ids.indexOf(index)+direction
  if($('#shuffle').ariaPressed==='true' && ids.length>1) {
    const choices=ids.filter(i=>i!==index)
    play(choices[Math.floor(Math.random()*choices.length)])
  } else if(!auto || next<ids.length) play(ids[(next+ids.length)%ids.length])
}

$('#toggle').onclick=()=>current()?audio.paused?play(index):audio.pause():location.hash='home'
$('#next').onclick=()=>move(1)
$('#prev').onclick=()=>audio.currentTime>4?audio.currentTime=0:move(-1)
$('#shuffle').onclick=e=>e.currentTarget.ariaPressed=String(e.currentTarget.ariaPressed!=='true')
$('#repeat').onclick=e=>{audio.loop=!audio.loop;e.currentTarget.ariaPressed=String(audio.loop)}
audio.onended=()=>move(1,true)
audio.onplaying=()=>{
  const t=current()
  recent=[t,...recent.filter(r=>r.id!==t.id)].slice(0,50)
  save('recent',recent)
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
  $('#elapsed').textContent=clock(audio.currentTime)
  $('#duration').textContent=clock(audio.duration || current()?.duration_seconds)
  $('#seek').value=audio.currentTime/audio.duration*100 || 0
  fill($('#seek'))
}
$('#seek').oninput=e=>{if(Number.isFinite(audio.duration)) audio.currentTime=audio.duration*e.target.value/100}
$('#mute').onclick=()=>audio.muted=!audio.muted
$('#volume').oninput=e=>{audio.muted=false;audio.volume=Number(e.target.value)}
audio.onvolumechange=()=>{
  const silent=audio.muted || !audio.volume
  $('#volume').value=silent?0:audio.volume
  fill($('#volume'))
  $('#mute').innerHTML=icon(silent?'muted':'volume')
  $('#mute').ariaLabel=silent?'Unmute':'Mute'
}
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
  if(next>=0 && lastTab>=0 && next!==lastTab && compact.matches && !reducedMotion.matches) {
    content.animate([{transform:`translateX(${next>lastTab?42:-42}px)`,opacity:.45},
      {transform:'none',opacity:1}],{duration:230,easing:'ease-out'})
  }
  lastTab=next
}

function expandPlayer() {
  if(!current() || !compact.matches || player.open) return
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
compact.onchange=()=>{
  if(!compact.matches) minimizePlayer()
  now()
}
$('#now').addEventListener('click',e=>{
  if(e.target.closest('.item')) expandPlayer()
})
window.addEventListener('hashchange',minimizePlayer)

function bindSwipe(element, controls) {
  let start, axis, moving, ignoreClick=false
  function reset() {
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
    if(collapsing || !compact.matches || e.pointerType==='mouse' || e.target.closest('input,.cards,.transport,.progress,.extras,[data-like]')) return
    if(!controls && (tabIndex()<0 || e.clientX<22 || e.clientX>innerWidth-22)) return
    const miniItem=controls && !player.open && e.target.closest('#now .item')
    start={x:e.clientX,y:e.clientY,id:e.pointerId,miniItem}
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
    if(controls && !reducedMotion.matches) {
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
    reset()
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
let importing
document.querySelectorAll('.import').forEach(button=>button.onclick=()=>{
  status.textContent='Beta will match songs and save the playlist in this browser.'
  dialog.showModal()
  $('#link').focus()
})
$('#import-dialog .close').onclick=()=>dialog.close()
dialog.onclose=()=>importing?.abort()

form.onsubmit=async e=>{
  e.preventDefault()
  importing=new AbortController()
  const {signal}=importing
  const submit=form.querySelector('[type=submit]')
  submit.disabled=$('#link').disabled=true
  status.textContent='Reading the full playlist… Long playlists can take a couple of minutes.'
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
    dialog.close()
    if(page()==='list/'+id) render()
    else location.hash='list/'+id
    const missing=tracks.filter(t=>!t.id).length
    const skipped=list.total_items-tracks.length
    notify([`Matched ${tracks.length-missing} of ${list.total_items}`,
      missing && `Needs a match (${missing})`, skipped && `${skipped} skipped`].filter(Boolean).join(' • '))
  } catch(error) {
    if(!signal.aborted) status.textContent=error.name==='QuotaExceededError'?'Browser storage is full. Remove a playlist and retry.':error.message
  } finally {
    progress.hidden=true
    submit.disabled=$('#link').disabled=false
    importing=null
  }
}
render()
