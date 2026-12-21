'use strict';
(() => {
  const view=document.getElementById('view');
  if(!view)return;
  const localized=(ja,en)=>{
    const element=document.createElement('span');
    element.dataset.phase10Ja=ja;element.dataset.phase10En=en;
    element.textContent=document.documentElement.lang==='en'?en:ja;
    return element;
  };
  const updateLabels=()=>view.querySelectorAll('[data-phase10-ja]').forEach(element=>{
    const text=document.documentElement.lang==='en'?element.dataset.phase10En:element.dataset.phase10Ja;
    if(element.textContent!==text)element.textContent=text;
  });
  const enhanceCompose=()=>{
    const generated=view.querySelector('#p5_generated');
    if(!generated||view.querySelector('.compose-layout'))return;
    view.querySelectorAll('.p5_task').forEach(input=>{
      const cells=input.closest('tr')?.cells;
      input.setAttribute('aria-label',`${cells?.[1]?.textContent?.trim()||''} ${cells?.[2]?.textContent?.trim()||''}`.trim());
    });
    const card=generated.closest('.card.stack'),fields=card?.querySelector('.fieldgrid'),button=card?.querySelector('#p5_generate');
    if(!card||!fields||!button)return;
    const layout=document.createElement('div');layout.className='compose-layout';
    const settings=document.createElement('div');settings.className='compose-settings stack';
    const preview=document.createElement('section');preview.className='compose-preview stack';
    const heading=document.createElement('h3');heading.append(localized('下書きプレビュー','Draft preview'));
    const hint=document.createElement('p');hint.className='muted';hint.append(localized('宛先・テンプレート・タスクを選び、プレビューを生成してください。','Choose a recipient, template and tasks, then generate a preview.'));
    settings.append(fields,button);preview.append(heading,hint,generated);layout.append(settings,preview);card.append(layout);
    const refresh=()=>{hint.hidden=generated.children.length>0};
    new MutationObserver(refresh).observe(generated,{childList:true});refresh();
  };
  const enhanceRules=()=>{
    const trigger=view.querySelector('#p7Trigger');
    if(!trigger||view.querySelector('.automation-flow-label'))return;
    const section=trigger.closest('section.card');
    const groups=section?[...section.querySelectorAll('.grid.three')]:[];
    if(groups.length<3)return;
    [['01','実行契機 · Trigger','Trigger'],['02','実行条件 · Condition','Condition'],['03','実行処理 · Action','Action']].forEach(([number,ja,en],index)=>{
      const heading=document.createElement('h3');heading.className='automation-flow-label';
      const count=document.createElement('span');count.textContent=number;
      heading.append(count,localized(ja,en));groups[index].before(heading);
    });
  };
  const enhance=()=>{enhanceCompose();enhanceRules();updateLabels()};
  new MutationObserver(enhance).observe(view,{childList:true});
  document.getElementById('uiLang')?.addEventListener('change',()=>setTimeout(updateLabels,0));
  enhance();
})();
