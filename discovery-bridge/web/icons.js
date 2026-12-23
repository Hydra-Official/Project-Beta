const icons = {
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
  return `<svg viewBox="0 0 24 24" aria-hidden="true" fill="${solid?'currentColor':'none'}" stroke="currentColor" stroke-width="${solid?1:2}" stroke-linecap="round" stroke-linejoin="round"><path d="${icons[name]}"/></svg>`
}
document.querySelectorAll('[data-icon]').forEach(el => el.innerHTML=icon(el.dataset.icon))
