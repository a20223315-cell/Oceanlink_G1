document.addEventListener('DOMContentLoaded', () => {
 'use strict';
 document.querySelectorAll('[data-copy-support]').forEach(button=>{
  let feedbackTimer;
  button.addEventListener('click',async()=>{
   const help=button.closest('.support-help'),link=help.querySelector('.support-link'),status=help.querySelector('.support-copy-status');
   clearTimeout(feedbackTimer);
   try{
    await navigator.clipboard.writeText(link.textContent.trim());
    status.textContent='Correo copiado.';
    feedbackTimer=setTimeout(()=>{status.textContent='';},3500);
   }catch{
    const range=document.createRange();range.selectNodeContents(link);
    const selection=window.getSelection();selection.removeAllRanges();selection.addRange(range);
    status.textContent='Seleccionamos el correo. Usa la opción Copiar de tu dispositivo.';
   }
  });
 });
 const profile=document.querySelector('#mi-perfil');
 if(profile){
  const overview=profile.querySelector('[data-profile-overview]'),security=profile.querySelector('[data-profile-password]');
  const title=profile.querySelector('#perfil-titulo'),eyebrow=profile.querySelector('.modal-eyebrow'),back=profile.querySelector('[data-profile-return]');
  const show=changing=>{
   overview.hidden=changing;security.hidden=!changing;back.hidden=!changing;
   title.textContent=changing?'Cambiar contraseña':'Información general';eyebrow.textContent=changing?'SEGURIDAD DE LA CUENTA':'MI PERFIL';
   security.reset();security.querySelectorAll('[data-field-error],[data-access-message]').forEach(el=>{el.hidden=true;el.textContent='';});
   security.querySelectorAll('input[type=text],input[type=password]').forEach(el=>{el.type='password';el.removeAttribute('aria-invalid');});
   security.querySelectorAll('[data-password-toggle]').forEach(button=>{button.setAttribute('aria-pressed','false');button.setAttribute('aria-label',button.dataset.showLabel||'Mostrar contraseña');button.querySelector('i').className='fa-regular fa-eye';});
   profile.querySelector('.modal-body')?.scrollTo(0,0);
   if(changing)security.elements.actual.focus();
  };
  profile.querySelector('[data-profile-change-password]')?.addEventListener('click',()=>show(true));
  profile.querySelectorAll('[data-profile-return],[data-profile-password-cancel]').forEach(b=>b.addEventListener('click',()=>{show(false);profile.querySelector('[data-profile-change-password]').focus();}));
  profile.addEventListener('profile-closed',()=>show(false));
 }
 document.querySelectorAll('[data-password-toggle]').forEach(button=>{
  button.dataset.showLabel=button.getAttribute('aria-label');
  button.addEventListener('click',()=>{const input=button.parentElement.querySelector('input'),visible=input.type==='password';input.type=visible?'text':'password';button.setAttribute('aria-pressed',String(visible));button.setAttribute('aria-label',visible?button.dataset.showLabel.replace('Mostrar','Ocultar'):button.dataset.showLabel);button.querySelector('i').className=visible?'fa-regular fa-eye-slash':'fa-regular fa-eye';input.focus();});
 });
 document.querySelectorAll('[data-access-form]').forEach(form=>{
  form.noValidate=true;
  const fieldError=(field,message)=>{field.setAttribute('aria-invalid','true');const hint=form.querySelector('[data-field-error="'+field.name+'"]');if(hint){hint.textContent=message;hint.hidden=false;}};
  form.addEventListener('input',event=>{event.target.removeAttribute('aria-invalid');const hint=form.querySelector('[data-field-error="'+event.target.name+'"]');if(hint)hint.hidden=true;});
  form.addEventListener('submit',async event=>{
   event.preventDefault();if(form.dataset.sending)return;
   const message=form.querySelector('[data-access-message]');message.hidden=true;message.textContent='';
   form.querySelectorAll('[data-field-error]').forEach(el=>el.hidden=true);
   let invalid;
   for(const field of form.querySelectorAll('input[required]')){
    field.removeAttribute('aria-invalid');
    const error=!field.value?'Completa este campo.':field.name==='nueva'&&field.value.length<12?'Escribe al menos 12 caracteres.':field.name==='confirmacion'&&field.value!==form.elements.nueva.value?'Las contraseñas no coinciden.':!field.checkValidity()?'Revisa este dato.':'';
    if(error){fieldError(field,error);invalid??=field;}
   }
   if(invalid){invalid.focus();return;}
   const buttons=[...form.querySelectorAll('button')];form.dataset.sending='1';form.setAttribute('aria-busy','true');buttons.forEach(b=>b.disabled=true);
   try{
    const response=await fetch(new URL(form.getAttribute('action')||location.href,location.href).href,{method:'POST',headers:{Accept:'application/json'},body:new URLSearchParams(new FormData(form)),credentials:'same-origin'});
    if(response.redirected){location.assign(response.url);return;}
    if(!response.headers.get('content-type')?.includes('application/json'))throw Error('No se pudo completar la solicitud. Recarga la página e inténtalo nuevamente.');
    if(response.status===409){location.reload();return;}const data=await response.json();
    if(data.redirect){location.assign(data.redirect);return;}
    message.textContent=data.message;message.hidden=false;message.classList.toggle('access-error',!data.ok);message.setAttribute('role',data.ok?'status':'alert');
    if(!data.ok&&/actual/.test(data.message)&&form.elements.actual){fieldError(form.elements.actual,data.message);form.elements.actual.focus();}
    if(data.ok&&form.elements.identificador){form.elements.identificador.value='';message.focus();}
   }catch(error){message.textContent=error.message||'No se pudo completar la solicitud. Inténtalo nuevamente.';message.hidden=false;message.classList.add('access-error');}
   finally{delete form.dataset.sending;form.removeAttribute('aria-busy');buttons.forEach(b=>b.disabled=false);}
  });
 });
 const accountOverview=document.querySelector('[data-account-overview]'),accountRecovery=document.querySelector('[data-account-recovery-view]');
 if(accountOverview&&accountRecovery){
  const open=document.querySelector('[data-account-recovery-open]');
  const switchAccountView=recovery=>{accountOverview.hidden=recovery;accountRecovery.hidden=!recovery;accountRecovery.querySelector('form').reset();accountRecovery.querySelectorAll('input,textarea').forEach(f=>window.OceanLinkValidation?.clear(f));if(parent!==window)parent.postMessage({type:'oceanlink-flow-title',title:recovery?'Recuperar cuenta':'Detalle de usuario'},location.origin);if(recovery)accountRecovery.querySelector('textarea').focus();else open?.focus();};
  open?.addEventListener('click',()=>switchAccountView(true));
  accountRecovery.querySelectorAll('[data-account-recovery-back]').forEach(button=>button.addEventListener('click',()=>switchAccountView(false)));
 }
 const modalLinks=document.querySelectorAll('[data-access-popup]');
 if(modalLinks.length){
  const popup=document.createElement('dialog');popup.className='access-dialog';popup.setAttribute('aria-labelledby','recovery-title');
  popup.innerHTML='<div class="modal-header"><h2 id="recovery-title">Recuperar acceso</h2><button class="modal-close" type="button" aria-label="Cerrar recuperación"><i class="fa-solid fa-xmark" aria-hidden="true"></i></button></div><iframe title="Recuperación de acceso"></iframe>';
  document.body.append(popup);let trigger,observer;const frame=popup.querySelector('iframe');
  const resize=()=>{try{const card=frame.contentDocument?.querySelector('.access-card');if(!card)return;const available=Math.max(120,window.innerHeight-popup.querySelector('.modal-header').getBoundingClientRect().height-48);const height=Math.min(Math.ceil(card.getBoundingClientRect().height)+2,available);if(Math.abs(parseFloat(frame.style.height||'0')-height)>1)frame.style.height=height+'px';}catch{}};
  frame.addEventListener('load',()=>{observer?.disconnect();try{const card=frame.contentDocument?.querySelector('.access-card');if(card){observer=new ResizeObserver(resize);observer.observe(card);resize();}}catch{}});
  window.addEventListener('resize',()=>{if(popup.open)resize();});
  modalLinks.forEach(link=>link.addEventListener('click',event=>{if(event.ctrlKey||event.metaKey||event.shiftKey)return;event.preventDefault();trigger=link;const url=new URL(link.href);url.searchParams.set('modal','1');frame.src=url.href;popup.showModal();document.body.classList.add('modal-open');popup.querySelector('button').focus();}));
  popup.querySelector('button').onclick=()=>popup.close();
  popup.addEventListener('click',event=>{if(event.target===popup){const rect=popup.getBoundingClientRect();if(event.clientX<rect.left||event.clientX>rect.right||event.clientY<rect.top||event.clientY>rect.bottom)popup.close();}});
  popup.addEventListener('close',()=>{observer?.disconnect();frame.style.height='';frame.src='about:blank';document.body.classList.remove('modal-open');trigger?.focus();});
  window.addEventListener('message',event=>{if(event.origin===location.origin&&event.source===frame.contentWindow&&event.data?.type==='oceanlink-access-close')popup.close();});
 }
 document.querySelectorAll('[data-access-cancel]').forEach(button=>button.addEventListener('click',()=>{if(parent!==window)parent.postMessage({type:'oceanlink-access-close'},location.origin);else location.assign(button.dataset.returnUrl||'LoginServlet');}));
 if(parent!==window)document.addEventListener('keydown',event=>{if(event.key==='Escape'){event.preventDefault();parent.postMessage({type:'oceanlink-access-close'},location.origin);}});
});
