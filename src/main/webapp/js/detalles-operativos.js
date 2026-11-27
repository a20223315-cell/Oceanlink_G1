document.addEventListener('DOMContentLoaded',()=>{
 document.querySelectorAll('.incident-timeline,.maintenance-timeline').forEach(timeline=>{
  const article=timeline.closest('article'),entries=[...timeline.children];if(!article||!entries.length)return;
  const dialog=document.createElement('dialog');dialog.className='log-dialog';dialog.setAttribute('aria-label','Bitácora completa');
  const header=document.createElement('div');header.className='modal-header';
  const title=document.createElement('h2');title.textContent='Bitácora completa ('+entries.length+')';
  const close=document.createElement('button');close.type='button';close.className='secondary-button';close.textContent='Cerrar';header.append(title,close);
  const body=document.createElement('div');body.className='log-dialog-body';
  const intro=document.createElement('p');intro.textContent='Todos los eventos, en orden cronológico.';body.append(intro);
  const summary=timeline.cloneNode(false);summary.classList.add('log-summary');entries.slice(-3).reverse().forEach(li=>summary.append(li.cloneNode(true)));
  timeline.replaceWith(summary);body.append(timeline);
  article.querySelectorAll('details').forEach(detail=>{
   const pres=detail.querySelectorAll('pre');if(pres.length===2){
    const parse=text=>new Map(text.split('\n').filter(l=>l.includes(':')).map(l=>{const i=l.indexOf(':');return [l.slice(0,i).trim(),l.slice(i+1).trim()];}));
    const before=parse(pres[0].textContent),after=parse(pres[1].textContent);const changes=document.createElement('ul');
    const normalize=v=>String(v||'').replace(/[\[\]\s]/g,'');
    after.forEach((value,key)=>{if(normalize(before.get(key))!==normalize(value)){const li=document.createElement('li');li.textContent=key+': '+(before.get(key)||'Sin registro')+' → '+value;changes.append(li);}});
    [...detail.children].filter(c=>c.tagName!=='SUMMARY').forEach(c=>c.remove());
    if(changes.children.length)detail.append(changes);else {const p=document.createElement('p');p.textContent='Sin cambios de valores; se conserva el registro de auditoría.';detail.append(p);}
   }body.append(detail);
  });
  dialog.append(header,body);document.body.append(dialog);
  const button=document.createElement('button');button.type='button';button.className='secondary-button log-open';button.textContent='Ver bitácora completa ('+entries.length+')';article.append(button);
  button.addEventListener('click',()=>dialog.showModal());close.addEventListener('click',()=>dialog.close());dialog.addEventListener('close',()=>button.focus());
 });
 document.querySelectorAll('[data-plan-mode]').forEach(select=>{
  const form=select.closest('form');const sync=()=>{const field=form.querySelector('[data-plan-date]');if(!field)return;const show=select.value==='fecha';field.hidden=!show;field.querySelectorAll('input,button').forEach(c=>{c.disabled=!show;if(c.tagName==='INPUT')c.required=show;});};select.addEventListener('change',sync);sync();
 });
 document.querySelectorAll('[data-early-start]').forEach(group=>{
  const sync=()=>{const planned=new Date(group.dataset.earlyStart);const early=!Number.isNaN(planned.getTime())&&planned>new Date();group.hidden=!early;group.querySelector('textarea').required=early;};sync();group.closest('dialog')?.addEventListener('toggle',sync);
 });
 const overview=document.querySelector('[data-account-overview]'),history=document.querySelector('[data-admin-history]');
 if(overview&&history){let opener;const show=active=>{history.hidden=!active;overview.hidden=active;if(parent!==window)parent.postMessage({type:'oceanlink-flow-title',title:active?'Historial administrativo':'Detalle de usuario'},location.origin);if(active)history.querySelector('button').focus();else opener?.focus();};
  document.querySelector('[data-admin-history-open]')?.addEventListener('click',e=>{opener=e.currentTarget;show(true);});history.querySelector('[data-admin-history-back]')?.addEventListener('click',()=>show(false));
 }
});
