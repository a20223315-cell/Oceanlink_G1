document.addEventListener('DOMContentLoaded',()=>{
 const select=document.querySelector('#ruta'),form=select?.form;
 if(!form||select.disabled||select.closest('fieldset')?.disabled)return;
 const previous=form.querySelector('[name=rutaAnterior]'),save=form.querySelector('button[type=submit]');
 if(!previous||!save)return;
 const sync=()=>{
  const changed=Boolean(select.value)&&select.value!==previous.value;
  let viable=true;
  document.querySelectorAll('[data-route-key]').forEach(section=>{
   section.hidden=section.dataset.routeKey!==select.value;
   if(!section.hidden&&section.querySelector('[data-route-viable]')?.dataset.routeViable==='false')viable=false;
  });
  save.disabled=!changed||!viable;save.title=!changed?'Seleccione una ruta diferente de la actual':!viable?'La ruta no cumple las condiciones requeridas':'Confirmar cambio de ruta';
 };
 select.addEventListener('change',sync);sync();
});
