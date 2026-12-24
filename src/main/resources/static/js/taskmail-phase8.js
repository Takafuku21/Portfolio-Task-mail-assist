/* Phase 8 external mail integration UI. */
(() => {
  const base=()=>`/api/workspaces/${encodeURIComponent(W().id)}/mail-integrations`;
  const req=async (url,options={})=>{const r=await fetch(url,options);if(!r.ok){let m=await r.text();try{m=JSON.parse(m).detail||JSON.parse(m).message||m}catch{}throw Error(m||`HTTP ${r.status}`)}return r.status===204?null:r.json()};
  async function renderMailIntegration(){
    const el=$('mailIntegrationCard');if(!el)return;
    try{
      const accounts=await req(base()+'/accounts');
      el.innerHTML=`<div class="row"><button id="p8OutlookConnect" class="primary">Outlookと連携</button><button id="p8OutlookDemo">Outlookデモ</button></div><div class="row"><button id="p8GmailDemo">Gmail demo</button><button id="p8Mailbox">Demo mailbox</button></div><div id="p8MailboxItems"></div><div class="notice">デモは架空の下書き保存のみです。実際のOutlook/Gmailの受信箱や送信は行いません。</div><div id="p8Accounts">${accounts.map(a=>`<div class="listrow"><div><b>${E(a.provider)} · ${E(a.displayEmail||a.accountKey)}</b><div class="muted">${E(a.mode)} · ${E(a.status)}${a.lastError?` · ${E(a.lastError)}`:''}</div></div><button class="danger" data-p8-disconnect="${E(a.id)}">連携解除</button></div>`).join('')||'<p class="muted">連携アカウントはありません。</p>'}</div>`;
      $('p8OutlookDemo').onclick=async()=>{try{await req(base()+'/demo/OUTLOOK',{method:'POST'});renderMailIntegration();toast('Outlookデモアカウントを作成しました')}catch(e){toast(e.message)}};
      $('p8GmailDemo').onclick=async()=>{try{await req(base()+'/demo/GMAIL',{method:'POST'});renderMailIntegration();toast('Gmail demo account created')}catch(e){toast(e.message)}};
      $('p8Mailbox').onclick=async()=>{try{const items=await req(base()+'/mailbox');$('p8MailboxItems').innerHTML=items.map(m=>`<article class="listrow"><div><b>${E(m.provider)} · ${E(m.subject||'(no subject)')}</b><div class="muted">${E(m.to||'')} · ${E(m.status)}</div><pre class="mail-content">${E(m.body||'')}</pre></div></article>`).join('')||'<p class="muted">Mailbox is empty. Save a draft to a demo account first.</p>'}catch(e){toast(e.message)}};
      if(document.body.dataset.userRole==='ROLE_DEMO')$('p8OutlookConnect').hidden=true;
      $('p8OutlookConnect').onclick=()=>{location.href=base()+'/outlook/authorize'};
    }catch(e){el.innerHTML=`<div class="notice error">${E(e.message)}</div>`}
  }
  async function openDraftSave(d){
    try{
      const accounts=await req(base()+'/accounts');
      const demo=document.body.dataset.userRole==='ROLE_DEMO';
      if(demo&&!accounts.length){
        const en=document.documentElement.lang==='en';
        dialog(`<div class="head"><h2>${en?'Choose a demo mailbox':'模擬メールの保存先'}</h2><button data-close>${en?'Close':'閉じる'}</button></div><div class="row"><button data-demo-provider="OUTLOOK">Outlook demo</button><button data-demo-provider="GMAIL">Gmail demo</button></div>`);
        $('dlg').querySelectorAll('[data-demo-provider]').forEach(button=>button.onclick=async()=>{
          button.disabled=true;
          try{await req(base()+'/demo/'+button.dataset.demoProvider,{method:'POST'});closeDlg();await openDraftSave(d)}catch(e){toast(e.message)}finally{button.disabled=false}
        });
        return;
      }
      if(!accounts.length){dialog(`<div class="head"><h2>外部下書き保存</h2><button data-close>閉じる</button></div><div class="notice warn">OutlookまたはGmailを連携してください。デモの場合は設定画面でデモアカウントを作成できます。</div>`);return}
      dialog(`<div class="head"><h2>外部下書き保存の確認</h2><button data-close>閉じる</button></div><div class="stack"><div class="notice warn">これは外部サービスの下書きフォルダーへの保存です。実メール送信ではありません。</div><label>保存先アカウント<select id="p8Account">${accounts.map(a=>`<option value="${E(a.id)}" data-provider="${E(a.provider)}">${E(a.provider)} · ${E(a.displayEmail||a.accountKey)} · ${E(a.mode)}</option>`).join('')}</select></label><div><b>宛先</b><div class="muted">To: ${E(d.to||'なし')} / CC: ${E(d.cc||'なし')} / BCC: ${E(d.bcc||'なし')}</div></div><div><b>件名</b><div>${E(d.subject||'')}</div></div><div><b>本文</b><pre class="mail-content">${E(d.body||'')}</pre></div><div id="p8SaveError"></div><button id="p8ConfirmSave" class="primary">選択した下書きを保存</button></div>`);
      $('p8ConfirmSave').onclick=async()=>{
        const select=$('p8Account'),option=select.selectedOptions[0];
        try{const result=await req(base()+`/${encodeURIComponent(option.dataset.provider)}/accounts/${encodeURIComponent(select.value)}/drafts/${encodeURIComponent(d.id)}`,{method:'POST'});closeDlg();if(Number(result.attachmentCount)>0)window.demoGuide?.complete('mailbox');toast(result.status==='ALREADY_SAVED'?'既に保存済みです（重複を防止）':`外部下書きを保存しました（添付 ${result.attachmentCount||0}件）`)}catch(e){error('p8SaveError',e)}
      };
    }catch(e){toast(e.message)}
  }
  document.addEventListener('click',async e=>{
    const b=e.target.closest('[data-p8-disconnect]');
    if(b){if(confirm('このアカウントの連携を解除しますか？既存の外部下書きとTaskMail下書きは削除しません。')){try{await req(base()+'/accounts/'+encodeURIComponent(b.dataset.p8Disconnect),{method:'DELETE'});renderMailIntegration();toast('連携を解除しました')}catch(err){toast(err.message)}}}
  });
  window.renderMailIntegration=renderMailIntegration;
  window.openExternalDraftSave=openDraftSave;
  window.phase8Ready=true;
})();
