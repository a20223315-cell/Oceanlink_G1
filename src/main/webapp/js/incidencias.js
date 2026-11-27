document.addEventListener('DOMContentLoaded',()=>{
 const form=document.querySelector('[data-incident-form]');
 if(form){
  const boxes=[...form.querySelectorAll('input[name=segmentos]')],search=form.querySelector('[data-segment-search]'),status=form.querySelector('[data-incident-impact-status]'),body=form.querySelector('[data-incident-impact-body]'),retry=form.querySelector('[data-impact-retry]');
  let generation=0,timer;
  const chosen=()=>boxes.filter(b=>b.checked),norm=s=>s.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
  const impact=async()=>{
   const current=++generation,selected=chosen();body.replaceChildren();retry.disabled=true;
   if(!selected.length){status.textContent='Seleccione segmentos para consultar el impacto.';retry.disabled=false;return;}
   status.textContent='Consultando servicios asociados...';
   try{const query=new URLSearchParams({tipo:'incidencia'});selected.forEach(b=>query.append('segmentos',b.value));const response=await fetch('ImpactoServlet?'+query,{cache:'no-store'});if(response.redirected||!response.ok)throw Error();const rows=await response.json();if(current!==generation)return;
    rows.forEach(values=>{const row=body.insertRow();values.forEach(v=>row.insertCell().textContent=v);});
    if(!rows.length){const cell=body.insertRow().insertCell();cell.colSpan=4;cell.textContent='No hay servicios activos asociados a los segmentos seleccionados.';}
    status.textContent=rows.length+' servicios asociados a los segmentos seleccionados.';
   }catch{if(current===generation)status.textContent='No se pudo consultar el impacto. Pulse Actualizar consulta para reintentar.';}
   finally{if(current===generation)retry.disabled=false;}
  };
  const update=()=>{
   const selected=chosen();form.querySelector('[data-segment-count]').textContent=selected.length+' segmentos seleccionados';
   const summary=form.querySelector('[data-segment-selected]');summary.replaceChildren();
   selected.forEach(b=>{const button=document.createElement('button');button.type='button';button.className='incident-chip';button.textContent=b.closest('label').textContent.trim()+' ×';button.setAttribute('aria-label','Quitar '+b.closest('label').textContent.trim());button.onclick=()=>{b.checked=false;update();};summary.append(button);});
   form.querySelector('[data-segment-error]').hidden=true;
   generation++;body.replaceChildren();status.textContent='Actualizando consulta...';clearTimeout(timer);timer=setTimeout(impact,200);
  };
  search.addEventListener('input',()=>{const q=norm(search.value);boxes.forEach(b=>b.closest('label').hidden=!norm(b.closest('label').textContent).includes(q));form.querySelector('[data-segment-empty]').hidden=boxes.some(b=>!b.closest('label').hidden);});
  boxes.forEach(b=>b.addEventListener('change',update));retry.addEventListener('click',()=>{clearTimeout(timer);impact();});
  form.addEventListener('submit',e=>{if(!chosen().length){e.preventDefault();form.querySelector('[data-segment-error]').hidden=false;search.focus();}});update();
 }

 document.querySelectorAll('[data-incident-dialog]').forEach(dialog=>{
  let opener;document.querySelector('[data-incident-open="'+dialog.dataset.incidentDialog+'"]').addEventListener('click',()=>{opener=document.activeElement;dialog.showModal();});
  dialog.querySelectorAll('[data-incident-close]').forEach(b=>b.addEventListener('click',()=>dialog.close()));dialog.addEventListener('close',()=>opener?.focus());
  dialog.querySelector('form').addEventListener('submit',e=>{const f=e.currentTarget;if(f.dataset.saving){e.preventDefault();return;}f.dataset.saving='1';f.querySelector('[type=submit]').disabled=true;});
 });
});
