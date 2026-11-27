document.addEventListener('DOMContentLoaded',()=>{
 'use strict';
 const csrf=document.querySelector('meta[name="csrf-acceso"]')?.content;
 const token=form=>{if(csrf&&form.method.toLowerCase()==='post'&&!form.querySelector('[name=csrf]')){const hidden=document.createElement('input');hidden.type='hidden';hidden.name='csrf';hidden.value=csrf;form.append(hidden);}};
 document.querySelectorAll('form').forEach(token);
 new MutationObserver(records=>records.forEach(record=>record.addedNodes.forEach(node=>{if(node.nodeType!==1)return;if(node.matches('form'))token(node);node.querySelectorAll?.('form').forEach(token);})) ).observe(document.body,{childList:true,subtree:true});
 let pending=false;
 document.addEventListener('submit',event=>{
  const form=event.target;if(!(form instanceof HTMLFormElement))return;
  const operation=form.querySelector('input[name=action]')?.value;
  const deactivating=new URL(form.action,location.href).pathname.endsWith('/EstadoUsuarioServlet')&&form.querySelector('[name=estado]')?.value==='0';
  if(operation!=='borrar'&&!deactivating)return;
  event.preventDefault();event.stopImmediatePropagation();if(pending)return;pending=true;token(form);
  const title=form.querySelector('button[title]')?.title|| (deactivating?'Desactivar cuenta':'Retirar registro');
  const modal=document.createElement('dialog');modal.className='maintenance-dialog';
  const header=document.createElement('div');header.className='modal-header';const h=document.createElement('h2');h.textContent=title;header.append(h);
  const body=document.createElement('div');body.className='modal-body';const info=document.createElement('p');info.textContent='El registro y sus antecedentes se conservarán. Indica el motivo de esta operación.';
  const label=document.createElement('label');label.className='reason-field';label.textContent='Motivo';const field=document.createElement('textarea');field.required=true;field.rows=4;field.maxLength=2000;field.placeholder='Describe por qué se retira este registro.';label.append(field);
  const error=document.createElement('p');error.setAttribute('role','alert');const actions=document.createElement('div');actions.className='form-actions';const back=document.createElement('button');back.type='button';back.className='secondary-button';back.textContent='Volver';const accept=document.createElement('button');accept.type='button';accept.className='primary-button';accept.textContent='Confirmar';actions.append(back,accept);body.append(info,label,error,actions);modal.append(header,body);document.body.append(modal);
  back.onclick=()=>modal.close();modal.addEventListener('close',()=>{pending=false;modal.remove();});
  accept.onclick=()=>{if(!field.value.trim()){error.textContent='Indica el motivo antes de confirmar.';field.focus();return;}let reason=form.querySelector('[name=motivo]');if(!reason){reason=document.createElement('input');reason.type='hidden';reason.name='motivo';form.append(reason);}reason.value=field.value.trim();accept.disabled=true;HTMLFormElement.prototype.submit.call(form);};modal.showModal();field.focus();
 },true);
 const success=sessionStorage.getItem('oceanlink:success');if(success){sessionStorage.removeItem('oceanlink:success');const message=document.createElement('p');message.className='crud-message crud-success';message.setAttribute('role','status');message.textContent=success;document.querySelector('.page-heading')?.after(message);}
 document.querySelectorAll('[data-report-excel]:not([data-report-snapshot])').forEach(link=>{const url=new URL(location.href);url.searchParams.set('formato','xlsx');url.searchParams.delete('pdf');link.href=url.href;});
  
 if(/\/(Estacion|Segmento)Servlet$/.test(location.pathname)){
  const select=document.querySelector('#estadoFiltro');if(select&&!Array.from(select.options).some(o=>o.value==='0'))select.add(new Option('Inactivos','0'));
  if(select)window.OceanLinkControls?.refreshSelect(select);
 }
 document.querySelectorAll('form[action*="AccesoServlet"]').forEach(form=>form.addEventListener('submit',()=>{form.querySelector('button[type=submit]')?.setAttribute('disabled','');}));
});

