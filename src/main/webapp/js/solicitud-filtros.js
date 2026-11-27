document.addEventListener('DOMContentLoaded',()=>{
 const form=document.querySelector('[data-request-filters],[data-stage-filters]');if(!form)return;
 const allStates=form.dataset.allStates??'TODAS';
 const toggle=form.querySelector('[data-state-toggle]'),panel=form.querySelector('.request-state-options'),field=form.querySelector('[name=estado]'),summary=form.querySelector('[data-state-summary]'),choices=[...form.querySelectorAll('[data-state-choice]')];
 const stateLabel=choice=>choice.closest('label').querySelector('[data-state-label]')?.textContent.trim()||choice.nextElementSibling.textContent.trim();
 const selected=()=>choices.filter(choice=>choice.checked).map(choice=>choice.value);
 const count=()=>{const total=selected().length;form.querySelector('[data-state-count]').textContent=total?' ('+total+')':'';form.querySelector('[data-states-reset]').setAttribute('aria-pressed',String(total===0));};
 const expand=open=>{panel.hidden=!open;toggle.setAttribute('aria-expanded',String(open));};
 const render=values=>{
  summary.replaceChildren();if(!values.length)return;
  const label=document.createElement('span');label.textContent='Estados:';summary.append(label);
  values.forEach(value=>{
   const choice=choices.find(item=>item.value===value);if(!choice)return;
   const button=document.createElement('button');button.type='button';button.className='state-filter-chip';button.dataset.removeState=value;
   const text=stateLabel(choice);button.textContent=text+' ×';button.setAttribute('aria-label','Quitar filtro '+text);summary.append(button);
  });
 };
 const sync=()=>{
  const value=new URL(location.href).searchParams.get('estado')||allStates;
  const applied=(value===allStates||value==='TODAS')?[]:value.split(',');
  choices.forEach(choice=>choice.checked=applied.includes(choice.value));field.value=applied.length?applied.join(','):allStates;count();render(applied);expand(false);
 };
 panel.addEventListener('keydown',event=>{if(event.key==='Escape'){event.preventDefault();expand(false);toggle.focus();}});
 toggle.addEventListener('click',()=>expand(panel.hidden));choices.forEach(choice=>choice.addEventListener('change',count));
 form.querySelector('[data-states-reset]').addEventListener('click',()=>{choices.forEach(choice=>choice.checked=false);count();});
 form.addEventListener('submit',()=>{field.value=selected().join(',')||allStates;},true);
 summary.addEventListener('click',event=>{
  const button=event.target.closest('[data-remove-state]');if(!button)return;
  const values=field.value.split(',').filter(value=>value!==button.dataset.removeState);
  choices.forEach(choice=>choice.checked=values.includes(choice.value));count();form.requestSubmit();
 });
 form.querySelector('[data-request-clear]').addEventListener('click',()=>{choices.forEach(choice=>choice.checked=false);field.value=allStates;count();expand(false);},true);
 document.addEventListener('oceanlink:list-updated',sync);
 const applied=(field.value===allStates||field.value==='TODAS')?[]:field.value.split(',');count();render(applied);expand(false);
});
