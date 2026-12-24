import {icon} from './icons.js'

export const esc = value => String(value ?? '').replaceAll('&','&amp;').replaceAll('<','&lt;')
  .replaceAll('>','&gt;').replaceAll('"','&quot;')
export const countSongs = n => n+' '+(n===1?'song':'songs')
export const clock = sec => Number.isFinite(sec) ? Math.floor(sec/60)+':'+String(Math.floor(sec%60)).padStart(2,'0') : '–:––'
export function cover(item, type='') {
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

export function likeButton(track) {
  return track?.id ? `<button class="icon" data-like="${esc(track.id)}" aria-label="Like ${esc(track.title)}">${icon('heart')}</button>` : ''
}

export const genres = ['Electronic','Hip-Hop/Rap','Pop','Rock','Alternative','Lo-Fi','Jazz','Indie','Bollywood','Tamil','Chill','Focus']
export const more = (i,track) => `<button class="icon" data-more="${i}" aria-label="Options for ${esc(track.title)}" title="Song options">${icon('more')}</button>`
const action = (name,title,attr) => `<button class="icon" aria-label="${title}" title="${title}" ${attr}>${icon(name)}</button>`
const localButton = `<button class="pill outline" data-files>${icon('plus')} Add files</button>`

function rows(tracks, offset=0, queueIndex=null) {
  return tracks.map((t,n)=>{
    const i=n+offset
    let tools=''
    if(queueIndex!==null && i>queueIndex) {
      tools=`<div class="queue-tools">
        ${action('up','Move up',`data-up="${i}" ${i===queueIndex+1?'disabled':''}`)}
        ${action('down','Move down',`data-down="${i}" ${n===tracks.length-1?'disabled':''}`)}
        ${action('close','Remove from queue',`data-drop="${i}"`)}
      </div>`
    }
    return `<div class="row">
      <button class="item" data-play="${i}" data-track="${esc(t.id)}">
      <span class="number">${i+1}</span>${cover(t)}
      <span><b>${esc(t.title)}</b><small>${esc(t.artist)}</small></span>
      <span class="album">${esc(t.album)}</span><time>${t.duration_seconds?clock(t.duration_seconds):''}</time></button>
      ${tools || likeButton(t)}${more(i,t)}</div>`
  }).join('')
}

function shelf(title, items, kind) {
  if (!items?.length) return ''
  const cards = items.map((t,i)=>{
    const name = t.name || t.title
    const subtitle = t.artist || (kind==='artists'?'Artist':t.is_album?'Album':'Playlist')
    const contents = `${cover(t)}<b>${esc(name)}</b><small>${esc(subtitle)}</small>`
    if (kind==='songs') return `<div class="song-card">
      <button class="card" data-play="${i}" data-track="${esc(t.id)}">${contents}</button>${more(i,t)}</div>`
    return `<a class="card ${kind}" href="#${kind}/${encodeURIComponent(t.id)}">${contents}</a>`
  }).join('')
  return `<section class="shelf"><div class="heading"><h2>${esc(title)}</h2>
    ${action('back','Scroll left','data-step="-1"')}${action('forward','Scroll right','data-step="1"')}</div>
    <div class="cards">${cards}</div></section>`
}

export function trackList(name, tracks, {extra='', missing=0, description='', image, type='Playlist'}={}) {
  const body=rows(tracks) || (missing ? '<p>No playable songs yet. Tap the match count to find them.</p>'
    : '<p>Nothing here yet. <a href="#search">Find music</a></p>')
  const indicator=missing ? `<button id="show-missing" aria-haspopup="dialog" aria-controls="match-dialog">
    ${missing} ${missing===1?'needs':'need'} a match ${icon('forward')}</button>` : ''
  const duration=tracks.reduce((sum,t)=>sum+(t.duration_seconds || 0),0)
  const minutes=duration && tracks.every(t=>t.duration_seconds) ? ' · '+Math.ceil(duration/60)+' min' : ''
  return `<div class="record ${type==='Artist'?'artists':''}">${image || cover(tracks[0])}
    <div><strong>${type}</strong><h1 tabindex="-1">${esc(name)}</h1>
    ${description?`<p>${esc(description)}</p>`:''}
    <span class="playlist-count">${countSongs(tracks.length)}${minutes}${indicator}</span></div></div>
    <div class="actions">
    ${tracks.length?`<button class="green pill" data-play="0">${icon('play')} Play</button>
      ${action('shuffle','Shuffle play','data-mix')}${action('queue','Add all to queue','data-append')}`:''}
    ${extra}</div>
    ${tracks.length>5?'<input class="field" id="filter-songs" type="search" placeholder="Find a song" aria-label="Filter songs"><p id="no-songs" hidden>No songs match this filter.</p>':''}
    ${body}`
}

export function collectionPage(data,saved) {
  const item=data.artist || data.collection
  const label=data.artist?(saved?'Following':'Follow'):(saved?'Saved':'Save to library')
  return trackList(item.name || item.title,data.tracks,{
    description:item.artist || item.description, image:cover(item),
    type:data.artist?'Artist':item.is_album?'Album':'Playlist',
    extra:`<button class="pill outline" id="bookmark" aria-pressed="${saved}">${icon(saved?'check':'plus')}${label}</button>`
  })+shelf('Releases',data.collections,'collections')
}

export function queuePage(queue,index) {
  const history=queue.slice(0,index), upcoming=queue.slice(index+1)
  return `<h1>Play queue</h1>${!queue.length?'<p>Your queue is empty. <a href="#search">Find songs to add</a></p>':`
    <h2>Now playing</h2>${rows([queue[index]],index,index)}
    <div class="heading"><h2>Up next</h2>
    ${upcoming.length?'<button class="pill" id="clear-queue">Clear upcoming</button>':''}</div>
    ${rows(upcoming,index+1,index) || '<p>Add more songs using the song menu. <a href="#search">Browse music</a></p>'}
    ${history.length?`<details><summary>Previously played (${index})</summary>${rows(history)}</details>`:''}`}`
}

function filters(group,options,selected) {
  return `<div class="chips" role="group" aria-label="${group} filters">${options.map(name=>
    `<button data-${group}="${name}" aria-pressed="${name===selected}">${name}</button>`).join('')}</div>`
}

export function browse(searches) {
  return `${searches.length?`<div class="heading"><h2>Recent searches</h2>
    <button id="clear-searches">Clear all</button></div>
    <div class="search-history">${searches.map((q,i)=>`<div>
      <a class="item" href="#search/${encodeURIComponent(q)}">${icon('recent')}<b>${esc(q)}</b></a>
      ${action('close','Remove search',`data-forget="${i}"`)}</div>`).join('')}</div>`:''}
    <h2>Browse all</h2><div class="genres">${genres.map((genre,i)=>
      `<a href="#home/${encodeURIComponent(genre)}" style="--tone:${[152,14,335,262,214,282,37,350,172,218,260,8][i]}">${genre}<i></i></a>`).join('')}</div>`
}

export function searchPage(data,local,filter) {
  const show=group=>filter==='All' || filter===group
  const tracks=show('Songs')?data.tracks:[]
  const device=show('On device')?local:[]
  const albums=(data.collections || []).filter(t=>show(t.is_album?'Albums':'Playlists'))
  const body=(tracks.length?'<h2>Songs</h2>'+rows(tracks):'')+
    (device.length?'<h2>On this device</h2>'+rows(device,tracks.length):'')+
    shelf(filter==='All'?'Albums & playlists':filter,albums,'collections')+
    (show('Artists')?shelf('Artists',data.artists,'artists'):'')
  const error=data.pending && filter!=='On device'?'<p role="status">Searching the catalog…</p>':
    data.error && filter!=='On device'?`<p>${esc(data.error)} <button class="pill" id="retry">Retry</button></p>`:''
  const empty=filter==='On device'?`<p>No matching device songs.</p>${localButton}`:'<h2>No results found</h2><p>Try a different song or artist.</p>'
  return {
    tracks:[...tracks,...device],
    html:filters('result',['All','Songs','On device','Albums','Playlists','Artists'],filter)+error+(body || (error?'':empty))
  }
}

export function libraryItems(library,likes,recent,local,bookmarks) {
  return [
    {path:'likes',name:'Liked Songs',image:cover(null,'heart'),size:likes.length},
    {path:'recent',name:'Recently played',image:cover(null,'recent'),size:recent.length},
    {path:'device',name:'On this device',image:cover(null,'device'),size:local.length},
    ...library.map(p=>({path:'list/'+p.id,name:p.name,image:cover(p.tracks.find(t=>t.id)),size:p.tracks.length,kind:'Playlists'})),
    ...bookmarks.map(b=>({path:b.path,name:b.name || b.title,image:cover(b),kind:b.name?'Artists':b.is_album?'Albums':'Playlists',
      subtitle:b.name?'Artist':b.artist || (b.is_album?'Album':'Playlist')}))
  ]
}

export function links(items) {
  return items.map(t=>`<a href="#${esc(t.path)}" class="item ${t.kind==='Artists'?'artists':''}">${t.image}
    <span><b>${esc(t.name)}</b><small>${esc(t.subtitle || countSongs(t.size))}</small></span></a>`).join('')
}

export function libraryPage(filter,grid,sort) {
  return `<div class="library-heading"><h1>Your Library</h1>
    <div><button class="green pill" data-create>${icon('plus')}New playlist</button>
    <button class="pill" data-import>${icon('import')}Import playlist</button>${localButton}
    <a class="pill outline" href="#server">Private library</a></div></div>
    ${filters('library',['All','Playlists','Albums','Artists'],filter)}
    <div class="library-tools"><input type="search" class="field" id="filter-library" placeholder="Search your library" aria-label="Search your library">
    <select aria-label="Sort library" id="sort"><option value="recent">Recent</option>
      <option value="name" ${sort==='name'?'selected':''}>Name A–Z</option>
      <option value="size" ${sort==='size'?'selected':''}>Most songs</option></select>
    ${action(grid?'list':'grid',grid?'List view':'Grid view','id="layout"')}</div>
    <div class="links ${grid?'tiles':''}"></div>`
}

function hero(tracks,genre) {
  // A continuous ribbon of sine waves, drawn at the viewport's native resolution.
  const paths = Array.from({length:76},(_,i)=>{
    const t=i/75
    return `<path d="M 0 220 C 190 205 330 ${110+235*t} 500 ${175-55*t} S 690 ${228+70*t} 840 ${152-62*t} S 1000 ${180+200*t} 1160 110" stroke="hsl(${145+24*t} 90% ${48+t*28}%)"/>`
  }).join('')
  const subtitle = [...new Set(tracks.map(t=>(t.artist || '').split(',')[0]))].slice(0,3).join(', ')
  return `<section class="hero">
    <svg viewBox="0 0 1100 300" preserveAspectRatio="none" aria-hidden="true" fill="none" stroke-width="1.1">${paths}</svg>
    <div><strong>${icon('wave')} BETA MIX</strong><h1>${genre?esc(genre)+' Mix':'Daily Mix'}</h1>
    <p>${esc(subtitle)} and more</p>
    <button class="green pill" data-play="0">${icon('play')} Play mix</button>
    <a class="pill outline" href="#mix/${encodeURIComponent(genre)}">View songs</a></div></section>`
}

export function homePage(data,genre,items) {
  const {tracks,playlists,albums}=data
  const chips=['All',...genres].map(name=>
    `<a href="#home${name==='All'?'':'/'+encodeURIComponent(name)}" ${name===(genre||'All')?'aria-current="page"':''}>${name}</a>`).join('')
  const empty=!tracks.length && !playlists?.length && !albums?.length
  return `<div class="chips genres-nav">${chips}</div>
    ${tracks.length?hero(tracks,genre):''}
    <div class="shortcuts">${links(items.slice(0,6))}</div>
    ${empty?`<p>${esc(data.error || 'No music found in this category.')} <button class="pill" id="retry">Try again</button></p>`:''}
    ${shelf(genre?'Trending in '+genre:'Trending now',tracks,'songs')}
    ${shelf('Popular playlists',playlists,'collections')}${shelf('Albums',albums,'collections')}`
}

export function settingsPage(historyEnabled) {
  return `<h1>Settings</h1>
    <section class="preferences">
      <h2>Library</h2>
      <p>Songs, playlists and listening history are stored in this browser. Your Android library is separate.</p>
      <label><input id="history-enabled" type="checkbox" ${historyEnabled?'checked':''}> Remember recently played songs</label>
      <div><button class="pill" id="clear-recent">Clear listening history</button>
        <button class="pill" id="clear-searches">Clear recent searches</button></div>
      <h2>Keyboard shortcuts</h2>
      ${[['Play or pause','Space'],['Search','/'],['Next or previous song','Shift + → / ←'],['Mute','M'],['Expand player','F'],['Close player or dialog','Esc']].map(([label,key])=>`<div>${label}<kbd>${key}</kbd></div>`).join('')}
      <h2>Touch controls</h2>
      <p>Swipe a search result left to save or right to queue. Swipe up on the player to expand it, down to minimize, or sideways to change songs.</p>
      <a class="pill outline" href="#queue">${icon('queue')}Open queue</a>
    </section>`
}

export function devicePage(tracks) {
  return trackList('On this device',tracks,{
    type:'Local files',image:cover(null,'device'),extra:localButton,
    description:'Choose audio files to keep in this browser. Files stay on this device.'
  })
}