document.addEventListener('DOMContentLoaded',()=>{
 const key=url=>'oceanlink:return:'+url.pathname+':'+(url.searchParams.get('action')||'')+':'+(url.searchParams.get('id')||'');
 try{const source=sessionStorage.getItem(key(new URL(location.href)));if(source){const url=new URL(source,location.href);if(url.origin===location.origin)document.querySelectorAll('.back-row a').forEach(a=>a.href=url.href);}}catch{}
 document.addEventListener('click',event=>{const a=event.target.closest('a[href]');if(!a||a.closest('.back-row'))return;const url=new URL(a.href,location.href);if(url.origin!==location.origin||!url.searchParams.has('id'))return;try{sessionStorage.setItem(key(url),location.href);}catch{}});
 document.querySelectorAll('form[data-workflow="solicitud"]').forEach(form=>{const state=form.querySelector('[name=estado]'),note=form.querySelector('[name=observacion]');const sync=()=>{if(note)note.required=['RECHAZADA','PENDIENTE_CAPACIDAD'].includes(state?.value);};state?.addEventListener('change',sync);sync();});
});
document.addEventListener('DOMContentLoaded',()=>{
 const form=document.querySelector('form[data-workflow="solicitud"]');
 if(form&&['APROBADA','PROVISIONADA'].includes(form.dataset.currentState)){
  ['clienteId','origenId','destinoId','ruta'].forEach(name=>{const select=form.querySelector('[name="'+name+'"]');if(!select)return;const hidden=document.createElement('input');hidden.type='hidden';hidden.name=name;hidden.value=select.value;form.append(hidden);select.disabled=true;window.OceanLinkControls?.refreshSelect(select);});
  const amount=form.querySelector('[name=capacidad]');if(amount)amount.readOnly=true;
 }
});
document.addEventListener('DOMContentLoaded',()=>{
 const filterKey='oceanlink:filters:'+location.pathname+location.search;
 const controls=()=>[...document.querySelectorAll('.filter-panel input:not([type=hidden]),.filter-panel select')];
 const save=()=>{try{sessionStorage.setItem(filterKey,JSON.stringify(controls().map(c=>({id:c.id,name:c.name,value:c.value}))));}catch{}};
 document.addEventListener('click',e=>{if(e.target.closest('a[href]'))save();},true);
 window.addEventListener('pagehide',save);
 if(document.referrer&&new URL(document.referrer).origin===location.origin){try{const saved=JSON.parse(sessionStorage.getItem(filterKey)||'null');if(saved){for(const item of saved){const c=controls().find(c=>item.id?c.id===item.id:c.name===item.name);if(c){c.value=item.value;c._syncDateDisplay?.();if(c.tagName==='SELECT')window.OceanLinkControls?.refreshSelect(c);c.dispatchEvent(new Event('input',{bubbles:true}));}}document.querySelectorAll('.filter-panel:not(form) .filter-submit').forEach(b=>b.click());}}catch{}}
});
document.addEventListener('DOMContentLoaded',()=>{
 document.querySelectorAll('form[method=post]').forEach(form=>{
  let source=location.href;
  try{if(parent!==window)source=parent.location.href;else {const u=new URL(location.href);source=sessionStorage.getItem('oceanlink:return:'+u.pathname+':'+(u.searchParams.get('action')||'')+':'+(u.searchParams.get('id')||''))||source;}}catch{}
  const url=new URL(source,location.href);if(url.origin!==location.origin)return;
  const input=document.createElement('input');input.type='hidden';input.name='retorno';input.value=url.pathname+url.search;form.append(input);
 });
});
document.addEventListener('DOMContentLoaded',()=>{
 const isReports=location.pathname.endsWith('/ConsultaServlet')&&new URLSearchParams(location.search).get('vista')==='reportes';
 const key='oceanlink:reportCriteria';
 if(isReports){const form=document.querySelector('form[action*="ReporteServlet"]');if(form){try{const saved=JSON.parse(sessionStorage.getItem(key)||'null');if(saved)for(const [name,value] of Object.entries(saved)){const c=form.elements.namedItem(name);if(c){c.value=value;c._syncDateDisplay?.();if(c.tagName==='SELECT')window.OceanLinkControls?.refreshSelect(c);}}}catch{}form.addEventListener('submit',()=>{try{sessionStorage.setItem(key,JSON.stringify(Object.fromEntries(new FormData(form))));}catch{}});}}
});