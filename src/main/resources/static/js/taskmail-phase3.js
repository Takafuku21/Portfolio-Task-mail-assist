/* Phase 3 additions keep the v2.8 renderers and stable column IDs. */
(() => {
  Object.assign(TYPES, {datetime:'日時', multiselect:'複数選択'});
  Object.assign(JA_EN, {'日時':'Date and time','複数選択':'Multiple choice','詳細':'Details','複製':'Duplicate',
    '一括削除':'Delete selected','一括ステータス更新':'Update selected status','期限超過':'Overdue',
    '期限間近':'Due soon','ワークスペースを削除':'Delete workspace','一覧に表示':'Show in list',
    '一覧非表示':'Hidden in list','昇順':'Ascending','降順':'Descending','並べ替え':'Sort'});
  let sortColumn='', sortDirection='asc';
  const oldVisible=visible;
  visible=function(){
    const rows=oldVisible();
    if(sortColumn){rows.sort((a,b)=>{
      const av=a.values[sortColumn],bv=b.values[sortColumn];
      const diff=typeof av==='number'&&typeof bv==='number'?av-bv:
        String(av??'').localeCompare(String(bv??''),UI_LANG,{numeric:true});
      return (sortDirection==='desc'?-diff:diff)||a.id.localeCompare(b.id);
    })}return rows;
  };
  const oldInput=inputFor;
  inputFor=function(c,v){
    if(c.type==='datetime')return field('v_'+c.id,c.name,v||'','datetime-local');
    if(c.type==='multiselect')return `<div><label for="v_${E(c.id)}">${E(c.name)}</label><select id="v_${E(c.id)}" multiple size="${Math.min(6,Math.max(2,c.options.length))}">${c.options.map(x=>`<option value="${E(x)}" ${(Array.isArray(v)?v:[]).includes(x)?'selected':''}>${E(x)}</option>`).join('')}</select></div>`;
    return oldInput(c,v);
  };
  const oldRead=readTaskValues;
  readTaskValues=function(){const values=oldRead();for(const c of W().columns.filter(c=>c.type==='multiselect'))
    values[c.id]=[...$('v_'+c.id).selectedOptions].map(o=>o.value);return values};
  const oldValid=validValue;
  validValue=function(c,v){
    if(c.type==='multiselect'){
      if(!Array.isArray(v)||v.some(x=>!c.options.includes(x))||(c.required&&!v.length))throw Error(c.name+' の選択肢を確認してください');
      return;
    }
    if(c.type==='datetime'){
      if(c.required&&!v)throw Error(c.name+' は必須です');
      if(v&&(!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(v)||Number.isNaN(Date.parse(v))))throw Error(c.name+' は有効な日時です');
      return;
    }
    oldValid(c,v);
  };
  const oldDisplay=display;
  display=function(c,v){return c?.type==='multiselect'&&Array.isArray(v)?v.join(' / ')||'—':oldDisplay(c,v)};
  const oldTasks=tasks;
  tasks=function(){
    oldTasks();
    const w=W(), rows=visible(), toolbar=document.createElement('div');
    toolbar.className='tm-task-secondary';
    toolbar.style.flexWrap='nowrap';
    const status=w.columns.find(c=>c.id==='status'&&c.type==='select')||w.columns.find(c=>c.type==='select'&&/状態|status/i.test(c.name));
    toolbar.innerHTML=`<label for="taskSort">並べ替え</label><select id="taskSort"><option value="">登録順</option>${w.columns.map(c=>`<option value="${E(c.id)}" ${sortColumn===c.id?'selected':''}>${E(c.name)}</option>`).join('')}</select><select id="taskSortDirection"><option value="asc" ${sortDirection==='asc'?'selected':''}>昇順</option><option value="desc" ${sortDirection==='desc'?'selected':''}>降順</option></select><button class="smallbtn" id="bulkDelete" ${selected.size?'':'disabled'}>一括削除</button>${status?`<select id="bulkStatusValue"><option value="">状態を選択</option>${status.options.map(x=>`<option value="${E(x)}">${E(x)}</option>`).join('')}</select><button class="smallbtn" id="bulkStatus" ${selected.size?'':'disabled'}>一括ステータス更新</button>`:''}`;
    const head=$('view').querySelector('.card > .head');
    const searchToolbar=$('view').querySelector('.toolbar');
    const actionRow=head?.querySelector(':scope > .row');
    if(head&&searchToolbar&&toolbar){
      searchToolbar.className='tm-task-search';
      const tools=document.createElement('div');
      tools.className='tm-task-tools';
      tools.append(searchToolbar,toolbar);
      if(actionRow)tools.append(actionRow);
      head.append(tools);
    }
    $('taskSort').onchange=e=>{sortColumn=e.target.value;tasks()};
    $('taskSortDirection').onchange=e=>{sortDirection=e.target.value;tasks()};
    $('bulkDelete').onclick=async()=>{
      const ids=[...selected];if(!confirm(`${ids.length}件のタスクを削除しますか？`))return;
      try{await TaskMailPersistence.bulkDelete(w.id,ids);w.tasks=w.tasks.filter(t=>!selected.has(t.id));selected.clear();change();tasks()}
      catch(e){toast('DBへの一括削除に失敗しました。')}
    };
    if(status)$('bulkStatus').onclick=async()=>{
      const value=$('bulkStatusValue').value,ids=[...selected];if(!value)return toast('状態を選択してください');
      try{await TaskMailPersistence.bulkStatus(w.id,ids,status.id,value);w.tasks.filter(t=>selected.has(t.id)).forEach(t=>t.values[status.id]=value);change();tasks()}
      catch(e){toast('DBへの一括更新に失敗しました。')}
    };
    w.columns.forEach((c,i)=>{if(c.visible!==false)return;
      $('view').querySelectorAll(`.desktop tr > :nth-child(${i+3})`).forEach(el=>el.hidden=true);
      $('view').querySelectorAll('.mobiletasks > .card').forEach(card=>{const row=card.querySelectorAll(':scope > .row')[i+1];if(row)row.hidden=true});
      $('view').querySelectorAll(`[data-filter="${CSS.escape(c.id)}"]`).forEach(el=>el.hidden=true);
    });
    $('view').querySelectorAll('[data-task]').forEach(button=>{if(button.dataset.task==='new')return;
      const detail=document.createElement('button');detail.className='smallbtn';detail.textContent='詳細';detail.dataset.phase3Detail=button.dataset.task;button.after(detail);
      const copy=document.createElement('button');copy.className='smallbtn';copy.textContent='複製';copy.dataset.phase3Duplicate=button.dataset.task;detail.after(copy);
    });
    const due=w.columns.find(c=>c.type==='date'&&/due|期限|納期/i.test(c.id+' '+c.name));
    if(due){const today=new Date();today.setHours(0,0,0,0);for(const t of rows){const value=t.values[due.id];if(!value||status&&/^(完了|done|completed)$/i.test(t.values[status.id]||''))continue;
      const days=Math.round((new Date(value+'T00:00:00')-today)/86400000);const label=days<0?'期限超過':days<=3?'期限間近':'';
      if(!label)continue;const cells=$('view').querySelectorAll(`[data-task="${CSS.escape(t.id)}"]`);
      cells.forEach(button=>{const tag=document.createElement('span');tag.className='pill';tag.textContent=label;button.after(tag)});
    }}
    applyLocale();
  };
  document.addEventListener('click',e=>{const button=e.target.closest('[data-phase3-detail],[data-phase3-duplicate]');if(!button)return;
    const id=button.dataset.phase3Detail||button.dataset.phase3Duplicate,t=R(id);if(!t)return;
    if(button.dataset.phase3Duplicate){editTask('new',{...t.values});return}
    dialog(`<div class="head"><h2>${E(titleOf(t))}</h2><button data-close>閉じる</button></div><p class="muted">ID: ${E(t.id)}</p>${W().columns.map(c=>`<div class="listrow"><b>${E(c.name)}</b><span>${E(display(c,t.values[c.id]))}</span></div>`).join('')}<button class="primary" data-close>閉じる</button>`);
    applyLocale();
  });
  const oldColEditor=colEditor;
  colEditor=function(id){
    const before=new Set(W().columns.map(c=>c.id));oldColEditor(id);
    const form=$('colForm'),checkbox=document.createElement('label');checkbox.className='inline';
    checkbox.innerHTML=`<input type="checkbox" id="colVisible" ${F(id)?.visible===false?'':'checked'}>一覧に表示`;
    $('colRequired').parentElement.after(checkbox);
    $('colType').onchange=()=>{$('optionsBlock').hidden=!['select','multiselect'].includes(val('colType'))};$('colType').onchange();
    const submit=form.onsubmit;form.onsubmit=e=>{
      const opts=[...new Set(val('colOptions').split('\n').map(x=>x.trim()).filter(Boolean))];
      if($('colRequired').checked&&W().tasks.some(t=>id==='new'||t.values[id]==null||t.values[id]===''||Array.isArray(t.values[id])&&!t.values[id].length)){
        e.preventDefault();return error('colError',Error('既存タスクの未入力値を埋めてから必須にしてください'));
      }
      if(val('colType')==='multiselect'&&(!opts.length||W().tasks.some(t=>Array.isArray(t.values[id])&&t.values[id].some(x=>!opts.includes(x))))){e.preventDefault();return error('colError',Error('使用中の選択肢を保持してください'))}
      const visible=$('colVisible').checked;submit(e);if($('dlg').open)return;
      const column=id==='new'?W().columns.find(c=>!before.has(c.id)):F(id);if(column){column.visible=visible;if(column.type==='multiselect')column.options=opts;change();render()}
    };
    if($('deleteCol')){const del=$('deleteCol').onclick;$('deleteCol').onclick=async()=>{
      const workspace=W(), oldColumns=[...workspace.columns], oldValues=workspace.tasks.map(task=>[task,{...task.values}]);
      del();if(F(id))return;
      try{await TaskMailPersistence.deleteColumn(workspace.id,id)}
      catch(e){workspace.columns=oldColumns;oldValues.forEach(([task,values])=>task.values=values);change();render();toast('DBへの列削除に失敗したため、変更を戻しました。')}
    }};
  };
  const oldSetup=setup;
  setup=function(){oldSetup();const settings=$('saveWs').parentElement,button=document.createElement('button');
    button.className='danger';button.textContent='ワークスペースを削除';button.disabled=db.workspaces.length<2;settings.append(button);
    button.onclick=async()=>{const w=W();if(!confirm(`「${w.name}」とタスク${w.tasks.length}件、列、連絡先、テンプレートを削除しますか？`))return;
      try{await TaskMailPersistence.deleteWorkspace(w.id);db.workspaces=db.workspaces.filter(x=>x.id!==w.id);db.active=db.workspaces[0].id;selected.clear();filters={};query='';change();show('home')}
      catch(e){toast('ワークスペースの削除に失敗しました。')}
    };applyLocale();
  };
  document.documentElement.dataset.phase3Ready='true';
  render();
})();
