(()=>{
 const token=()=>document.querySelector('meta[name="csrf-acceso"]')?.content;
 const original=window.fetch;window.fetch=function(input,options){const url=new URL(input instanceof Request?input.url:input,location.href),method=(options?.method||(input instanceof Request?input.method:'GET')).toUpperCase();if(url.origin===location.origin&&!['GET','HEAD','OPTIONS'].includes(method)&&token()){const headers=new Headers(options?.headers||(input instanceof Request?input.headers:undefined));headers.set('X-CSRF-Token',token());options={...options,headers};}return original.call(this,input,options);};
 document.addEventListener('submit',e=>{const form=e.target;if(form.method?.toLowerCase()!=='post'||new URL(form.action,location.href).origin!==location.origin||!token())return;if(!form.querySelector('input[name=csrf]')){const field=document.createElement('input');field.type='hidden';field.name='csrf';field.value=token();form.append(field);}},true);
})();
