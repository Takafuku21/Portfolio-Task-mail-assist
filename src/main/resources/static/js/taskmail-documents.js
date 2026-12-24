/* Office document workspace. Existing document tools remain available from their original screens. */
(() => {
  const jaText={
    'Add category':'分類を追加','Add mapping':'マッピングを追加','Archive':'アーカイブ','Attach downloaded files manually when opening mailto.':'mailtoでメールを開く場合は、ダウンロードしたファイルを手動で添付してください。','Attach selected files':'選択したファイルを添付','Attach to selected draft':'選択した下書きに添付','Blank value':'空欄の表示','Calculation settings (JSON)':'計算設定（JSON）','Cancel':'キャンセル','Category':'分類','Category name':'分類名','Cell / token':'セル / 変数','Cell and placeholder mappings':'セル・プレースホルダーのマッピング','Compose':'書類作成','Confirm, generate and save':'確認して生成・保存','Copy':'複製','Copy saved file':'保存済みファイルを複製','Delete':'削除','Delete category':'分類を削除','Delete file and its attachment links?':'ファイルと添付リンクを削除しますか？','Delete template?':'テンプレートを削除しますか？','Delete this category?':'この分類を削除しますか？','Document number (blank for automatic)':'書類番号（空欄で自動採番）','Download':'ダウンロード','Download revision':'指定バージョンをダウンロード','Edit':'編集','Email draft':'メール下書き','Excel sheet':'Excelシート','External files':'外部ファイル','Favorite':'お気に入り','Filename pattern':'ファイル名の規則','Format':'形式','Group column':'グループ列','History and attachments':'履歴・添付','Insert calculation example':'計算設定の例を挿入','Language':'使用言語','Manual values (JSON)':'手入力値（JSON）','New email draft':'新しいメール下書き','No files attached.':'添付ファイルはありません。','Notes':'備考','Office documents and attachments':'Excel・Word書類と添付ファイル','Order':'表示順','Parties':'関係者','Prefix':'前置文字','Preview again':'もう一度プレビュー','Preview inserted values':'挿入内容をプレビュー','Preview of values. Check print layout in the downloaded file.':'挿入値を確認するプレビューです。印刷レイアウトはダウンロード後のファイルで確認してください。','Recipient for this document':'この書類の宛先','Recipient ID column':'宛先IDの列','Regenerate from current values':'最新データで再生成','Rename category':'分類名を変更','Reopen the document workspace':'画面を開き直してください','Repeat per row':'明細ごとに繰り返す','Required':'必須','Revision':'バージョン','Row limit':'明細行数の上限','Save settings':'設定を保存','Search':'検索','Search filename, date or recipient':'ファイル名・日付・宛先を検索','Select a draft':'下書きを選択してください','Select template':'テンプレートを選択','Sort rows':'明細の並べ替え','Source':'挿入元','Source rows':'対象明細','Template file / replacement':'テンプレートファイル / 差し替え','Template name':'テンプレート名','Templates':'テンプレート','Upload a template':'テンプレートを登録'
  };
  const t=(ja,en)=>UI_LANG==='en'?en:(jaText[en]||ja);
  const el=(tag,text)=>Object.assign(document.createElement(tag),text==null?{}:{textContent:text});
  function button(host,label,fn){
    const b=el('button',label);host.append(b);
    b.onclick=async()=>{b.disabled=true;try{await fn()}catch(e){alert(e.message)}finally{b.disabled=false}};
    return b;
  }
  function input(host,label,value='',type='text'){
    const l=el('label',label),x=el(type==='textarea'?'textarea':'input');
    if(type!=='textarea')x.type=type;if(type!=='file')x.value=value??'';l.append(x);host.append(l);return x;
  }
  function select(host,label,options,value){
    const l=el('label',label),s=el('select');for(const [key,name] of options)s.add(new Option(name,key));if(value!=null)s.value=value;l.append(s);host.append(l);return s;
  }
  const roleNames=['recipient','issuer','seller','buyer','supplier','shipTo','billTo','consignee','notifyParty','forwarder','warehouse'];
  const wrap=original=>function(){original();const bar=el('div');bar.className='card row';$('view').prepend(bar);button(bar,t('Excel・Word書類と添付','Office documents and attachments'),open)};
  documents=wrap(documents);doclibrary=wrap(doclibrary);
  const oldHistory=globalThis.history;if(typeof oldHistory==='function')globalThis.history=wrap(oldHistory);

  window.openOfficeDocuments=mode=>open(mode).catch(e=>toast(e.message));
  async function open(mode){
    const demo=document.body.dataset.userRole==='ROLE_DEMO';
    const ws=W(),base='/api/workspaces/'+encodeURIComponent(ws.id),url=base+'/documents';
    const root=el('section');root.className='card stack';root.setAttribute('data-raw-text','');$('view').replaceChildren(root);
    async function api(path='',method='GET',data){
      if(!root.isConnected||ws.id!==W().id)throw Error(t('画面を開き直してください','Reopen the document workspace'));
      const form=data instanceof FormData;
      const r=await fetch(url+path,{method,headers:data&&!form?{'Content-Type':'application/json'}:{},body:form?data:JSON.stringify(data)});
      const raw=await r.text();if(!r.ok){let reason;try{reason=JSON.parse(raw).message}catch{}throw Error(reason||'HTTP '+r.status)}return raw?JSON.parse(raw):null;
    }
    const outside=async path=>{const r=await fetch(base+path);if(!r.ok)throw Error('HTTP '+r.status);return r.json()};
    const templates=await api('/templates');
    const people=await outside('/phase5/contacts'), drafts=await outside('/phase5/drafts'),categories=await api('/categories');
    const bar=el('div'),body=el('div');bar.className='row';body.className='stack';root.append(bar,body);
    button(bar,t('作成','Compose'),()=>compose());button(bar,t('テンプレート','Templates'),library);button(bar,t('履歴・添付','History and attachments'),historyView);
    const link=(host,label,path)=>{const a=el('a',label);a.href=url+path;host.append(a)};
    const opts=templates.map(v=>[v.id,v.name+' · '+v.language+' · v'+v.version]);
    const contacts=[['','—'],...people.map(c=>[c.id,c.companyName+' / '+(c.contactName||'')])];
    const columns=[['','—'],...ws.columns.map(c=>[c.id,c.name+' ('+c.id+')'])];
    async function library(){
      body.replaceChildren();const search=input(body,t('検索','Search'));
      button(body,t('新規登録','Upload a template'),()=>editor());
      const cat=select(body,t('分類','Category'),[['','—'],...categories.map(c=>[c.id,c.name])]);
      button(body,t('分類追加','Add category'),async()=>{const name=prompt(t('分類名','Category name'));if(name){await api('/categories?name='+encodeURIComponent(name),'POST');await open()}});
      button(body,t('分類編集','Rename category'),async()=>{const name=prompt(t('分類名','Category name'));if(cat.value&&name){await api('/categories?id='+encodeURIComponent(cat.value)+'&name='+encodeURIComponent(name),'POST');await open()}});
      button(body,t('分類削除','Delete category'),async()=>{if(cat.value&&confirm(t('分類を削除しますか','Delete this category?'))){await api('/categories/'+cat.value,'DELETE');await open()}});
      const list=el('div');body.append(list);function draw(){list.replaceChildren();
        for(const v of templates.filter(v=>v.name.toLowerCase().includes(search.value.toLowerCase())&&(!cat.value||v.category===cat.value))){
          const row=el('div');row.className='listrow';list.append(row);row.append(el('b',(v.favorite?'★ ':'')+v.name+' · '+v.language+' · v'+v.version));
          link(row,t('原本','Download'),'/templates/'+v.id+'/file');button(row,t('詳細・編集','Edit'),()=>editor(v));button(row,t('複製','Copy'),async()=>{await api('/templates/'+v.id+'/copy','POST');await open()});
          button(row,t('削除','Delete'),async()=>{if(confirm(t('テンプレートを削除しますか','Delete template?'))){await api('/templates/'+v.id,'DELETE');await open()}});
        }}search.oninput=cat.onchange=draw;draw();
    }
    async function editor(v){
      const s=v?await api('/templates/'+v.id):{language:'ja',sheet:'Form',filename:'{{type}}_{{number}}',bindings:[],maxLines:100};
      body.replaceChildren();const form=el('div');form.className='fieldgrid';body.append(form);
      if(v){const versions=select(form,t('保存版','Revision'),Array.from({length:v.version},(_,i)=>[i+1,'v'+(i+1)]),v.version);
        const a=el('a',t('指定版の原本を取得','Download revision'));form.append(a);versions.onchange=()=>a.href=url+'/templates/'+v.id+'/file?version='+versions.value;versions.onchange();}
      const name=input(form,t('テンプレート名','Template name'),s.name),category=select(form,t('分類','Category'),[['','—'],...categories.map(c=>[c.id,c.name])],v?.category);
      const language=select(form,t('言語','Language'),[['ja','日本語'],['en','English']],s.language),position=input(form,t('表示順','Order'),s.position||0,'number');
      const favorite=input(form,t('お気に入り','Favorite'),'','checkbox');favorite.checked=s.favorite;
      const file=input(form,t('原本ファイル・差し替え','Template file / replacement'),'','file');file.accept='.xlsx,.docx';
      const sheet=input(form,t('Excelシート','Excel sheet'),s.sheet),inspect=el('output');form.append(inspect);
      file.onchange=async()=>{try{const f=new FormData();f.append('file',file.files[0]);const result=await api('/inspect','POST',f);inspect.textContent=(result.sheets||result.tokens).join(' / ');if(result.sheets)sheet.value=result.sheets[0]}catch(e){inspect.textContent=e.message}};
      const filename=input(form,t('ファイル名規則','Filename pattern'),s.filename),note=input(form,t('備考','Notes'),s.note);
      const sort=select(form,t('明細の並べ替え','Sort rows'),columns,s.sortColumn),group=select(form,t('分割する列','Group column'),columns,s.groupColumn),recipient=select(form,t('宛先ID列','Recipient ID column'),columns,s.recipientColumn),limit=input(form,t('明細上限','Row limit'),s.maxLines,'number');
      body.append(el('h3',t('セル・変数のマッピング','Cell and placeholder mappings')));
      const rows=el('div');rows.className='stack';body.append(rows);
      function mapping(b={}){
        const row=el('div');row.className='card fieldgrid';rows.append(row);
        const target=input(row,t('セル / 変数名','Cell / token'),b.target),source=input(row,t('挿入元','Source'),b.source);source.setAttribute('list','documentSources');
        const detail=input(row,t('明細ごとに繰り返す','Repeat per row'),'','checkbox'),required=input(row,t('重要項目','Required'),'','checkbox');detail.checked=b.detail;required.checked=b.required;
        const format=input(row,t('書式','Format'),b.format),empty=input(row,t('空欄表示','Blank value'),b.empty),prefix=input(row,t('接頭辞','Prefix'),b.prefix);
        row.read=()=>({target:target.value,source:source.value,detail:detail.checked,required:required.checked,format:format.value,empty:empty.value,prefix:prefix.value});
        button(row,'↑',()=>{if(row.previousElementSibling)rows.insertBefore(row,row.previousElementSibling)});button(row,'×',()=>row.remove());
      }
      const sources=el('datalist');sources.id='documentSources';body.append(sources);
      for(const key of ['taskId','number','today','fixed:','input:reference',...ws.columns.map(c=>'col:'+c.id),...roleNames.flatMap(r=>['companyName','companyCode','contactName','address','postalCode','department','email','country','phone','imageData','note'].map(k=>'party:'+r+'.'+k)),...['amount','subtotal','total','weight','quantity','tax','discount','freight','other','currency'].map(k=>'calc:'+k)])sources.append(new Option(key,key));
      s.bindings.forEach(mapping);button(body,t('マッピング追加','Add mapping'),()=>mapping());
      const money=input(body,t('金額計算設定（JSON）','Calculation settings (JSON)'),JSON.stringify(s.money,null,2),'textarea');
      button(body,t('金額設定例','Insert calculation example'),()=>{money.value=JSON.stringify({quantity:'qty',price:'price',weight:'',currencyColumn:'',currency:'JPY',decimals:0,rounding:'HALF_UP',taxRate:'0',inclusive:false,perLine:false,discount:'0',freight:'0',other:'0'},null,2)});
      button(body,t('書類設定を保存','Save settings'),async()=>{
        const config={name:name.value,category:category.value,language:language.value,favorite:favorite.checked,position:+position.value,note:note.value,sheet:sheet.value,filename:filename.value,maxLines:+limit.value,sortColumn:sort.value,groupColumn:group.value,recipientColumn:recipient.value,bindings:Array.from(rows.children,r=>r.read()),money:JSON.parse(money.value||'null')};
        const f=new FormData();f.append('config',JSON.stringify(config));if(file.files[0])f.append('file',file.files[0]);if(v){f.append('id',v.id);f.append('version',v.version)}await api('/templates','POST',f);await open()
      });button(body,t('キャンセル','Cancel'),library);
    }
    async function compose(previous={}){
      body.replaceChildren();const choice=select(body,t('テンプレート選択','Select template'),opts,previous.templateId||(demo&&opts.find(([id])=>id==='demo-purchase-order-'+(UI_LANG==='en'?'en':'ja'))?.[0])||opts[0]?.[0]);
      const config=el('pre');body.append(config);async function describe(){if(choice.value){const s=await api('/templates/'+choice.value);config.textContent=s.bindings.map(b=>b.target+' ← '+b.source).join('\n')}}choice.onchange=describe;await describe();
      const boxes=el('details');boxes.open=true;boxes.append(el('summary',t('対象明細','Source rows')));body.append(boxes);
      const checks=ws.tasks.map(r=>{
        const summary=[r.values.orderNo,r.values.product].filter(Boolean).join(' / ') || Object.values(r.values).slice(0,3).join(' / ');
        const b=input(boxes,summary||r.id,'','checkbox');b.checked=previous.taskIds?previous.taskIds.includes(r.id):selected.has(r.id);
        b.onchange=()=>{b.checked?selected.add(r.id):selected.delete(r.id);updateCount();};
        return [r.id,b];
      });
      function updateCount(){
        const count=checks.filter(([,box])=>box.checked).length;
        boxes.querySelector('summary').textContent=count?t(`選択中の明細: ${count}件`,`Selected rows: ${count}`):t('対象明細を選択してください','Select source rows');
      }
      updateCount();
      const parties=el('details');parties.open=true;parties.append(el('summary',t('関係者','Parties')));body.append(parties);
      const roles=Object.fromEntries(roleNames.map(r=>[r,select(parties,r,contacts,previous.parties?.[r])]));
      const number=input(body,t('書類番号（空欄で自動）','Document number (blank for automatic)')),manual=input(body,t('手入力値（JSON）','Manual values (JSON)'),JSON.stringify(previous.inputs||{}),'textarea');
      const preview=el('div');let recipients={};const batchId=crypto.randomUUID();
      function read(){return {templateId:choice.value,taskIds:checks.filter(pair=>pair[1].checked).map(pair=>pair[0]),parties:Object.fromEntries(Object.entries(roles).map(([k,v])=>[k,v.value])),recipients,inputs:{...JSON.parse(manual.value||'{}'),batchId},manualNumber:number.value}}
      button(body,t('挿入内容をプレビュー','Preview inserted values'),async()=>{
        const p=await api('/preview','POST',read());preview.replaceChildren(el('p',t('挿入値の確認です。印刷レイアウトはダウンロード後に確認してください。','Preview of values. Check print layout in the downloaded file.')));
        for(const g of p.groups){preview.append(el('h3',g.filename),el('p',g.tasks.join(', ')),el('pre',JSON.stringify(g.lines,(k,v)=>typeof v==='string'&&v.startsWith('data:image/')?'[Logo]':v,2)));
          const party=select(preview,t('この書類の宛先','Recipient for this document'),contacts,g.recipient);party.onchange=()=>{recipients[g.key]=party.value;preview.replaceChildren(el('p',t('再プレビューしてください','Preview again')))}}
        if(p.warnings.length)preview.append(el('p',p.warnings.join('\n')));
        button(preview,t('確認して書類生成・保存','Confirm, generate and save'),async()=>{await api('/generate','POST',{...read(),confirmation:p.confirmation});await historyView()});
      });button(body,t('キャンセル','Cancel'),library);body.append(preview);
    }
    async function historyView(){
      body.replaceChildren();const history=await api(),query=input(body,t('書類名・日付・取引先を検索','Search filename, date or recipient'));
      const draft=select(body,t('添付先のメール下書き','Email draft'),[['','—'],...drafts.map(d=>[d.id,(d.to||'')+' / '+d.subject])]);
      const attachments=el('div');body.append(attachments);
      async function showFiles(){attachments.replaceChildren();if(!draft.value)return;const files=await api('/drafts/'+draft.value+'/files');
        attachments.append(el('p',files.length?t('mailtoで開く場合はファイルを手動で添付してください。','Attach downloaded files manually when opening mailto.') :t('添付ファイルがありません。','No files attached.')));
        for(const f of files){const row=el('div');attachments.append(row);link(row,f.filename+' ('+f.size_bytes+' B)','/'+f.id+'/file');button(row,'×',async()=>{await api('/drafts/'+draft.value+'/files/'+f.id,'DELETE');await showFiles()})}
      }draft.onchange=showFiles;
      const uploads=input(body,t('外部ファイル','External files'),'','file');uploads.multiple=true;button(body,t('選択したファイルを添付','Attach selected files'),async()=>{if(!draft.value)return;const data=new FormData();for(const f of uploads.files)data.append('files',f);await api('/drafts/'+draft.value+'/files','POST',data);if(uploads.files.length)window.demoGuide?.complete('attachment');await historyView()});
      const list=el('div');body.append(list);function draw(){list.replaceChildren();
        for(const v of history){const party=people.find(c=>c.id===v.recipient)?.companyName||'';if(!(v.filename+party+v.created_at).toLowerCase().includes(query.value.toLowerCase()))continue;
          const row=el('div');row.className='card stack';list.append(row);link(row,v.filename,'/'+v.id+'/file');row.append(el('small',[party,v.doc_number,v.created_at,v.status,v.size_bytes+' B'].join(' · ')));
          button(row,t('保存版を複製','Copy saved file'),async()=>{await api('/'+v.id+'/copy','POST');await historyView()});
          if(v.template_id)button(row,t('最新値で再生成','Regenerate from current values'),async()=>compose((await api('/'+v.id+'/snapshot')).request));
          button(row,t('下書きに追加','Attach to selected draft'),async()=>{if(!draft.value)throw Error(t('下書きを選択してください','Select a draft'));await api('/drafts/'+draft.value+'/files/'+v.id,'PUT');window.demoGuide?.complete('attachment');await showFiles()});
          button(row,t('新しいメール下書き','New email draft'),async()=>{await api('/'+v.id+'/draft','POST');await open()});
          button(row,t('アーカイブ','Archive'),async()=>{await api('/'+v.id+'/archive','POST');await historyView()});
          button(row,t('削除','Delete'),async()=>{if(confirm(t('保存ファイルと添付の関連付けを削除しますか','Delete file and its attachment links?'))){await api('/'+v.id,'DELETE');await historyView()}});
        }}query.oninput=draw;draw();
    }
    if(mode==='history')await historyView();else await compose();
  }
})();

