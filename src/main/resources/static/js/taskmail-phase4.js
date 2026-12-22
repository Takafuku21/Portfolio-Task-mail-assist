/* Phase 4 server-backed spreadsheet import/export. Uses the existing workspace and renderer. */
(() => {
  const api = (ws, suffix) => `/api/workspaces/${encodeURIComponent(ws)}/imports/${suffix}`;
  let file = null, droppedFile = null, inspected = null, preview = null, mapping = {}, profiles = [];
  const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const enText = {'Excel・CSV取込':'Excel / CSV import','履歴を更新':'Refresh history','CSV（UTF-8 / BOM / Windows-31J）またはXLSXを解析し、列対応と更新内容を確認してから反映します。ファイルは保存しません。':'Inspect a CSV (UTF-8, BOM, or Windows-31J) or XLSX, review its mapping and changes, then apply. Uploaded files are not stored.','ヘッダー行':'Header row','シート':'Sheet','最初のシート':'First sheet','ファイルを解析':'Inspect file','出力・取込ひな形':'Export and import templates','空のExcelひな形':'Blank Excel template','サンプル付きひな形':'Template with sample row','出力範囲':'Export scope','ワークスペース全体':'Entire workspace','キーワードで絞り込み':'Filter by keyword','指定タスクIDのみ':'Selected task IDs','検索語、またはIDをカンマ区切り':'Search term or comma-separated IDs','非表示列も含める':'Include hidden columns','カスタム列の表示順と列名を反映します。CSVはExcelで開きやすいUTF-8 BOM付きです。':'Uses the custom column order and names. CSV includes a UTF-8 BOM for spreadsheet apps.','保存済みマッピング':'Saved mappings','更新':'Refresh','設定名':'Profile name','現在の設定を保存':'Save current mapping','取込履歴':'Import history','列マッピング':'Column mapping','差分をプレビュー':'Preview changes','ファイル列':'File column','TaskMail Assist列':'TaskMail Assist column','照合キー':'Matching key','取り込まない':'Skip column','を新しいカスタム列に追加':' as a new custom column','取込モード':'Import mode','新規追加':'Add new tasks','既存データの更新':'Update existing tasks','新規追加＋既存更新':'Add and update (upsert)','空欄で既存値を上書き':'Overwrite existing values with blanks','エラーのない行だけ取り込む':'Import valid rows only','カスタム列を追加':'Add custom column','列名':'Column name','データ型':'Data type','文字列':'Text','数値':'Number','日付':'Date','日時':'Date and time','長文':'Long text','メール':'Email','URL':'URL','追加してマッピング':'Add and map','読込行':'Rows read','新規':'New','更新':'Updated','変更なし':'Unchanged','重複':'Duplicates','エラー':'Errors','スキップ':'Skipped','更新差分':'Changes','タスクID':'Task ID','項目':'Field','更新前':'Before','更新後':'After','エラー一覧':'Errors','行':'Row','列':'Column','値':'Value','理由':'Reason','エラーCSVを保存':'Download error CSV','確認して取込を実行':'Confirm and import','取込をキャンセル':'Cancel import','再利用':'Reuse','名称変更':'Rename','削除':'Delete','現在の設定を保存':'Save current mapping','取込履歴はありません。':'No import history.','保存済み設定はありません。':'No saved mappings.'};
  Object.assign(enText,{'ファイル選択':'Choose file','シート・ヘッダー':'Sheet and header','列対応':'Map columns','取込方法':'Import mode','差分・エラー':'Changes and errors','取込実行':'Apply import','実行結果':'Result','ファイルをここへドロップ、または選択':'Drop a file here or choose one','ファイルが選択されていません':'No file selected','解析中…':'Inspecting…','差分を確認中…':'Checking changes…','取込中…':'Importing…'});
  function localize(root=document.getElementById('view')) {
    if (typeof UI_LANG === 'undefined' || UI_LANG !== 'en' || !root) return;
    const walker=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);let node;
    while(node=walker.nextNode()){const raw=node.nodeValue,trim=raw.trim();if(enText[trim])node.nodeValue=raw.replace(trim,enText[trim]);}
    root.querySelectorAll('[placeholder]').forEach(el=>{if(enText[el.placeholder])el.placeholder=enText[el.placeholder]});
  }
  const headers = () => inspected?.headers || [];
  const columns = () => W().columns || [];
  async function request(url, options={}) {
    const res = await fetch(url, options);
    if (!res.ok) { let msg = await res.text(); try { msg = JSON.parse(msg).detail || msg; } catch {} throw new Error(msg); }
    return res.status === 204 ? null : res.json();
  }
  function commonOptions() {
    return {headerRow:Number(document.querySelector('#p4Header').value),sheetIndex:Number(document.querySelector('#p4Sheet').value),mapping,
      mode:document.querySelector('#p4Mode').value,keyColumnIds:[...document.querySelectorAll('.p4key:checked')].map(x=>x.value),
      overwriteBlank:document.querySelector('#p4OverwriteBlank').checked,continueOnError:document.querySelector('#p4Partial').checked};
  }
  function autoMap() {
    mapping={}; const norm=s=>String(s).toLowerCase().replace(/[\s_\-・（）()]/g,'');
    const sap={'Sales Document':'受注番号','Item':'明細番号','Material':'商品コード','Description':'商品名','Sold-to Party':'顧客コード','Customer Name':'顧客名','Order Quantity':'受注数量','Open Quantity':'残数量','Requested Delivery Date':'希望納期','Confirmed Delivery Date':'確認納期'};
    headers().forEach((h,i)=>{const targets=[norm(h),norm(sap[h]||'')].filter(Boolean);const c=columns().find(c=>[c.name,c.id].some(value=>targets.includes(norm(value))));if(c)mapping[i]=c.id;});
  }
  function imports() {
    file=null; droppedFile=null; inspected=null; preview=null; mapping={};
    $('view').innerHTML=`<div class="stack">
      <section class="card stack"><div class="head"><h2>Excel・CSV取込</h2><button class="smallbtn" id="p4HistoryRefresh">履歴を更新</button></div>
        <p class="muted">CSV（UTF-8 / BOM / Windows-31J）またはXLSXを解析し、列対応と更新内容を確認してから反映します。ファイルは保存しません。</p>
        <ol class="import-steps" aria-label="Import progress">${['ファイル選択','シート・ヘッダー','列対応','取込方法','差分・エラー','取込実行','実行結果'].map((label,i)=>`<li data-import-step="${i+1}" ${i===0?'aria-current="step"':''}><span>${i+1}</span>${label}</li>`).join('')}</ol>
        <div id="p4Drop" class="import-drop" tabindex="0" role="button" aria-label="ファイルをここへドロップ、または選択"><b>ファイルをここへドロップ、または選択</b><input type="file" id="p4File" accept=".xlsx,.csv" aria-label="Excel・CSVファイル"><small id="p4FileSummary" role="status">ファイルが選択されていません</small></div>
        <div class="row"><label>ヘッダー行 <input id="p4Header" type="number" min="1" max="100" value="1" style="width:90px"></label><label>シート <select id="p4Sheet"><option value="0">最初のシート</option></select></label><button id="p4Read" class="primary">ファイルを解析</button></div>
        <div id="p4Mapping"></div><div id="p4Preview"></div><div id="p4Result" role="status"></div>
      </section>
      <section class="grid two"><div class="card stack"><h2>出力・取込ひな形</h2><div class="row"><button id="p4BlankTemplate">空のExcelひな形</button><button id="p4Sample">サンプル付きひな形</button></div><div class="row"><label>出力範囲 <select id="p4ExportScope"><option value="all">ワークスペース全体</option><option value="search">キーワードで絞り込み</option><option value="ids">指定タスクIDのみ</option></select></label><input id="p4ExportValue" placeholder="検索語、またはIDをカンマ区切り"><label><input type="checkbox" id="p4AllColumns"> 非表示列も含める</label></div><div class="row"><button id="p4Csv">CSV出力</button><button id="p4Xlsx">Excel出力</button></div><p class="muted">カスタム列の表示順と列名を反映します。CSVはExcelで開きやすいUTF-8 BOM付きです。</p></div>
      <div class="card stack"><div class="head"><h2>保存済みマッピング</h2><button id="p4ProfileRefresh" class="smallbtn">更新</button></div><div id="p4Profiles"></div><div class="row"><input id="p4ProfileName" placeholder="設定名"><button id="p4ProfileSave">現在の設定を保存</button></div></div></section>
      <section class="card stack"><h2>取込履歴</h2><div id="p4History" class="stack"></div></section>
    </div>`;
    $('p4Read').onclick=inspectFile; $('p4Header').onchange=()=>{if(file)inspectFile()}; $('p4Sheet').onchange=()=>{if(file)inspectFile()};
    const drop=$('p4Drop');
    drop.addEventListener('click',e=>{if(e.target!==$('p4File'))$('p4File').click()});
    drop.addEventListener('keydown',e=>{if(e.target===drop&&(e.key==='Enter'||e.key===' ')){e.preventDefault();$('p4File').click()}});
    drop.addEventListener('dragover',e=>{e.preventDefault();drop.classList.add('is-dragging')});
    drop.addEventListener('dragleave',()=>drop.classList.remove('is-dragging'));
    drop.addEventListener('drop',e=>{e.preventDefault();drop.classList.remove('is-dragging');const candidate=e.dataTransfer?.files?.[0];if(!candidate)return;if(!/\.(csv|xlsx)$/i.test(candidate.name)){toast('CSVまたはXLSXを選んでください');return}droppedFile=candidate;file=candidate;showFile()});
    $('p4File').addEventListener('change',()=>{droppedFile=null;file=$('p4File').files[0]||null;showFile()});
    $('p4BlankTemplate').onclick=()=>download(api(W().id,'template'),'?sample=false','TaskMail_template.xlsx'); $('p4Sample').onclick=()=>download(api(W().id,'template'),'?sample=true','TaskMail_template_sample.xlsx');
    $('p4Csv').onclick=()=>exportFile('csv'); $('p4Xlsx').onclick=()=>exportFile('xlsx');
    $('p4ProfileSave').onclick=saveProfile; $('p4ProfileRefresh').onclick=loadProfiles; $('p4HistoryRefresh').onclick=loadHistory;
    localize();
    loadProfiles(); loadHistory();
  }
  function stage(number){document.querySelectorAll('[data-import-step]').forEach(el=>{if(Number(el.dataset.importStep)===number)el.setAttribute('aria-current','step');else el.removeAttribute('aria-current')})}
  function showFile(){const label=$('p4FileSummary');if(label)label.textContent=file?`${file.name} · ${(file.size/1024).toFixed(1)} KB`:(UI_LANG==='en'?'No file selected':'ファイルが選択されていません');stage(1)}
  async function inspectFile() {
    file=droppedFile||$('p4File').files[0]; preview=null; $('p4Preview').innerHTML='';showFile();
    if(!file){$('p4Mapping').innerHTML='';return}
    const body=new FormData();body.append('file',file);body.append('headerRow',$('p4Header').value);body.append('sheetIndex',$('p4Sheet').value);
    const button=$('p4Read'),label=button.textContent;button.disabled=true;button.textContent=UI_LANG==='en'?'Inspecting…':'解析中…';stage(2);
    try { inspected=await request(api(W().id,'inspect'),{method:'POST',body});
      $('p4Sheet').innerHTML=inspected.sheets.map(s=>`<option value="${s.index}" ${s.index===Number($('p4Sheet').value)?'selected':''}>${esc(s.name)}</option>`).join('');
      autoMap(); renderMapping();stage(3);
    } catch(e){$('p4Mapping').innerHTML=`<div class="notice error" role="alert">${esc(e.message)}</div>`;}
    finally{button.disabled=false;button.textContent=label}
  }
  function renderMapping() {
    $('p4Mapping').innerHTML=`<div class="head"><h3>列マッピング</h3><button id="p4PreviewButton" class="primary">差分をプレビュー</button></div>
      <div class="table-wrap"><table><thead><tr><th>ファイル列</th><th>TaskMail Assist列</th><th>照合キー</th></tr></thead><tbody>${headers().map((h,i)=>`<tr><td>${esc(h||`列 ${i+1}`)}</td><td><select class="p4map" data-i="${i}"><option value="">取り込まない</option>${columns().map(c=>`<option value="${esc(c.id)}" ${mapping[i]===c.id?'selected':''}>${esc(c.name)} · ${esc(c.type)}</option>`).join('')}</select></td><td><input type="checkbox" class="p4key" value="${esc(mapping[i]||'')}" ${mapping[i]&&keySelection.has(mapping[i])?'checked':''} ${mapping[i]?'':'disabled'}></td></tr>`).join('')}</tbody></table></div>
      <h3>読み込んだ行のプレビュー（先頭20行）</h3><div class="table-wrap"><table><thead><tr>${headers().map(h=>`<th>${esc(h)}</th>`).join('')}</tr></thead><tbody>${(inspected?.rows||[]).map(row=>`<tr>${headers().map(h=>`<td>${esc(row[h]??'')}</td>`).join('')}</tr>`).join('')}</tbody></table></div>
      <div class="row">${headers().map((h,i)=>mapping[i]?'':`<button class="p4addColumn" data-i="${i}">「${esc(h||`列 ${i+1}`)}」を新しいカスタム列に追加</button>`).join('')}</div>
      <div class="row"><label>取込モード <select id="p4Mode"><option value="append">新規追加</option><option value="update">既存データの更新</option><option value="upsert">新規追加＋既存更新</option></select></label><label><input id="p4OverwriteBlank" type="checkbox"> 空欄で既存値を上書き</label><label><input id="p4Partial" type="checkbox"> エラーのない行だけ取り込む</label></div>
      <div id="p4Rows" class="table-wrap"></div>`;
    document.querySelectorAll('.p4map').forEach(sel=>sel.onchange=()=>{const i=sel.dataset.i,old=mapping[i];if(old)keySelection.delete(old);mapping[i]=sel.value;renderMapping()});
    document.querySelectorAll('.p4key').forEach(ch=>{ch.onchange=()=>ch.checked?keySelection.add(ch.value):keySelection.delete(ch.value)});
    document.querySelectorAll('.p4addColumn').forEach(btn=>btn.onclick=()=>newColumn(Number(btn.dataset.i)));
    $('p4PreviewButton').onclick=runPreview;
    $('p4Mode').onchange=()=>stage(4);
    localize();
  }
  function newColumn(index){
    dialog(`<div class="head"><h2>カスタム列を追加</h2><button data-close>閉じる</button></div><div class="stack"><label>列名 <input id="p4NewName" value="${esc(headers()[index]||'')}"></label><label>データ型 <select id="p4NewType"><option value="text">文字列</option><option value="number">数値</option><option value="date">日付</option><option value="datetime">日時</option><option value="long">長文</option><option value="email">メール</option><option value="url">URL</option></select></label><button class="primary" id="p4CreateColumn">追加してマッピング</button></div>`);
    localize($('dlg'));
    $('p4CreateColumn').onclick=async()=>{try{const name=$('p4NewName').value.trim(),type=$('p4NewType').value;if(!name)throw Error('列名を入力してください');const column=await request(`/api/workspaces/${encodeURIComponent(W().id)}/columns`,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({id:'col-'+uid(),name,type,options:[],required:false,position:columns().length,visible:true})});W().columns.push({...column,options:[],required:column.required,visible:column.visible});mapping[index]=column.id;save();closeDlg();renderMapping()}catch(e){toast(e.message)}};
  }
  const keySelection=new Set();
  async function runPreview(){
    const button=$('p4PreviewButton'),label=button?.textContent;if(button){button.disabled=true;button.textContent=UI_LANG==='en'?'Checking changes…':'差分を確認中…'}
    try {const body=new FormData();body.append('file',file);body.append('options',JSON.stringify(commonOptions()));preview=await request(api(W().id,'preview'),{method:'POST',body});renderPreview();stage(5);}
    catch(e){$('p4Preview').innerHTML=`<div class="notice error" role="alert">${esc(e.message)}</div>`;}
    finally{if(button){button.disabled=false;button.textContent=label}}
  }
  function renderPreview(){
    const p=preview;if(!p)return;const cards=[['読込行',p.rowCount],['新規',p.insertCount],['更新',p.updateCount],['変更なし',p.unchangedCount],['重複',p.duplicateCount],['エラー',p.errorCount],['スキップ',p.skipCount]];
    const diffs=(p.changes||[]).filter(x=>x.action==='update').slice(0,100).flatMap(x=>Object.keys(x.values||{}).filter(k=>JSON.stringify(x.before?.[k])!==JSON.stringify(x.values[k])).map(k=>{const c=columns().find(c=>c.id===k);return `<tr><td>${esc(x.taskId)}</td><td>${esc(c?.name||k)}</td><td>${esc(x.before?.[k]??'')}</td><td>${esc(x.values[k]??'')}</td></tr>`})).join('');
    const errors=(p.errors||[]).map(e=>`<tr><td>${e.row}</td><td>${esc(e.column)}</td><td>${esc(e.value)}</td><td>${esc(e.reason)}</td></tr>`).join('');
    $('p4Preview').innerHTML=`<div class="metric-grid">${cards.map(([n,v])=>`<div class="card"><small>${n}</small><h3>${v}</h3></div>`).join('')}</div><div class="notice">対象ワークスペース：${esc(W().name)} · ファイル：${esc(p.fileName)}</div>
      ${diffs?`<h3>更新差分</h3><div class="table-wrap"><table><thead><tr><th>タスクID</th><th>項目</th><th>更新前</th><th>更新後</th></tr></thead><tbody>${diffs}</tbody></table></div>`:''}
      ${errors?`<h3>エラー一覧</h3><div class="table-wrap"><table><thead><tr><th>行</th><th>列</th><th>値</th><th>理由</th></tr></thead><tbody>${errors}</tbody></table></div><button id="p4Errors">エラーCSVを保存</button>`:''}
      <button class="primary" id="p4Execute" ${p.errorCount&&!commonOptions().continueOnError?'disabled':''}>確認して取込を実行</button><button id="p4Cancel">取込をキャンセル</button>`;
    if($('p4Errors'))$('p4Errors').onclick=()=>downloadBlob('\uFEFF行,列,入力値,理由\r\n'+(p.errors||[]).map(e=>[e.row,e.column,e.value,e.reason].map(csvCell).join(',')).join('\r\n'),'import-errors.csv','text/csv;charset=utf-8');
    $('p4Execute').onclick=executeImport;$('p4Cancel').onclick=()=>{$('p4Preview').innerHTML='';preview=null};
    localize($('p4Preview'));
  }
  async function executeImport(){if(!preview)return;const button=$('p4Execute');button.disabled=true;button.textContent=UI_LANG==='en'?'Importing…':'取込中…';stage(6);try{const body=new FormData();body.append('file',file);body.append('options',JSON.stringify(commonOptions()));const result=await request(api(W().id,'execute'),{method:'POST',body});
      const tasks=await request(`/api/workspaces/${encodeURIComponent(W().id)}/tasks`);W().tasks=tasks;window.TaskMailPersistence?.refreshTasks(W().id,tasks);render();const message=`取込完了：新規 ${result.inserted}、更新 ${result.updated}、変更なし ${result.unchanged}`;toast(message);if($('p4Result'))$('p4Result').innerHTML=`<div class="notice" role="status">${esc(message)}</div>`;stage(7);loadHistory();
    }catch(e){button.disabled=false;button.textContent='確認して取込を実行';stage(5);$('p4Preview').insertAdjacentHTML('afterbegin',`<div class="notice error" role="alert">${esc(e.message)}</div>`)} }
  async function loadProfiles(){try{profiles=await request(api(W().id,'profiles'));$('p4Profiles').innerHTML=profiles.map(p=>`<div class="listrow"><b>${esc(p.name)}</b><div class="row"><button data-load="${esc(p.id)}">再利用</button><button data-rename="${esc(p.id)}">名称変更</button><button data-delete="${esc(p.id)}">削除</button></div></div>`).join('')||'<p class="muted">保存済み設定はありません。</p>';document.querySelectorAll('[data-load]').forEach(b=>b.onclick=()=>{if(!inspected){toast('先に対象ファイルを解析してください');return}const p=profiles.find(x=>x.id===b.dataset.load),saved=JSON.parse(p.mappingJson),savedFields=saved.fields||saved,savedHeaders=JSON.parse(p.sourceHeadersJson);mapping={};headers().forEach((h,i)=>{const oldIndex=savedHeaders.findIndex(old=>old===h);if(oldIndex>=0&&savedFields[oldIndex])mapping[i]=savedFields[oldIndex]});keySelection.clear();(saved.keys||[]).forEach(k=>keySelection.add(k));renderMapping()});document.querySelectorAll('[data-rename]').forEach(b=>b.onclick=()=>renameProfile(b.dataset.rename));document.querySelectorAll('[data-delete]').forEach(b=>b.onclick=()=>deleteProfile(b.dataset.delete));localize($('p4Profiles'))}catch(e){$('p4Profiles').textContent=e.message}}
  async function saveProfile(id,nameOverride){try{const name=(nameOverride||$('p4ProfileName').value).trim();if(!inspected||!name)throw Error('ファイル解析後に設定名を入力してください');await request(api(W().id,'profiles'),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({id,name,headers:JSON.stringify(headers()),mapping:JSON.stringify({fields:mapping,keys:[...keySelection]})})});$('p4ProfileName').value='';loadProfiles()}catch(e){toast(e.message)}}
  async function renameProfile(id){const p=profiles.find(x=>x.id===id),name=prompt('新しい設定名',p?.name||'');if(!name)return;try{await request(api(W().id,'profiles'),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({id,name,headers:p.sourceHeadersJson,mapping:p.mappingJson})});loadProfiles()}catch(e){toast(e.message)}}
  async function deleteProfile(id){if(!confirm('このマッピング設定を削除しますか？'))return;try{await request(api(W().id,`profiles/${id}`),{method:'DELETE'});loadProfiles()}catch(e){toast(e.message)}}
  async function loadHistory(){try{const rows=await request(api(W().id,'history'));$('p4History').innerHTML=rows.map(h=>`<div class="listrow"><div><b>${esc(h.fileName)}</b><div class="muted">${esc(h.importedAt)} · ${esc(h.importMode)} · ${esc(h.result)}</div></div><span>新規 ${h.insertedCount} / 更新 ${h.updatedCount} / エラー ${h.errorCount}</span></div>`).join('')||'<p class="muted">取込履歴はありません。</p>';localize($('p4History'))}catch(e){$('p4History').textContent=e.message}}
  async function exportFile(format){const all=$('p4AllColumns').checked,scope=$('p4ExportScope').value,term=$('p4ExportValue').value.trim();let url=`export?format=${format}&allColumns=${all}`;
    if(scope==='ids'){if(!term){toast('タスクIDを入力してください');return}term.split(',').map(x=>x.trim()).filter(Boolean).forEach(id=>url+=`&ids=${encodeURIComponent(id)}`)}
    if(scope==='search'&&term){const matches=W().tasks.filter(t=>t.id.toLowerCase().includes(term.toLowerCase())||Object.values(t.values||{}).some(v=>String(v??'').toLowerCase().includes(term.toLowerCase()))).map(t=>t.id);url+='&ids='+matches.map(encodeURIComponent).join('&ids=')}
    await download(api(W().id,url),null,`TaskMail_${W().id}.${format}`)}
  async function download(url,query,name){try{const res=await fetch(query?url+query:url);if(!res.ok)throw Error(await res.text());const blob=await res.blob();downloadBlob(blob,name||url.split('/').pop().split('?')[0],'application/octet-stream')}catch(e){toast(e.message)}}
  function downloadBlob(blob,name,type){const b=blob instanceof Blob?blob:new Blob([blob],{type});const a=document.createElement('a');a.href=URL.createObjectURL(b);a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(a.href),1000)}
  const csvCell=s=>{let value=String(s??'');if(/^[\s]*[=+@-]/.test(value))value="'"+value;return '"'+value.replace(/"/g,'""')+'"'};
  window.imports=imports;
})();
