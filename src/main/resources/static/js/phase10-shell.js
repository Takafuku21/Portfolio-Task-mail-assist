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
