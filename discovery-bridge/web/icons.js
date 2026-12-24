const icons = {
  more:'M4 12h.01M12 12h.01M20 12h.01',
  add:'M3 6h13M3 12h8M3 18h8M18 11v10m-5-5h10',
  device:'M6 2h12v20H6ZM11 18h2',
  album:'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0ZM14 12a2 2 0 1 1-4 0 2 2 0 0 1 4 0Z',
  artist:'M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0ZM4 21a8 7 0 1 1 16 0',
  check:'m4 12 5 5 11-11',
  grid:'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
  list:'M3 5h1m4 0h13M3 12h1m4 0h13M3 19h1m4 0h13',
  edit:'m4 16 12-12 4 4-12 12-5 1Zm9-9 4 4',
  trash:'M3 6h18m-16 0 1 15h12l1-15M9 6V3h6v3M10 10v7m4-7v7',
  up:'m5 15 7-7 7 7',down:'m5 9 7 7 7-7',
  expand:'M4 10V4h6m4 0h6v6M4 14v6h6m4 0h6v-6',
  lyrics:'M10 4a5 5 0 1 1 10 6l-3 3-6-6Zm0 4L3 19l2 2 11-8',
  settings:'M3 7h4m4 0h10M3 17h10m4 0h4M7 4h4v6H7zM13 14h4v6h-4z',
  home: 'M3 10 12 3l9 7v11h-6v-7H9v7H3Z',
  library:'M4 3v18M9 3v18m5-17 6 16',
  search:'M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Zm-2 6 6 6',
  back:'m15 5-7 7 7 7', forward:'m9 5 7 7-7 7',
  plus:'M12 4v16M4 12h16', close:'M5 5l14 14M19 5 5 19',
  import:'M12 2v13m-5-5 5 5 5-5M4 15v5h16v-5',
  play:'M6 3l14 9-14 9Z', pause:'M6 4h4v16H6zM14 4h4v16h-4z',
  next:'M4 5l12 7-12 7ZM18 5h2v14h-2Z',prev:'M20 5 8 12l12 7ZM4 5h2v14H4Z',
  shuffle:'M3 6h3c5 0 7 12 12 12h3m-3-3 3 3-3 3M3 18h3c2 0 3-2 4-3m4-6c1-2 2-3 4-3h3m-3-3 3 3-3 3',
  repeat:'M3 11V9a4 4 0 0 1 4-4h13m-3-3 3 3-3 3m4 5v2a4 4 0 0 1-4 4H4m3 3-3-3 3-3',
  queue:'M3 5h18M3 12h9M3 19h9m4-10 6 6-6 6Z',
  volume:'M3 9h4l5-5v16l-5-5H3ZM16 8q4 4 0 8m3-11q6 7 0 14',
  muted:'M3 9h4l5-5v16l-5-5H3Zm13 0 6 6m0-6-6 6',
  heart:'M12 21 3 12C-3 4 7-1 12 6c5-7 15-2 9 6Z',
  recent:'M3 12a9 9 0 1 0 9-9Q6 3 3 8m0-5v5h5m4-1v5l3 2',
  note:'M9 17V5l11-2v12M9 17a3.5 3 0 1 1-7 0 3.5 3 0 1 1 7 0Zm11-2a3.5 3 0 1 1-7 0 3.5 3 0 1 1 7 0Z',
  wave:'M2 10v4m5-8v12m5-16v20m5-15v10m5-7v4'
}
export function icon(name) {
  const solid = ['play','pause','next','prev'].includes(name)
  return `<svg viewBox="0 0 24 24" aria-hidden="true" fill="${solid?'currentColor':'none'}" stroke="currentColor" stroke-width="${solid?1:name==='more'?3.5:2}" stroke-linecap="round" stroke-linejoin="round"><path d="${icons[name]}"/></svg>`
}
document.querySelectorAll('[data-icon]').forEach(el => el.innerHTML=icon(el.dataset.icon))
