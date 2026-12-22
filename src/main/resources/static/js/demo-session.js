(() => {
  if (document.body.dataset.userRole !== 'ROLE_DEMO') return;
  const bar=document.createElement('section');
  bar.className='demo-session-banner'; bar.setAttribute('role','status');
  bar.innerHTML='<strong class="demo-session-mode">DEMO MODE</strong><span data-remaining></span><span data-message></span><button type="button" class="smallbtn" data-continue>利用を続ける</button><button type="button" class="smallbtn" data-reset>デモをリセット</button>';
  document.querySelector('.main')?.prepend(bar);
  document.querySelector('.user-menu-pop a[href="/profile"]')?.remove();
  const menu=document.querySelector('.user-menu-pop');
  if(menu){const resetLink=document.createElement('button');resetLink.type='button';resetLink.className='smallbtn';resetLink.dataset.ja='デモをリセット';resetLink.dataset.en='Reset demo';resetLink.textContent='デモをリセット';menu.prepend(resetLink);resetLink.addEventListener('click',resetDemo);}
  const message=bar.querySelector('[data-message]'), remaining=bar.querySelector('[data-remaining]'), button=bar.querySelector('[data-continue]'), reset=bar.querySelector('[data-reset]');
  const menuReset=menu?.querySelector('button[data-ja]');
  const clearLocal=()=>{const user=document.body.dataset.userId;try{localStorage.removeItem(`taskmail-custom-prototype-v2-${user}`);localStorage.removeItem(`taskmail-h2-import-v1-${user}`)}catch{}};
  let userAction=false;
  for(const event of ['click','keydown','input','change'])document.addEventListener(event,()=>{userAction=true},{capture:true,passive:true});
  const nativeFetch=window.fetch.bind(window);
  window.fetch=(input,options={})=>{
    const url=typeof input==='string'?input:input.url;
    if(userAction&&!url.includes('/api/demo/session')){
      const headers=new Headers(options.headers||(input instanceof Request?input.headers:undefined));headers.set('X-Demo-Interaction','true');
      options={...options,headers}; userAction=false;
    }
    return nativeFetch(input,options);
  };
  document.querySelector('.user-menu-pop form[action="/logout"]')?.addEventListener('submit',()=>{
    const user=document.body.dataset.userId;
    try{localStorage.removeItem(`taskmail-custom-prototype-v2-${user}`);localStorage.removeItem(`taskmail-h2-import-v1-${user}`)}catch{}
  });
  const csrf=()=>({[document.querySelector('meta[name="csrf-header"]')?.content||'X-CSRF-TOKEN']:document.querySelector('meta[name="csrf-token"]')?.content||''});
  async function refresh(){
    try {
      const r=await fetch('/api/demo/session',{cache:'no-store'}); if(r.status===401){clearLocal();location.href='/login?expired';return;} const s=await r.json();
      if(!s.active){clearLocal();location.href='/login?expired';return;}
      const en=document.documentElement.lang==='en',seconds=Math.max(0,s.remainingSeconds),hours=Math.floor(seconds/3600),minutes=Math.floor(seconds%3600/60),secs=seconds%60;
      const clock=hours?`${String(hours).padStart(2,'0')}:${String(minutes).padStart(2,'0')}:${String(secs).padStart(2,'0')}`:`${String(minutes).padStart(2,'0')}:${String(secs).padStart(2,'0')}`;
      remaining.textContent=en?`Time left ${clock}`:`残り時間 ${clock}`;
      bar.classList.toggle('warning',s.warning); message.hidden=!s.warning; button.hidden=!s.warning; button.textContent=en?'Continue demo':'利用を続ける'; reset.textContent=en?'Reset demo':'デモをリセット';
      if(menuReset)menuReset.textContent=en?menuReset.dataset.en:menuReset.dataset.ja;
      message.textContent=en?'Your demo session is about to expire. Demo data is removed when the session ends.':'デモセッションの有効期限が近づいています。終了するとデモデータは削除されます。';
    } catch (_) { /* polling must not prolong the server-side session */ }
  }
  button.addEventListener('click',async()=>{
    const r=await fetch('/api/demo/session/continue',{method:'POST',headers:csrf()});
    if(!r.ok){location.href='/login?expired';return;} const s=await r.json(); if(!s.active)location.href='/login?expired'; else refresh();
  });
  reset.addEventListener('click',resetDemo);
  async function resetDemo(){
    if(!window.confirm(document.documentElement.lang==='en'?'Reset this demo workspace and restore the initial sample data?':'デモの変更内容を消して、初期サンプルデータに戻しますか？'))return;
    const r=await fetch('/api/demo/reset',{method:'POST',headers:csrf()});
    if(!r.ok){clearLocal();location.href='/login?expired';return;}
    clearLocal();location.reload();
  }
  refresh(); window.setInterval(refresh,15000);
})();
