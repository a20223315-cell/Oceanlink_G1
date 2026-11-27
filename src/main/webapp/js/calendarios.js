document.addEventListener('DOMContentLoaded',()=>{const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];const closeCustomSelects=()=>document.querySelectorAll('.ol-select-menu.open,.ol-select.open').forEach(e=>e.classList.remove('open'));
  const datePickers=[];
  const closePicker=picker=>{if(picker.hasAttribute('popover')&&picker.matches(':popover-open'))picker.hidePopover();picker.classList.remove('open');};
  const parseIsoDateOnly=value=>{const m=String(value||'').slice(0,10).match(/^(\d{4})-(\d{2})-(\d{2})$/);return m?new Date(Number(m[1]),Number(m[2])-1,Number(m[3])):null;};
  const isoDateOnly=d=>`${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
  const displayDateOnly=value=>{const d=parseIsoDateOnly(value);return d?`${String(d.getDate()).padStart(2,'0')}/${String(d.getMonth()+1).padStart(2,'0')}/${d.getFullYear()}`:'Seleccionar fecha';};
  const dateAtMidnight=d=>new Date(d.getFullYear(),d.getMonth(),d.getDate());
  const closeDatePickers=except=>datePickers.forEach(item=>{if(item.picker!==except)closePicker(item.picker);});
  const enhanceDateInput=input=>{
    if(!input||input.dataset.dateEnhanced==='1'||input.disabled||input.readOnly||input.closest('fieldset')?.disabled)return;
    const withTime=input.type==='datetime-local';input.dataset.dateEnhanced='1'; input.classList.add('native-date-hidden');
    const button=document.createElement('button');button.type='button';button.className='date-display';button.innerHTML='<span class="date-display-value"></span><i class="fa-regular fa-calendar"></i>';
    input.insertAdjacentElement('afterend',button);
    const picker=document.createElement('div');picker.className='ol-datetime ol-date-only';picker.setAttribute('role','dialog');picker.setAttribute('aria-label','Seleccionar fecha');
    picker.innerHTML=`<div class="datetime-header"><button class="datetime-nav date-prev" type="button" aria-label="Mes anterior"><i class="fa-solid fa-chevron-left"></i></button><strong class="date-month-title"></strong><button class="datetime-nav date-next" type="button" aria-label="Mes siguiente"><i class="fa-solid fa-chevron-right"></i></button></div><div class="datetime-weekdays"><span>LU</span><span>MA</span><span>MI</span><span>JU</span><span>VI</span><span>SÁ</span><span>DO</span></div><div class="datetime-days date-days"></div><div class="datetime-footer"><button class="datetime-today date-today" type="button">Hoy</button><span class="datetime-footer-spacer"></span><button class="datetime-cancel date-cancel" type="button">Cancelar</button><button class="datetime-apply date-apply" type="button">Aplicar</button></div>`;
    let timeView=false,dateChosen=false;
    if(withTime){
      const choose=document.createElement('button');choose.type='button';choose.className='calendar-choose-time';choose.textContent='Seleccionar hora';choose.hidden=true;
      const time=document.createElement('section');time.className='calendar-time-step';time.hidden=true;
      time.innerHTML='<button type="button" class="calendar-time-back">← Cambiar fecha</button><strong class="calendar-time-title"></strong><div class="calendar-time-controls"><div class="calendar-time-column"><small>HORA</small><button type="button" data-unit="hour" data-delta="1" aria-label="Aumentar hora">＋</button><input type="text" inputmode="numeric" maxlength="2" data-hour aria-label="Hora de 00 a 23" value="09"><button type="button" data-unit="hour" data-delta="-1" aria-label="Disminuir hora">−</button></div><strong class="calendar-time-separator">:</strong><div class="calendar-time-column"><small>MINUTOS</small><button type="button" data-unit="minute" data-delta="1" aria-label="Aumentar minuto">＋</button><input type="text" inputmode="numeric" maxlength="2" data-minute aria-label="Minutos de 00 a 59" value="00"><button type="button" data-unit="minute" data-delta="-1" aria-label="Disminuir minuto">−</button></div></div><p class="maintenance-helper" style="text-align:center">Formato de 24 horas · Horario de Perú</p>';
      picker.querySelector('.datetime-footer').before(choose,time);
      const switchView=show=>{timeView=show;time.hidden=!show;choose.hidden=show||!dateChosen;picker.querySelector('.datetime-header').hidden=show;picker.querySelector('.datetime-weekdays').hidden=show;picker.querySelector('.date-days').hidden=show;picker.querySelector('.date-today').hidden=show;picker.querySelector('.date-apply').hidden=!show;time.querySelector('.calendar-time-title').textContent=displayDateOnly(isoDateOnly(selected));if(show)time.querySelector('[data-hour]').focus();};
      choose.onclick=()=>switchView(true);time.querySelector('.calendar-time-back').onclick=()=>switchView(false);
      time.querySelectorAll('[data-delta]').forEach(b=>b.onclick=()=>{const hour=b.dataset.unit==='hour',field=time.querySelector(hour?'[data-hour]':'[data-minute]'),max=hour?24:60;field.value=String(((Number(field.value)||0)+Number(b.dataset.delta)+max)%max).padStart(2,'0');});
      time.querySelectorAll('input').forEach(field=>{field.addEventListener('input',()=>field.value=field.value.replace(/\D/g,''));field.addEventListener('blur',()=>field.value=String(Math.min(field.hasAttribute('data-hour')?23:59,Number(field.value)||0)).padStart(2,'0'));});
      picker._timeView=switchView;
    }if(typeof picker.showPopover==='function'){picker.setAttribute('popover','manual');picker.style.margin='0';picker.style.bottom='auto';}(input.closest('dialog')||document.body).appendChild(picker);
    input.closest('dialog')?.addEventListener('close',()=>closePicker(picker));
    const bounds=()=>({min:parseIsoDateOnly(input.min),max:parseIsoDateOnly(input.max)});
    const isBlocked=date=>{const d=dateAtMidnight(date);const {min,max}=bounds();return Boolean((min&&d<dateAtMidnight(min))||(max&&d>dateAtMidnight(max)));};
    const clamp=date=>{let d=dateAtMidnight(date);const {min,max}=bounds();if(min&&d<dateAtMidnight(min))d=dateAtMidnight(min);if(max&&d>dateAtMidnight(max))d=dateAtMidnight(max);return d;};
    let selected=clamp(parseIsoDateOnly(input.value)||new Date());let view=new Date(selected.getFullYear(),selected.getMonth(),1);
    const sync=()=>{const value=$('.date-display-value',button);if(value)value.textContent=displayDateOnly(input.value)+(withTime&&input.value?' · '+input.value.slice(11,16):'');button.classList.toggle('placeholder',!input.value);};
    const monthAllowed=(year,month)=>{const first=new Date(year,month,1);const last=new Date(year,month+1,0);const {min,max}=bounds();if(min&&last<dateAtMidnight(min))return false;if(max&&first>dateAtMidnight(max))return false;return true;};
    const render=()=>{
      const months=['Enero','Febrero','Marzo','Abril','Mayo','Junio','Julio','Agosto','Septiembre','Octubre','Noviembre','Diciembre'];$('.date-month-title',picker).textContent=`${months[view.getMonth()]} ${view.getFullYear()}`;
      const prevBtn=$('.date-prev',picker),nextBtn=$('.date-next',picker);if(prevBtn)prevBtn.disabled=!monthAllowed(view.getFullYear(),view.getMonth()-1);if(nextBtn)nextBtn.disabled=!monthAllowed(view.getFullYear(),view.getMonth()+1);
      const grid=$('.date-days',picker);grid.innerHTML='';const first=(new Date(view.getFullYear(),view.getMonth(),1).getDay()+6)%7;const count=new Date(view.getFullYear(),view.getMonth()+1,0).getDate();const prev=new Date(view.getFullYear(),view.getMonth(),0).getDate();
      for(let i=0;i<42;i++){const offset=i-first+1;let day,month=view.getMonth(),year=view.getFullYear(),muted=false;if(offset<1){day=prev+offset;month--;muted=true}else if(offset>count){day=offset-count;month++;muted=true}else day=offset;const candidate=new Date(year,month,day);const blocked=isBlocked(candidate);const b=document.createElement('button');b.type='button';b.className='datetime-day';if(muted)b.classList.add('muted');if(blocked){b.disabled=true;b.classList.add('date-disabled');b.setAttribute('aria-disabled','true');}if(candidate.toDateString()===selected.toDateString())b.classList.add('selected');const today=dateAtMidnight(new Date());if(candidate.toDateString()===today.toDateString())b.classList.add('today');b.textContent=String(day);if(!blocked)b.addEventListener('click',event=>{event.stopPropagation();selected=candidate;dateChosen=true;view=new Date(selected.getFullYear(),selected.getMonth(),1);render();if(withTime)picker._timeView(false);});grid.appendChild(b);}
      const todayBtn=$('.date-today',picker);if(todayBtn)todayBtn.disabled=isBlocked(new Date());
      const applyBtn=$('.date-apply',picker);if(applyBtn)applyBtn.disabled=isBlocked(selected);
    };
    button.addEventListener('click',event=>{
      event.stopPropagation();closeCustomSelects();const opening=!picker.classList.contains('open');closeDatePickers(picker);
      if(opening){
        if(input.dataset.defaultToday==='1'){const today=isoDateOnly(new Date());input.max=today;if(!input.value){input.value=today;sync();}}
        selected=clamp(parseIsoDateOnly(input.value)||new Date());view=new Date(selected.getFullYear(),selected.getMonth(),1);render();if(withTime){const parts=(input.value.slice(11,16)||'09:00').split(':');picker.querySelector('[data-hour]').value=parts[0];picker.querySelector('[data-minute]').value=parts[1];dateChosen=Boolean(input.value);picker._timeView(false);}picker.classList.add('open');if(picker.hasAttribute('popover'))picker.showPopover();
      }
    });
    $('.date-prev',picker).addEventListener('click',()=>{if($('.date-prev',picker).disabled)return;view=new Date(view.getFullYear(),view.getMonth()-1,1);render();});
    $('.date-next',picker).addEventListener('click',()=>{if($('.date-next',picker).disabled)return;view=new Date(view.getFullYear(),view.getMonth()+1,1);render();});
    $('.date-today',picker).addEventListener('click',()=>{const now=dateAtMidnight(new Date());if(isBlocked(now))return;selected=now;dateChosen=true;view=new Date(selected.getFullYear(),selected.getMonth(),1);render();if(withTime)picker._timeView(false);});
    $('.date-cancel',picker).addEventListener('click',()=>closePicker(picker));
    $('.date-apply',picker).addEventListener('click',()=>{if(isBlocked(selected)||(withTime&&(!dateChosen||!timeView)))return;input.value=isoDateOnly(selected)+(withTime?'T'+(String(Math.min(23,Number(picker.querySelector('[data-hour]').value)||0)).padStart(2,'0')+':'+String(Math.min(59,Number(picker.querySelector('[data-minute]').value)||0)).padStart(2,'0')):'');input.dispatchEvent(new Event('input',{bubbles:true}));input.dispatchEvent(new Event('change',{bubbles:true}));sync();closePicker(picker);button.focus();});
    input.addEventListener('input',sync);input.addEventListener('change',sync);
    input._syncDateDisplay=sync;input._refreshDatePicker=()=>{selected=clamp(parseIsoDateOnly(input.value)||new Date());view=new Date(selected.getFullYear(),selected.getMonth(),1);sync();if(picker.classList.contains('open'))render();};datePickers.push({input,button,picker});sync();
    input.closest('form')?.addEventListener('reset',()=>setTimeout(sync,0));
  };
  $$('input[type="date"],input[type="datetime-local"]').forEach(enhanceDateInput);
window.addEventListener('pageshow',()=>datePickers.forEach(item=>item.input._refreshDatePicker()));
document.addEventListener('click',event=>{if(!event.target.closest('.ol-date-only,.date-display'))closeDatePickers();});document.addEventListener('keydown',event=>{if(event.key==='Escape'&&datePickers.some(item=>item.picker.classList.contains('open'))){event.preventDefault();event.stopImmediatePropagation();closeDatePickers();}},true);document.addEventListener('invalid',event=>{const item=datePickers.find(item=>item.input===event.target);if(item){event.preventDefault();item.button.focus();item.button.title=item.input.validationMessage;}},true);
});
