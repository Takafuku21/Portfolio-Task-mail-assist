'use strict';
(() => {
  const sidebar=document.querySelector('.sidebar');
  const nav=document.getElementById('nav');
  if(!sidebar||!nav)return;
  const key=`taskmail-sidebar-compact-${document.body.dataset.userId||'anonymous'}`;
  const toggle=document.createElement('button');
  toggle.type='button';
  toggle.className='sidebar-toggle';
  toggle.setAttribute('aria-controls','nav');
  sidebar.querySelector('.brand')?.after(toggle);
  const language=()=>document.documentElement.lang==='en'?'en':'ja';
  const update=()=>{
    const compact=document.body.classList.contains('sidebar-compact');
    toggle.setAttribute('aria-expanded',String(!compact));
    toggle.setAttribute('aria-label',language()==='en'?(compact?'Expand sidebar':'Collapse sidebar'):(compact?'サイドバーを開く':'サイドバーを閉じる'));
    toggle.innerHTML=`<span aria-hidden="true">${compact?'›':'‹'}</span><span>${language()==='en'?'Collapse':'折りたたむ'}</span>`;
    nav.querySelectorAll('button[data-go]').forEach(button=>{
      const label=button.querySelector('.nav-label')?.textContent?.trim();
      if(label)button.setAttribute('aria-label',label);
    });
  };
  try{if(localStorage.getItem(key)==='true')document.body.classList.add('sidebar-compact')}catch{}
  toggle.addEventListener('click',()=>{
    document.body.classList.toggle('sidebar-compact');
    try{localStorage.setItem(key,String(document.body.classList.contains('sidebar-compact')))}catch{}
    update();
  });
  new MutationObserver(update).observe(nav,{childList:true});
  document.getElementById('uiLang')?.addEventListener('change',()=>setTimeout(update,0));
  update();
})();

(() => {
  const view=document.getElementById('view');
  if(!view)return;
  const key=`taskmail-table-compact-${document.body.dataset.userId||'anonymous'}`;
  try{if(localStorage.getItem(key)==='true')document.body.classList.add('task-compact')}catch{}
  const enhance=()=>{
    if(!view.querySelector('#search'))return;
    const existing=view.querySelector('#taskDensity');
    if(existing){const en=document.documentElement.lang==='en',compact=document.body.classList.contains('task-compact');existing.textContent=en?'Compact rows':'コンパクト表示';existing.setAttribute('aria-label',en?`Compact rows ${compact?'on':'off'}`:`コンパクト表示 ${compact?'オン':'オフ'}`);return}
    const toolbar=view.querySelector('.head .row');
    if(!toolbar)return;
    const button=document.createElement('button');
    button.type='button';button.id='taskDensity';button.className='smallbtn';
    const label=()=>{const en=document.documentElement.lang==='en';const compact=document.body.classList.contains('task-compact');button.textContent=en?'Compact rows':'コンパクト表示';button.setAttribute('aria-pressed',String(compact));button.setAttribute('aria-label',en?`Compact rows ${compact?'on':'off'}`:`コンパクト表示 ${compact?'オン':'オフ'}`)};
    button.addEventListener('click',()=>{document.body.classList.toggle('task-compact');try{localStorage.setItem(key,String(document.body.classList.contains('task-compact')))}catch{}label()});
    toolbar.prepend(button);label();
  };
  new MutationObserver(enhance).observe(view,{childList:true});
  document.getElementById('uiLang')?.addEventListener('change',()=>setTimeout(enhance,0));
  enhance();
})();

// Apply the home layout to both regular and demo workspaces.
(() => {
  const view = document.getElementById('view');
  if (!view) return;
  const enhanceHome = () => {
    const dashboard = view.querySelector('.dashboard');
    document.body.classList.toggle('home-overview', Boolean(dashboard));
    const panels = dashboard?.querySelector(':scope > .grid.two');
    if (panels) {
      const details = document.createElement('details');
      details.className = 'home-details card';
      const summary = document.createElement('summary');
      summary.dataset.ja = '対応が必要なタスク・お気に入りの連絡先';
      summary.dataset.en = 'Tasks needing attention and favorite contacts';
      summary.textContent = document.documentElement.lang === 'en' ? summary.dataset.en : summary.dataset.ja;
      panels.before(details);
      details.append(summary, panels);
    }
  };
  new MutationObserver(enhanceHome).observe(view, {childList: true});
  enhanceHome();
})();

// Use a denser workspace layout outside Home and the address book.
(() => {
  const view = document.getElementById('view');
  if (!view) return;
  const updateDensity = () => {
    const page = document.querySelector('#nav button.active[data-go]')?.dataset.go;
    document.body.classList.toggle('workspace-overview', Boolean(page && page !== 'contacts' && page !== 'home'));
    document.body.classList.toggle('contacts-overview', page === 'contacts');
  };
  new MutationObserver(updateDensity).observe(view, {childList: true});
  updateDensity();
})();

// Long setup/document screens start with an expandable section overview.
(() => {
  const view = document.getElementById('view');
  if (!view) return;
  const sectionPages = new Set(['setup', 'doclibrary', 'templates', 'documents', 'import']);
  const enhanceSections = () => {
    const page = document.querySelector('#nav button.active[data-go]')?.dataset.go;
    if (!sectionPages.has(page)) return;
    const cards = [...view.querySelectorAll(':scope > .card, :scope > .stack > .card, :scope > .stack > .grid > .card, .tm-template-cards > .card')];
    if (cards.length < 2) return;
    for (const card of cards) {
      const heading = card.querySelector('h2') || (card.parentElement.classList.contains('tm-template-cards') ? card.querySelector('b') : null);
      if (!heading || card.parentElement.classList.contains('page-section')) continue;
      const section = document.createElement('details');
      section.className = 'page-section';
      const summary = document.createElement('summary');
      summary.textContent = heading.textContent.trim();
      card.before(section);
      section.append(summary, card);
    }
  };
  new MutationObserver(enhanceSections).observe(view, {childList: true});
  enhanceSections();
})();
