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
  const guide=document.createElement('section');
  guide.className='card stack demo-guide';
  guide.setAttribute('data-raw-text','');
  document.querySelector('#view').before(guide);
  const completed=new Set();
  let collapsed=false;
  const steps=[
    ['orders','tasks','受注残一覧を開く','Open the order list','受注残と希望納期を確認します。','Review outstanding quantities and requested dates.'],
    ['selection','tasks','対象製品を選ぶ','Select products','PO-2026-1042 と PO-2026-1044 を選ぶと、同じ仕入先へのメールを作れます。','Select PO-2026-1042 and PO-2026-1044 to write to one supplier.'],
    ['draft','compose','納期確認メールを作る','Create a delivery inquiry','Supplier delivery inquiry / EN を選び、プレビューして下書きを保存します。宛先は明細から設定されます。','Select Supplier delivery inquiry / EN, preview, then save the draft. The rows determine the recipient.'],
    ['attachment','documents','書類を生成・添付する','Generate and attach a document','発注書 / SAMPLE を生成し、履歴で下書きを選び、「選択した下書きに添付」を押します。','Generate Purchase Order / SAMPLE. In document history select the email draft and press Attach to selected draft.'],
    ['mailbox','history','模擬メールに保存する','Save to a demo mailbox','保存済み下書きから Outlook/Gmail へ保存を開き、模擬保存先を選びます。','Open Outlook/Gmail save from your saved draft and choose a demo mailbox.']
  ];
  function drawGuide(){
    const en=document.documentElement.lang==='en';
    const head=document.createElement('div');
    head.className='head row';
    const title=document.createElement('strong');
    title.textContent=(en?'Demo walkthrough':'デモ操作ガイド')+' · '+completed.size+' / '+steps.length;
    const toggle=document.createElement('button');
    toggle.type='button';
    toggle.id='demoGuideToggle';
    toggle.setAttribute('aria-expanded',String(!collapsed));
    toggle.textContent=collapsed?(en?'Show guide':'ガイドを表示'):(en?'Hide guide':'ガイドを非表示');
    toggle.onclick=()=>{collapsed=!collapsed;drawGuide();guide.querySelector('#demoGuideToggle').focus()};
    head.append(title,toggle);
    guide.replaceChildren(head);
    if(collapsed)return;
    const next=steps.find(([key])=>!completed.has(key))?.[0];
    const list=document.createElement('ol');
    list.className='stack';
    for(const [key,target,ja,label,jaHelp,enHelp] of steps){
      const li=document.createElement('li'), link=document.createElement('button');
      link.type='button';
      link.dataset.guideStep=key;
      link.textContent=(completed.has(key)?'✓ ':key===next?'→ ':'')+(en?label:ja);
      if(key===next)link.setAttribute('aria-current','step');
      link.onclick=()=>{
        show(target);
        if(target==='documents')window.openOfficeDocuments();
      };
      const help=document.createElement('div');
      help.className='muted';
      help.textContent=en?enHelp:jaHelp;
      li.append(link);
      if(key===next||tab==='home')li.append(help);
      list.append(li);
    }
    guide.append(list);
  }
  function complete(key){
    if(completed.has(key))return;
    completed.add(key);
    drawGuide();
  }
  window.demoGuide={complete};
  const renderWorkspace=render;
  render=function(){
    renderWorkspace();
    drawGuide();
    if(tab==='tasks'&&document.body.dataset.workspaceReady==='true')complete('orders');
  };
  document.addEventListener('change',event=>{
    if(event.target.dataset.select&&selRows().length)complete('selection');
  });
  document.addEventListener('click',event=>{
    if(event.target.closest('#selectAll')&&selRows().length)complete('selection');
  });
  $('uiLang').addEventListener('change',drawGuide);
  drawGuide();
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
