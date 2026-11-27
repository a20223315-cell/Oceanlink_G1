document.addEventListener('DOMContentLoaded',()=>{
 const all=(s,r=document)=>[...r.querySelectorAll(s)];
 all('.sidebar nav a').forEach(a=>{const target=new URL(a.href),current=new URL(location.href);a.classList.toggle('active',target.pathname===current.pathname&&['vista'].every(key=>(target.searchParams.get(key)||'')===(current.searchParams.get(key)||'')));});
 if(document.querySelector('.session-data .role')?.textContent.trim()==='Supervisor'){
  const back=document.querySelector('.back-row a');const route=location.pathname.split('/').pop();const views={SegmentoServlet:'capacidad',IncidenciaServlet:'incidencias',MantenimientoServlet:'mantenimientos'};
  if(back&&views[route]){back.href='ConsultaServlet?vista='+views[route]+'&menu=sup';back.textContent='← Volver a '+({capacidad:'red y capacidad',incidencias:'incidencias',mantenimientos:'mantenimientos'}[views[route]]);}
 }
 all('[data-initials]').forEach(e=>e.textContent=e.textContent.trim().split(/\s+/).slice(0,2).map(s=>s[0]).join(''));
 all('[data-profile-date]').forEach(el=>{const date=new Date(el.textContent.trim()+'T00:00:00');if(!Number.isNaN(date.getTime()))el.textContent=new Intl.DateTimeFormat('es-PE',{day:'2-digit',month:'2-digit',year:'numeric'}).format(date);});
 const modal=document.querySelector('#mi-perfil');let previous;
 const close=()=>{modal.hidden=true;modal.classList.remove('is-open');document.body.classList.remove('modal-open');modal.dispatchEvent(new Event('profile-closed'));previous?.focus();};
 all('[data-profile-open]').forEach(b=>b.addEventListener('click',()=>{previous=b;modal.hidden=false;modal.classList.add('is-open');document.body.classList.add('modal-open');modal.querySelector('.modal-close').focus();}));
 all('[data-profile-close]').forEach(b=>b.addEventListener('click',close));
 document.addEventListener('keydown',e=>{if(modal.hidden)return;if(e.key==='Escape')close();if(e.key==='Tab'){const items=all('button,input,select,textarea,a[href]',modal).filter(x=>x.getClientRects().length&&!x.classList.contains('modal-background'));if(e.shiftKey&&document.activeElement===items[0]){e.preventDefault();items.at(-1).focus();}else if(!e.shiftKey&&document.activeElement===items.at(-1)){e.preventDefault();items[0].focus();}}});
 const showToast=(message,type='error')=>window.OceanLinkNotify(message,type);
 window.OceanLinkToast=showToast;
 const confirmContact=(phone,correo)=>new Promise(resolve=>{
 const dialog=document.createElement('div');dialog.className='modal is-open profile-save-confirm';
 dialog.innerHTML='<button class="modal-background" type="button" aria-label="Volver"></button><div class="modal-box confirm-box" role="alertdialog" aria-modal="true" aria-labelledby="contact-confirm-title"><div class="confirm-icon"><i class="fa-solid fa-circle-question"></i></div><div class="confirm-copy"><h2 id="contact-confirm-title">Guardar datos de contacto</h2><p></p></div><div class="confirm-actions"><button type="button" class="danger-button" data-back>Cancelar</button><button type="button" class="primary-button" data-save>Confirmar</button></div></div>';
 dialog.querySelector('p').textContent='Celular: '+phone+'. Correo personal: '+(correo||'Sin registrar')+'.';document.body.append(dialog);
 const previous=document.activeElement;const finish=result=>{document.removeEventListener('keydown',keys,true);dialog.remove();previous?.focus();resolve(result);};
 const keys=event=>{if(event.key==='Escape'){event.preventDefault();event.stopImmediatePropagation();finish(false);}if(event.key==='Tab'){event.preventDefault();event.stopImmediatePropagation();const buttons=[dialog.querySelector('[data-back]'),dialog.querySelector('[data-save]')];buttons[document.activeElement===buttons[0]?1:0].focus();}};
 document.addEventListener('keydown',keys,true);dialog.querySelector('[data-back]').onclick=()=>finish(false);dialog.querySelector('.modal-background').onclick=()=>finish(false);dialog.querySelector('[data-save]').onclick=()=>finish(true);dialog.querySelector('[data-back]').focus();
 });
 document.querySelector('[data-profile-form]')?.addEventListener('submit',async e=>{e.preventDefault();const form=e.currentTarget,status=document.querySelector('[data-profile-status]');const prefix=form.telefonoRegion.selectedOptions[0]?.dataset.prefix||'';if(form.dataset.saving)return;form.dataset.saving='true';try{if(!await confirmContact(prefix+' '+form.telefono.value,document.querySelector('[data-profile-email-input]').value.trim()))return;const response=await fetch(form.action,{method:'POST',body:new URLSearchParams(new FormData(form))});if(response.redirected&&new URL(response.url).pathname.endsWith('/LoginServlet')){location.assign(response.url);return;}const message=await response.text();showToast(message,response.ok?'success':'error');if(response.ok){document.querySelector('[data-profile-phone-local]').textContent=form.telefono.value.replace(/\D/g,'')||'Sin registrar';document.querySelector('[data-profile-phone-prefix]').textContent=prefix;const flag=document.querySelector('[data-profile-phone-flag]');flag.src=flag.src.replace(/[^/]+[.]svg$/,form.telefonoRegion.value.toLowerCase()+'.svg');flag.alt=form.telefonoRegion.value;const personal=document.querySelector('[data-profile-email-input]');document.querySelector('[data-profile-email]').textContent=personal.value.trim().toLowerCase()||'Sin registrar';personal.value=personal.value.trim().toLowerCase();form.dispatchEvent(new Event('profile-saved'));}}catch{showToast('No se pudo guardar. Inténtalo nuevamente.','error');}finally{delete form.dataset.saving;}});
 all('.history-tab').forEach(b=>b.addEventListener('click',()=>{all('.history-tab').forEach(t=>{t.classList.toggle('active',t===b);t.setAttribute('aria-selected',String(t===b));});all('.history-tab-panel').forEach(p=>p.classList.toggle('active',p.dataset.historyPanel===b.dataset.historyTab));}));
 const initialTab=all('.history-tab').find(t=>t.dataset.historyTab===location.hash.slice(1));initialTab?.click();
 all('.filter-panel').filter(p=>!p.closest('form')&&!p.classList.contains('history-global-filters')).forEach(panel=>{
  const article=panel.closest('article'),table=article?.querySelector('table')||panel.parentElement.querySelector('table');if(!table)return;
  const controls=all('input,select',panel);const filter=()=>{const dates=controls.filter(c=>c.type==='date');if(dates.length===2&&dates[0].value&&dates[1].value&&dates[0].value>dates[1].value){window.OceanLinkToast?.('La fecha desde debe ser anterior o igual a la fecha hasta.');return;}
   all('tbody tr',table).forEach(row=>{
    const text=row.textContent.toLocaleLowerCase('es');row.dataset.portalMatch=String(controls.every(c=>{
     const value=c.value.trim().toLocaleLowerCase('es');if(!value||/^(todos|todas|toda la red)$/.test(value))return true;
     if(c.type==='date'){const dates=text.match(/\d{2}\/\d{2}\/\d{4}/g)||[];return dates.some(d=>{const [day,month,year]=d.split('/');const iso=`${year}-${month}-${day}`;return /desde|inicial/i.test(c.previousElementSibling?.textContent||'')?iso>=value:iso<=value;});}
     if(/^\d+$/.test(value)){const code=row.cells[0]?.textContent.trim()||'';const suffix=code.match(/-(\d+)$/);return Boolean(suffix)&&Number(suffix[1])===Number(value);}return text.includes(value.replace(/\s*\(.*$/,''));
    }));
   });table._refresh?.();
  };
  panel.querySelector('.filter-submit,.primary-button')?.addEventListener('click',filter);
 });

});
