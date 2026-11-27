document.addEventListener('DOMContentLoaded',()=>{
 const form=document.querySelector('[data-request-transition]');if(!form)return;
 const state=form.querySelector('[name=estado]'),note=form.querySelector('[name=observacion]');
 form.querySelectorAll('[data-request-state]').forEach(button=>button.addEventListener('click',()=>{
  state.value=button.dataset.requestState;
  note.required=['RECHAZADA','PENDIENTE_CAPACIDAD'].includes(state.value);
  note.setCustomValidity(note.required&&!note.value.trim()?'Indica el motivo de esta decisión.':'');
  form.dataset.confirm=state.value==='APROBADA'?'¿Aprobar y reservar capacidad en todos los segmentos de la ruta?':state.value==='ACTIVA'?'¿Activar el servicio y convertir la capacidad reservada en utilizada?':'¿Confirmar: '+button.textContent.trim()+'?';
 }));
 note.addEventListener('input',()=>note.setCustomValidity(note.required&&!note.value.trim()?'Indica el motivo de esta decisión.':''));
});
