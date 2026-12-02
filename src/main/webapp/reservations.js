/* PetCare - Rezervasyonlarım: mevcut randevu ve bakım talebi API'leri. */
document.addEventListener('DOMContentLoaded', async () => {
    'use strict';
    const $ = id => document.getElementById(id);
    const services = { HOME:'Evde bakım', DAY:'Gündüz bakımı', OVERNIGHT:'Gece konaklama', WALK:'Yürüyüş' };
    const groups = [
        ['upcoming','Yaklaşan rezervasyonlar','◷'], ['pending','Yanıt bekleyen bakım talepleri','⌛'],
        ['active','Devam eden bakım planları','●'], ['past','Geçmiş / tamamlanan rezervasyonlar','✓'],
        ['cancelled','İptal edilen rezervasyonlar','×'], ['rejected','Reddedilen bakım talepleri','–'], ['unknown','Diğer kayıtlar','?']
    ];
    const decisionLabels = { CANCELLED:'İptal et', ACCEPTED:'Kabul et', REJECTED:'Reddet' };
    const dateFormat = new Intl.DateTimeFormat('tr-TR',{ day:'numeric',month:'long',year:'numeric',timeZone:'Europe/Istanbul' });
    const timeFormat = new Intl.DateTimeFormat('tr-TR',{ hour:'2-digit',minute:'2-digit',hour12:false,timeZone:'Europe/Istanbul' });
    const dayKey = new Intl.DateTimeFormat('sv-SE',{year:'numeric',month:'2-digit',day:'2-digit',timeZone:'Europe/Istanbul'});
    const moneyFormat = new Intl.NumberFormat('tr-TR',{style:'currency',currency:'TRY'});
    const list = $('res-list'), dialog = $('res-dialog'), form = $('res-decision-form');
    let user, records = [], kind = 'all', status = 'all', loaded = false, loading = false, failures = [], detail = null, decision = null, saving = false;
    const node = (tag, cls, text) => { const el = document.createElement(tag); if(cls) el.className=cls; if(text !== undefined) el.textContent=String(text); return el; };
    const button = (text, cls, action) => { const el=node('button','res-button '+cls,text); el.type='button'; el.addEventListener('click',action); return el; };
    const fallback = (v, defaultValue='Belirtilmemiş') => typeof v === 'string' && v.trim() ? v : defaultValue;
    const today = () => dayKey.format(new Date());
    function validDay(value) {
        if(typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
        const parsed = new Date(value+'T00:00:00Z');
        return Number.isFinite(parsed.getTime()) && parsed.toISOString().slice(0,10) === value;
    }
    const dateText = value => validDay(value) ? dateFormat.format(new Date(value+'T00:00:00Z')) : 'Tarih belirtilmemiş';
    const money = value => value !== null && value !== undefined && value !== '' && Number.isFinite(Number(value)) ? moneyFormat.format(Number(value)) : 'Belirtilmemiş';
    const lower = value => String(value ?? '').toLocaleLowerCase('tr-TR');
    function petIcon(type) { const t=lower(type); return t.includes('kedi')?'🐱':t.includes('köpek')||t.includes('kopek')?'🐶':t.includes('kuş')?'🐦':t.includes('tavşan')?'🐰':'🐾'; }
    const initials = name => name.trim().split(/\s+/).slice(0,2).map(word=>Array.from(word)[0]).join('').toLocaleUpperCase('tr-TR');
    function normalizeVet(raw) {
        const stamp = typeof raw.startTime === 'string' ? Date.parse(raw.startTime) : NaN;
        const hasDate = Number.isFinite(stamp);
        const state = raw.status === 'cancelled' ? ['cancelled','İptal edildi','cancelled'] : raw.status === 'completed' ? ['past','Tamamlandı','completed'] : raw.status === 'scheduled' ? (!hasDate ? ['unknown','Planlandı · tarih eksik','unknown'] : stamp >= Date.now() ? ['upcoming','Planlandı','upcoming'] : ['past','Planlandı · tarih geçti','past']) : ['unknown','Durum bilinmiyor','unknown'];
        return {kind:'vet',id:raw.id, raw, title:fallback(raw.clinicName,'Veteriner kliniği'), subtitle:fallback(raw.reason,'Veteriner ziyareti'), petName:fallback(raw.petName,'Hayvan'), petType:fallback(raw.petType,'Tür belirtilmemiş'), date:hasDate?dateFormat.format(stamp):'Tarih belirtilmemiş', dateSub:hasDate?timeFormat.format(stamp)+' · Türkiye saati':'', sort:hasDate?stamp:null, group:state[0], label:state[1], state:state[2], actions:state[0]==='upcoming'&&raw.status==='scheduled'?['CANCELLED']:[]};
    }
    function normalizeSitter(raw) {
        const now=today(), hasDate=validDay(raw.startDate)&&validDay(raw.endDate)&&raw.endDate>=raw.startDate;
        let state=['unknown','Durum bilinmiyor','unknown'];
        switch(raw.status) {
            case 'CANCELLED': state=['cancelled','İptal edildi','cancelled']; break;
            case 'REJECTED': state=['rejected','Reddedildi','rejected']; break;
            case 'PENDING': state=['pending',hasDate&&raw.startDate<now?'Yanıt bekliyor · tarih geçti':'Yanıt bekliyor','pending']; break;
            case 'ACCEPTED': state=!hasDate?['unknown','Kabul edildi · tarih eksik','unknown']:raw.startDate>now?['upcoming','Kabul edildi','upcoming']:raw.endDate<now?['past','Kabul edildi · tarih geçti','past']:['active','Bakım dönemi devam ediyor','active']; break;
        }
        const actions=[];
        if(raw.incoming===true && raw.status==='PENDING') { if(hasDate&&raw.startDate>=now) actions.push('ACCEPTED'); actions.push('REJECTED'); }
        if(raw.incoming===false && (raw.status==='PENDING'||(raw.status==='ACCEPTED'&&hasDate&&raw.startDate>=now))) actions.push('CANCELLED');
        return {kind:'sitter',id:raw.id,raw,title:raw.incoming===true?fallback(raw.ownerName,'Hayvan sahibi'):fallback(raw.sitterName,'Pet Sitter'),subtitle:services[raw.serviceType]||'Bakım hizmeti',petName:fallback(raw.petName,'Hayvan'),petType:fallback(raw.petType,'Tür belirtilmemiş'),date:dateText(raw.startDate),dateSub:hasDate&&raw.endDate!==raw.startDate?'– '+dateText(raw.endDate):'',sort:hasDate?Date.parse(raw.startDate+'T00:00:00+03:00'):null,group:state[0],label:state[1],state:state[2],actions};
    }
    function normalize(item) { return item.kind==='vet'?normalizeVet(item.raw):normalizeSitter(item.raw); }
    async function api(path, options={}) {
        const method=options.method||'GET';
        const response=await fetch('api/'+path,{method,credentials:'same-origin',cache:'no-store',headers:{Accept:'application/json',...(options.body!==undefined?{'Content-Type':'application/json'}:{}),...(method!=='GET'&&user?.csrfToken?{'X-CSRF-Token':user.csrfToken}:{})},...(options.body!==undefined?{body:JSON.stringify(options.body)}:{})});
        if(response.status===401) { window.location.replace('login.html'); throw new Error('Oturum sona erdi.'); }
        let data=null;
        if(response.status!==204) { try { data=await response.json(); } catch (_) { throw new Error('Sunucudan geçerli yanıt alınamadı (HTTP '+response.status+').'); } }
        if(!response.ok) throw new Error(data?.message||'İşlem başarısız (HTTP '+response.status+').');
        return data;
    }
    async function readList(path, type) {
        const data=await api(path);
        if(!Array.isArray(data)||data.some(item=>!item||typeof item!=='object'||!/^\d+$/.test(String(item.id)))) throw new Error('Liste beklenen biçimde değil.');
        return data.map(raw=>({kind:type,raw}));
    }
    function notice(text) { const el=$('res-load-status'); el.textContent=text; el.hidden=!text; }
    function stats(items) {
        const count = group => items.filter(item=>item.group===group).length;
        const values={total:items.length,upcoming:count('upcoming'),pending:count('pending'),active:count('active')};
        Object.entries(values).forEach(([key,value])=>$('res-'+key).textContent=loaded&&failures.length<2?(failures.length?value+'+':value):'—');
    }
    function badge(item) { const el=node('span','res-status',item.label);el.dataset.state=item.state;return el; }
    function addActionButtons(parent,item) {
        item.actions.forEach(target=>parent.append(button(decisionLabels[target],target==='ACCEPTED'?'res-primary':'res-danger',()=>openDetail(item,target))));
    }
    function card(item) {
        const el=node('article','res-card'); el.dataset.resKey=item.kind+'-'+item.id;
        const provider=node('div','res-provider');
        const avatar=node('span','res-avatar'+(item.kind==='vet'?' res-avatar-vet':''),item.kind==='vet'?'🩺':initials(item.title)); avatar.setAttribute('aria-hidden','true');
        const body=node('div'); body.append(node('span','res-type-label',item.kind==='vet'?'Veteriner randevusu':item.raw.incoming?'Pet Sitter · Gelen talep':'Pet Sitter · Gönderilen talep'),node('h4','',item.title),node('span','res-small',item.subtitle)); provider.append(avatar,body);
        const pet=node('div','res-pet'), icon=node('span','res-pet-icon',petIcon(item.petType)), petBody=node('div');icon.setAttribute('aria-hidden','true');petBody.append(node('strong','',item.petName),node('span','res-small',item.petType));pet.append(icon,petBody);
        const date=node('div','res-date');date.append(node('strong','',item.date));if(item.dateSub) date.append(node('div','res-small',item.dateSub));date.append(badge(item));
        const actions=node('div','res-card-actions'); actions.append(node('span','res-small',item.kind==='vet'?'PetCare ziyaret planı':'Toplam hizmet bedeli: '+money(item.raw.totalPrice)),button('Detayları gör','res-secondary',()=>openDetail(item)));addActionButtons(actions,item);
        el.append(provider,pet,date,actions);return el;
    }
    function render() {
        const all=records.map(normalize); stats(all);
        if(!loaded||loading) return;
        const query=lower($('res-search').value.trim());
        const visible=all.filter(item=>(kind==='all'||kind===item.kind)&&(status==='all'||status===item.group)&&(!query||lower([item.title,item.subtitle,item.petName,item.petType,item.raw.sitterName,item.raw.ownerName,item.raw.vetName].filter(Boolean).join(' ')).includes(query)));
        list.replaceChildren();
        $('res-count').textContent=failures.length===2?'':`${visible.length} kayıt${failures.length?' (yüklenebilen veriler)':''}`;
        if(!visible.length) {
            const empty=node('div','res-empty');empty.append(node('span','res-empty-icon','▤'),node('h3','',failures.length?'Kayıt gösterilemiyor':'Bu kategoride rezervasyon bulunmuyor'),node('p','',failures.length?'Yüklenemeyen veriler için Yenile düğmesini kullan.':'Filtrelerini değiştirebilir veya yeni bir plan oluşturabilirsin.'));
            if(!failures.length&&(kind!=='all'||status!=='all'||query)) empty.append(button('Filtreleri temizle','res-secondary',()=>{kind='all';status='all';$('res-search').value='';syncFilters();render();}));
            list.append(empty);return;
        }
        groups.forEach(([key,label,icon])=>{
            const entries=visible.filter(item=>item.group===key).sort((a,b)=>{ if(a.sort===null) return b.sort===null?0:1;if(b.sort===null) return -1;return ['upcoming','pending','active'].includes(key)?a.sort-b.sort:b.sort-a.sort; });
            if(!entries.length) return;
            const section=node('section','res-group');section.dataset.group=key;const head=node('div','res-group-head'),mark=node('span','res-group-mark',icon);mark.setAttribute('aria-hidden','true');head.append(mark,node('h3','',label),node('span','res-group-count',entries.length+' kayıt'));section.append(head,...entries.map(card));list.append(section);
        });
    }
    async function refresh() {
        if(loading||!user) return;
        loading=true;loaded=false;failures=[];records=[];$('res-refresh').disabled=true;list.setAttribute('aria-busy','true');list.replaceChildren();$('res-count').textContent='';notice('Rezervasyonlar yükleniyor…');stats([]);
        const results=await Promise.allSettled([readList('appointments','vet'),readList('pet-sitters/requests','sitter')]);
        results.forEach((result,index)=>{if(result.status==='fulfilled') records.push(...result.value);else failures.push((index===0?'Veteriner randevuları':'Bakım talepleri')+' yüklenemedi: '+result.reason.message);});
        loading=false;loaded=true;$('res-refresh').disabled=false;list.setAttribute('aria-busy','false');notice(failures.join('\n'));render();
    }
    function syncFilters() {
        document.querySelectorAll('[data-res-kind]').forEach(el=>el.setAttribute('aria-pressed',String(el.dataset.resKind===kind)));
        document.querySelectorAll('[data-res-status]').forEach(el=>el.setAttribute('aria-pressed',String(el.dataset.resStatus===status)));
    }
    function field(grid,label,value) { const wrapper=node('div');wrapper.append(node('dt','',label),node('dd','',value));grid.append(wrapper); }
    function note(parent,label,value) { if(typeof value!=='string'||!value.trim()) return;const el=node('p','res-detail-note');el.append(node('strong','',label+'\n'),document.createTextNode(value));parent.append(el); }
    function formError(message='') { $('res-error').textContent=message;$('res-error').hidden=!message; }
    function closeDecision() { if(saving) return;decision=null;form.hidden=true;form.reset();formError();$('res-dialog-actions').hidden=false; }
    function openDetail(item,target) {
        if(saving||loading) return;
        const latest=records.find(row=>row.kind===item.kind&&String(row.raw.id)===String(item.id));if(!latest) return;
        detail=normalize(latest);closeDecision();const body=$('res-dialog-body'),actions=$('res-dialog-actions');body.replaceChildren();actions.replaceChildren();
        $('res-dialog-title').textContent=detail.kind==='vet'?'Veteriner randevusu':'Bakım talebi';
        const title=node('div','res-detail-title');title.append(node('strong','',detail.title),badge(detail));body.append(title);
        const grid=node('dl','res-detail-grid');field(grid,'Evcil hayvan',detail.petName+' · '+detail.petType);field(grid,'Hizmet',detail.subtitle);field(grid,'Tarih',detail.date);if(detail.dateSub) field(grid,detail.kind==='vet'?'Saat':'Bitiş tarihi',detail.dateSub.replace(/^– /,''));
        if(detail.kind==='vet') { if(detail.raw.vetName&&detail.raw.vetName!=='Veteriner kliniği') field(grid,'Veteriner',detail.raw.vetName);field(grid,'Kayıt türü','PetCare ziyaret planı');body.append(grid);note(body,'Randevu notu',detail.raw.notes); }
        else { field(grid,'Talep yönü',detail.raw.incoming?'Gelen bakım talebi':'Gönderilen bakım talebi');field(grid,'Bakıcı',fallback(detail.raw.sitterName));field(grid,'Hayvan sahibi',fallback(detail.raw.ownerName));field(grid,'Birim ücret',money(detail.raw.unitPrice));field(grid,'Toplam hizmet bedeli',money(detail.raw.totalPrice));body.append(grid);note(body,'Talep mesajı',detail.raw.message);note(body,'Bakıcı yanıtı',detail.raw.reply); }
        actions.append(button('Kapat','res-secondary',()=>dialog.close()));detail.actions.forEach(value=>actions.append(button(decisionLabels[value],value==='ACCEPTED'?'res-primary':'res-danger',()=>openDecision(value))));
        if(!dialog.open) dialog.showModal();if(target) openDecision(target);
    }
    function openDecision(target) {
        if(!detail||saving||!detail.actions.includes(target)) return;
        decision=target;form.reset();formError();$('res-dialog-actions').hidden=true;form.hidden=false;
        $('res-decision-title').textContent=decisionLabels[target]+'?';$('res-decision-text').textContent=detail.petName+' için '+detail.date+' tarihli kaydı '+(target==='CANCELLED'?'iptal etmek':target==='ACCEPTED'?'kabul etmek':'reddetmek')+' istediğinden emin misin?';
        $('res-reply-label').hidden=target==='CANCELLED';$('res-submit').textContent=decisionLabels[target];$('res-submit').className='res-button '+(target==='ACCEPTED'?'res-primary':'res-danger');$('res-back').focus();
    }
    function busy(value) {saving=value;dialog.querySelectorAll('button').forEach(el=>el.disabled=value);$('res-reply').disabled=value;}
    form.addEventListener('submit',async event=>{
        event.preventDefault();if(saving||!detail||!decision) return;formError();
        if(detail.kind==='sitter'&&!user?.csrfToken) {formError('Güvenlik anahtarı alınamadı. Sayfayı yenileyin.');return;}
        const id=encodeURIComponent(String(detail.id));const target=decision;busy(true);
        try {
            if(detail.kind==='vet') await api('appointments/'+id+'/cancel',{method:'PUT'});
            else await api('pet-sitters/requests/'+id+'/status',{method:'PUT',body:{status:target,reply:target==='CANCELLED'?null:$('res-reply').value.trim()}});
            busy(false);dialog.close();showToast(target==='CANCELLED'?'Kayıt iptal edildi.':target==='ACCEPTED'?'Bakım talebi kabul edildi.':'Bakım talebi reddedildi.');await refresh();
        } catch(error) {formError(error.message);}
        finally {busy(false);}
    });
    $('res-back').addEventListener('click',closeDecision);dialog.querySelector('[data-res-close]').addEventListener('click',()=>{if(!saving)dialog.close();});dialog.addEventListener('cancel',event=>{if(saving)event.preventDefault();});dialog.addEventListener('close',()=>{detail=null;closeDecision();});
    $('res-refresh').addEventListener('click',refresh);$('res-search').addEventListener('input',render);
    document.querySelectorAll('[data-res-kind]').forEach(el=>el.addEventListener('click',()=>{kind=el.dataset.resKind;syncFilters();render();}));
    document.querySelectorAll('[data-res-status]').forEach(el=>el.addEventListener('click',()=>{status=el.dataset.resStatus;syncFilters();render();}));
    try { user=await window.petCareAuthReady;if(!user) {notice('Oturum doğrulanamadı. Lütfen yeniden giriş yapın.');list.setAttribute('aria-busy','false');return;}await refresh(); }
    catch(error) {notice('Oturum veya veri yükleme hatası: '+error.message);list.setAttribute('aria-busy','false');}
});
