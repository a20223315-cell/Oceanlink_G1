(()=>{
 document.documentElement.classList.add('notifications-enabled');
 let toast,timer,last='',lastAt=0;
 const dismiss=()=>{clearTimeout(timer);if(!toast)return;toast.classList.remove('show');if(toast.hasAttribute('popover')&&toast.matches(':popover-open'))toast.hidePopover();};
 const notify=(message,type='success')=>{
  message=String(message||'').trim();if(!message)return;
  try{if(parent!==window&&parent.location.origin===location.origin&&parent.OceanLinkNotify){parent.OceanLinkNotify(message,type);return;}}catch{}
  const now=Date.now();if(message===last&&now-lastAt<700)return;last=message;lastAt=now;clearTimeout(timer);
  if(!toast){toast=document.createElement('div');if(typeof toast.showPopover==='function')toast.setAttribute('popover','manual');toast.addEventListener('mouseenter',()=>clearTimeout(timer));toast.addEventListener('mouseleave',()=>timer=setTimeout(dismiss,3000));toast.addEventListener('focusin',()=>clearTimeout(timer));toast.addEventListener('focusout',()=>timer=setTimeout(dismiss,3000));}
  const modal=[...document.querySelectorAll('dialog[open]')].at(-1);const host=modal||document.body;if(toast.parentElement!==host){if(toast.hasAttribute('popover')&&toast.matches(':popover-open'))toast.hidePopover();host.append(toast);}
  toast.className='app-toast '+type;toast.setAttribute('role',type==='error'?'alert':'status');toast.setAttribute('aria-live',type==='error'?'assertive':'polite');toast.setAttribute('aria-atomic','true');
  const icon=document.createElement('i');icon.className='fa-solid '+(type==='success'?'fa-circle-check':'fa-circle-exclamation');icon.setAttribute('aria-hidden','true');
  const text=document.createElement('span');text.textContent=message;
  const close=document.createElement('button');close.type='button';close.className='toast-close';close.setAttribute('aria-label','Cerrar notificación');close.textContent='×';close.addEventListener('click',dismiss);
  toast.replaceChildren(icon,text,close);if(toast.hasAttribute('popover')&&!toast.matches(':popover-open'))toast.showPopover();toast.classList.add('show');timer=setTimeout(dismiss,5000);
 };
 window.OceanLinkNotify=notify;
 window.OceanLinkToast=notify;
 document.addEventListener('DOMContentLoaded',()=>{
  if(parent!==window)return;
  let scheduled=false;
  const collect=()=>{scheduled=false;const messages=[...document.querySelectorAll('.crud-success')];if(!messages.length)return;
   const rank=node=>{const text=node.textContent.trim();return /^Cambios guardados correctamente\.?$/i.test(text)?0:Number(node.dataset.successPriority||1);};
   const chosen=messages.reduce((best,node)=>rank(node)>rank(best)?node:best,messages[0]);const text=chosen.textContent.trim();messages.forEach(node=>node.remove());notify(text,'success');
   const url=new URL(location.href);if(url.searchParams.get('ok')==='1'){url.searchParams.delete('ok');url.searchParams.delete('operacion');if(url.searchParams.get('correo')==='enviado')url.searchParams.delete('correo');history.replaceState(history.state,'',url.href);}
  };
  const schedule=()=>{if(scheduled)return;scheduled=true;setTimeout(collect,0);};
  new MutationObserver(records=>{if(records.some(r=>[...r.addedNodes].some(n=>n.nodeType===1&&(n.matches('.crud-success')||n.querySelector('.crud-success')))))schedule();}).observe(document.body,{childList:true,subtree:true});
  schedule();
 });
})();
