/* PetCare – Pet Sitter: yalnızca gerçek API verileri kullanılır. */
(async () => {
    'use strict';
    const $ = id => document.getElementById(id);
    const API = 'api/pet-sitters';
    const SERVICES = {
        HOME: { label: 'Evde Bakım', field: 'homePrice', unit: 'gün' },
        DAY: { label: 'Gündüz Bakımı', field: 'dayPrice', unit: 'gün' },
        OVERNIGHT: { label: 'Gece Konaklama', field: 'overnightPrice', unit: 'gece' },
        WALK: { label: 'Yürüyüş', field: 'walkPrice', unit: 'seans' }
    };
    const STATUSES = { PENDING: 'Bekliyor', ACCEPTED: 'Kabul edildi', REJECTED: 'Reddedildi', CANCELLED: 'İptal edildi' };
    const money = value => new Intl.NumberFormat('tr-TR', { style: 'currency', currency: 'TRY' }).format(value);
    const profileForm = $('sitter-profile-form');
    const careForm = $('sitter-care-form');
    const decisionForm = $('sitter-decision-form');
    const filters = $('sitter-filters');
    const join = $('sitter-join');
    let user, ownProfile = null, ownLoaded = false, currentSitter = null, pets = [], decision = null;
    let profiles = [], requests = [], serviceFilter = '', direction = 'all', shown = 8;
    let listVersion = 0, ownVersion = 0, requestVersion = 0, detailVersion = 0;
    const field = (form, name) => form.elements.namedItem(name);
    const value = (form, name) => field(form, name).value.trim();
    const node = (tag, cls, text) => {
        const el = document.createElement(tag);
        if (cls) el.className = cls;
        if (text !== undefined) el.textContent = text;
        return el;
    };
    const button = (text, action, cls = '') => {
        const el = node('button', 'sitter-button ' + cls, text);
        el.type = 'button'; el.addEventListener('click', action); return el;
    };
    const status = (id, text) => { const el = $(id); el.textContent = text; el.hidden = !text; };
    const formError = (form, message = '') => {
        const el = form.querySelector('.sitter-form-error'); el.textContent = message; el.hidden = !message;
    };
    const notify = (message, type = 'success') => showToast(message, type);
    const today = () => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Istanbul', year:'numeric', month:'2-digit', day:'2-digit' }).format(new Date());
    const dateText = date => date ? date.split('-').reverse().join('.') : '—';
    const offers = profile => Object.entries(SERVICES).filter(([, s]) => profile[s.field] != null);
    const activeButtons = (selector, attribute, selected) => document.querySelectorAll(selector).forEach(el => el.setAttribute('aria-pressed', String(el.dataset[attribute] === selected)));
    function busy(form, state) {
        form.dataset.busy = String(state);
        form.querySelectorAll('button').forEach(el => { el.disabled = state; });
    }
    async function api(path = '', options = {}, otherApi = false) {
        const method = options.method || 'GET';
        const response = await fetch(otherApi ? path : API + path, {
            method, credentials: 'same-origin', cache: 'no-store',
            headers: { Accept: 'application/json', ...(method === 'GET' ? {} : { 'Content-Type': 'application/json', 'X-CSRF-Token': user.csrfToken }) },
            ...(options.body === undefined ? {} : { body: JSON.stringify(options.body) })
        });
        if (response.status === 401) { window.location.replace('login.html'); throw new Error('Oturum sona erdi.'); }
        if (response.status === 204) return null;
        let data;
        try { data = await response.json(); } catch (_) { throw new Error('Sunucudan geçerli bir yanıt alınamadı (' + response.status + ').'); }
        if (!response.ok) throw new Error(data?.message || 'İşlem başarısız (' + response.status + ').');
        return data;
    }
    function showPanel(panel) {
        ['browse','profile','requests'].forEach(p => { $('sitter-' + p).hidden = p !== panel; });
        activeButtons('[data-panel]', 'panel', panel);
        if (panel === 'profile') loadOwn();
        else if (panel === 'requests') loadRequests();
        else loadProfiles();
    }
    function profileSummary(p) {
        const box = node('div', 'sitter-profile-summary');
        box.append(node('h3', '', p.name), node('p', 'sitter-muted', '📍 ' + p.district + ', ' + p.city),
            node('p', '', p.bio), node('p', 'sitter-muted', 'Deneyim: ' + (p.experienceYears ? p.experienceYears + ' yıl' : 'Yeni başlıyor')),
            node('p', 'sitter-muted', 'Hayvanlar: ' + p.petTypes.join(', ')));
        const list = node('div', 'sitter-offers');
        offers(p).forEach(([, s]) => {
            const row = node('div', 'sitter-offer'); row.append(node('span', '', s.label), node('strong', '', money(p[s.field]) + ' / ' + s.unit)); list.append(row);
        });
        box.append(list); return box;
    }
    function createCard(p) {
        const card = node('article','sitter-card');
        const initials = p.name.split(/\s+/).filter(Boolean).slice(0,2).map(s => Array.from(s)[0]).join('').toLocaleUpperCase('tr-TR');
        const avatar = node('div','sitter-avatar', initials); avatar.setAttribute('aria-hidden','true');
        const body = node('div','sitter-card-body');
        body.append(node('h3','',p.name), node('p','','📍 ' + p.district + ', ' + p.city), node('p','', p.petTypes.join(' · ') + ' · ' + (p.experienceYears ? p.experienceYears + ' yıl deneyim' : 'Yeni bakıcı')));
        const tags = node('div','sitter-tags'); offers(p).forEach(([,s]) => tags.append(node('span','sitter-tag',s.label)));
        const cheapest = offers(p).sort((a,b) => Number(p[a[1].field]) - Number(p[b[1].field]))[0]?.[1];
        const bottom = node('div','sitter-card-bottom');
        if (cheapest) bottom.append(node('span','sitter-price', money(p[cheapest.field]) + ' / ' + cheapest.unit));
        bottom.append(button('Detayları Gör →', () => openDetail(p.id), 'sitter-secondary'));
        body.append(tags,bottom); card.append(avatar,body); return card;
    }
    function renderProfiles() {
        $('sitter-list').replaceChildren(...profiles.slice(0,shown).map(createCard));
        $('sitter-count').textContent = profiles.length + ' sonuç';
        $('sitter-more').hidden = shown >= profiles.length;
        status('sitter-list-status', profiles.length ? '' : 'Bu filtrelere uygun aktif bakıcı bulunamadı. Filtreleri değiştirebilir veya kendi profilini oluşturabilirsin.');
    }
    async function loadProfiles() {
        const version = ++listVersion;
        const params = new URLSearchParams();
        ['name','city','district','petType'].forEach(name => { if (value(filters,name)) params.set(name,value(filters,name)); });
        if (serviceFilter) params.set('service',serviceFilter);
        status('sitter-list-status','Bakıcılar yükleniyor…');
        $('sitter-list').replaceChildren(); $('sitter-more').hidden = true;
        try {
            const data = await api(params.size ? '?' + params : '');
            if (version !== listVersion) return;
            if (!Array.isArray(data)) throw new Error('Beklenmeyen bakıcı listesi.');
            profiles = data; shown = 8; renderProfiles();
        } catch (e) {
            if (version !== listVersion) return;
            profiles = []; $('sitter-count').textContent = '—'; status('sitter-list-status', e.message);
        }
    }
    function selectService(service) { serviceFilter = service; activeButtons('[data-service]','service',service); loadProfiles(); }
    function renderOwn() {
        const content = $('sitter-own-content'); content.replaceChildren();
        join.disabled = !ownLoaded; join.textContent = ownProfile ? 'Profilimi Yönet' : '+ Bakıcı Ol';
        if (!ownLoaded) return;
        if (!ownProfile) {
            content.append(node('p','sitter-notice','Henüz bakıcı profilin yok. Mevcut hesabınla bir profil oluşturabilirsin.'), button('+ Bakıcı Ol', openProfile)); return;
        }
        const p = ownProfile;
        const state = node('p','sitter-tag',p.active ? 'Aktif · Listede görünüyor' : 'Pasif · Listede görünmüyor');
        const controls = node('div','sitter-actions');
        const toggle = button(p.active ? 'Pasife Al' : 'Aktifleştir', async () => {
            toggle.disabled = true;
            try { ownProfile = await api('/me/active',{method:'PUT',body:{active:!p.active}}); ++ownVersion; renderOwn(); notify('Profil durumu güncellendi.'); loadProfiles(); }
            catch (e) { notify(e.message,'error'); toggle.disabled = false; }
        }, 'sitter-secondary');
        controls.append(button('Profili Düzenle',openProfile),toggle);
        content.append(state,profileSummary(p),controls,node('p','sitter-muted','Pasif profil yeni talep almaz; mevcut taleplerini yönetebilirsin.'));
    }
    async function loadOwn() {
        const version = ++ownVersion;
        try {
            const data = await api('/me'); if (version !== ownVersion) return;
            ownProfile = data; ownLoaded = true; renderOwn(); status('sitter-global-status','');
        } catch (e) {
            if (version !== ownVersion) return;
            ownLoaded = false; renderOwn(); status('sitter-global-status','Profil bilgisi alınamadı: ' + e.message);
            $('sitter-own-content').append(node('p','sitter-notice','Profil bilgileri yüklenemedi. Yenile butonuyla tekrar dene.'));
        }
    }
    function openProfile() {
        if (!ownLoaded) return;
        profileForm.reset(); formError(profileForm);
        $('sitter-profile-title').textContent = ownProfile ? 'Bakıcı Profilini Düzenle' : 'Bakıcı Profili Oluştur';
        if (ownProfile) {
            ['city','district','bio','experienceYears','homePrice','dayPrice','overnightPrice','walkPrice'].forEach(name => { field(profileForm,name).value = ownProfile[name] ?? ''; });
            profileForm.querySelectorAll('[name=petTypes]').forEach(el => { el.checked = ownProfile.petTypes.includes(el.value); });
            field(profileForm,'active').checked = ownProfile.active;
        }
        $('sitter-profile-dialog').showModal();
    }
    profileForm.addEventListener('submit',async e => {
        e.preventDefault(); if (profileForm.dataset.busy === 'true') return;
        formError(profileForm);
        const petTypes = [...profileForm.querySelectorAll('[name=petTypes]:checked')].map(el => el.value);
        const body = {city:value(profileForm,'city'), district:value(profileForm,'district'), bio:value(profileForm,'bio'), experienceYears:Number(value(profileForm,'experienceYears')), petTypes, active:field(profileForm,'active').checked};
        Object.values(SERVICES).forEach(s => { body[s.field] = value(profileForm,s.field) === '' ? null : Number(value(profileForm,s.field)); });
        if (!petTypes.length || Object.values(SERVICES).every(s => body[s.field] == null)) { formError(profileForm,'En az bir hayvan türü ve bir hizmet seç.'); return; }
        if (body.walkPrice != null && !petTypes.includes('Köpek')) { formError(profileForm,'Yürüyüş hizmeti için Köpek türünü seç.'); return; }
        busy(profileForm,true);
        try {
            ownProfile = await api('/me',{method:'PUT',body}); ++ownVersion; ownLoaded = true; renderOwn();
            $('sitter-profile-dialog').close(); notify('Bakıcı profili kaydedildi.'); showPanel('profile');
        } catch (error) { formError(profileForm,error.message); } finally { busy(profileForm,false); }
    });
    function option(text, value) { const el = node('option','',text); el.value = value; return el; }
    function updateCareServices() {
        const pet = pets.find(p => String(p.id) === value(careForm,'petId'));
        const select = field(careForm,'serviceType'); const old = select.value; select.replaceChildren();
        if (!pet || !currentSitter) return;
        offers(currentSitter).filter(([key]) => key !== 'WALK' || pet.type === 'Köpek').forEach(([key,s]) => select.append(option(s.label + ' · ' + money(currentSitter[s.field]) + '/' + s.unit,key)));
        if ([...select.options].some(o => o.value === old)) select.value = old;
        updatePrice();
    }
    function updatePrice() {
        const key = value(careForm,'serviceType'); const offer = SERVICES[key];
        const startInput = field(careForm,'startDate'), endInput = field(careForm,'endDate');
        const start = startInput.value;
        endInput.min = start || today();
        if (key === 'WALK') { endInput.value = start; endInput.readOnly = true; }
        else { endInput.readOnly = false; if (endInput.value && endInput.value < endInput.min) endInput.value = endInput.min; }
        const end = endInput.value;
        const days = start && end ? (Date.parse(end) - Date.parse(start)) / 86400000 : NaN;
        const units = key === 'OVERNIGHT' ? days : days + 1;
        const valid = offer && Number.isFinite(units) && units > 0 && days >= 0 && days <= 29;
        status('sitter-price-note', valid ? `Tahmini toplam: ${money(Number(currentSitter[offer.field]) * units)} (${units} ${offer.unit}). Ödeme alınmaz.` : (key === 'OVERNIGHT' ? 'En az bir gece seç. En fazla 30 takvim günü.' : 'En fazla 30 takvim günü için geçerli tarihleri seç.'));
    }
    async function openDetail(id) {
        const version = ++detailVersion;
        currentSitter = null; pets = []; careForm.hidden = true; careForm.reset(); formError(careForm);
        $('sitter-detail-content').replaceChildren(node('p','sitter-notice','Bakıcı bilgileri yükleniyor…'));
        const dialog = $('sitter-detail-dialog'); if (!dialog.open) dialog.showModal();
        try {
            const p = await api('/' + id);
            if (version !== detailVersion || !dialog.open) return;
            currentSitter = p; $('sitter-detail-content').replaceChildren(profileSummary(p));
            const availablePets = await api('api/pets',{},true);
            if (version !== detailVersion || !dialog.open) return;
            pets = availablePets.filter(pet => p.petTypes.includes(pet.type) && offers(p).some(([key]) => key !== 'WALK' || pet.type === 'Köpek'));
            if (!pets.length) { const note = node('p','sitter-notice','Bu bakıcıya uygun kayıtlı hayvanın bulunmuyor.'); const link = node('a','sitter-button sitter-secondary','Hayvanlarım →'); link.href = 'pets.html'; $('sitter-detail-content').append(note,link); return; }
            const petSelect = field(careForm,'petId'); petSelect.replaceChildren(...pets.map(pet => option(pet.name + ' (' + pet.type + ')',pet.id)));
            const start = field(careForm,'startDate'); start.min = today(); start.value = today(); field(careForm,'endDate').value = today();
            careForm.hidden = false; updateCareServices();
        } catch (e) {
            if (version === detailVersion && dialog.open) $('sitter-detail-content').append(node('p','sitter-form-error',e.message));
        }
    }
    careForm.addEventListener('submit',async e => {
        e.preventDefault(); if (careForm.dataset.busy === 'true' || !currentSitter) return;
        formError(careForm);
        const serviceType = value(careForm,'serviceType'); const offer = SERVICES[serviceType];
        if (!offer) { formError(careForm,'Geçerli bir hizmet seç.'); return; }
        const body = {sitterId:currentSitter.id, petId:Number(value(careForm,'petId')), serviceType, startDate:value(careForm,'startDate'), endDate:value(careForm,'endDate'), message:value(careForm,'message'), expectedUnitPrice:currentSitter[offer.field]};
        busy(careForm,true);
        try { await api('/requests',{method:'POST',body}); $('sitter-detail-dialog').close(); notify('Bakım talebi gönderildi.'); direction = 'outgoing'; activeButtons('[data-direction]','direction',direction); showPanel('requests'); }
        catch (error) { formError(careForm,error.message); } finally { busy(careForm,false); }
    });
    function requestCard(r) {
        const card = node('article','sitter-request');
        const head = node('div','sitter-section-head'); head.append(node('h3','',r.incoming ? r.ownerName + ' · Gelen talep' : r.sitterName + ' · Gönderilen talep'),node('span','sitter-tag sitter-state-' + r.status.toLowerCase(),STATUSES[r.status] || r.status));
        card.append(head,node('p','',r.petName + ' (' + r.petType + ') · ' + (SERVICES[r.serviceType]?.label || r.serviceType)),node('p','',dateText(r.startDate) + ' – ' + dateText(r.endDate) + ' · ' + money(r.totalPrice)),node('p','','Talep mesajı'),node('div','sitter-message',r.message));
        if (r.reply) card.append(node('p','','Bakıcı cevabı'),node('div','sitter-message',r.reply));
        const actions = node('div','sitter-actions'); actions.style.marginTop = '12px';
        if (r.incoming && r.status === 'PENDING') {
            if (r.startDate >= today()) actions.append(button('Kabul Et',()=>openDecision(r,'ACCEPTED')));
            actions.append(button('Reddet',()=>openDecision(r,'REJECTED'),'sitter-danger'));
        } else if (!r.incoming && (r.status === 'PENDING' || (r.status === 'ACCEPTED' && r.startDate >= today()))) {
            actions.append(button('Talebi İptal Et',()=>openDecision(r,'CANCELLED'),'sitter-danger'));
        }
        card.append(actions); return card;
    }
    function renderRequests() {
        const visible = requests.filter(r => direction === 'all' || r.incoming === (direction === 'incoming'));
        $('sitter-request-list').replaceChildren(...visible.map(requestCard));
        status('sitter-request-status',visible.length ? '' : 'Bu bölümde henüz bakım talebi bulunmuyor.');
    }
    async function loadRequests() {
        const version = ++requestVersion;
        status('sitter-request-status','Talepler yükleniyor…'); $('sitter-request-list').replaceChildren();
        try { const data = await api('/requests'); if (version !== requestVersion) return; if (!Array.isArray(data)) throw new Error('Beklenmeyen talep listesi.'); requests = data; renderRequests(); }
        catch (e) { if (version === requestVersion) { requests = []; status('sitter-request-status',e.message); } }
    }
    function openDecision(r,target) {
        decision = {id:r.id,target}; decisionForm.reset(); formError(decisionForm);
        const label = {ACCEPTED:'Talebi Kabul Et',REJECTED:'Talebi Reddet',CANCELLED:'Talebi İptal Et'}[target];
        $('sitter-decision-title').textContent = label; $('sitter-decision-submit').textContent = label;
        $('sitter-decision-info').textContent = r.petName + ' için ' + dateText(r.startDate) + ' – ' + dateText(r.endDate) + ' tarihli bakım talebi. İşlemi onaylıyor musun?';
        $('sitter-reply-label').hidden = target === 'CANCELLED'; $('sitter-decision-dialog').showModal();
    }
    decisionForm.addEventListener('submit',async e => {
        e.preventDefault(); if (!decision || decisionForm.dataset.busy === 'true') return;
        formError(decisionForm); busy(decisionForm,true);
        try { await api('/requests/' + decision.id + '/status',{method:'PUT',body:{status:decision.target,reply:decision.target === 'CANCELLED' ? null : value(decisionForm,'reply')}}); $('sitter-decision-dialog').close(); notify('Bakım talebi güncellendi.'); loadRequests(); }
        catch (error) { formError(decisionForm,error.message); } finally { busy(decisionForm,false); }
    });
    try { user = await window.petCareAuthReady; if (!user) return; if (!user.csrfToken) throw new Error('Güvenlik anahtarı alınamadı. Sayfayı yenile.'); }
    catch (e) { status('sitter-global-status',e.message); return; }
    join.addEventListener('click',()=>ownProfile ? showPanel('profile') : openProfile());
    document.querySelectorAll('[data-panel]').forEach(el => el.addEventListener('click',()=>showPanel(el.dataset.panel)));
    document.querySelectorAll('[data-service]').forEach(el => el.addEventListener('click',()=>selectService(el.dataset.service)));
    document.querySelectorAll('[data-side-service]').forEach(el => el.addEventListener('click',()=>selectService(el.dataset.sideService)));
    document.querySelectorAll('[data-direction]').forEach(el => el.addEventListener('click',()=>{direction=el.dataset.direction; activeButtons('[data-direction]','direction',direction); loadRequests();}));
    filters.addEventListener('submit',e=>{e.preventDefault();loadProfiles();});
    filters.addEventListener('reset',()=>{serviceFilter='';activeButtons('[data-service]','service','');setTimeout(loadProfiles,0);});
    $('sitter-more').addEventListener('click',()=>{shown+=8;renderProfiles();});
    $('sitter-profile-refresh').addEventListener('click',loadOwn);
    $('sitter-request-refresh').addEventListener('click',loadRequests);
    field(careForm,'petId').addEventListener('change',updateCareServices);
    ['serviceType','startDate','endDate'].forEach(name => field(careForm,name).addEventListener('change',updatePrice));
    document.querySelectorAll('.sitter-dialog').forEach(dialog => {
        dialog.querySelectorAll('[data-close]').forEach(el=>el.addEventListener('click',()=>{if (!dialog.querySelector('form[data-busy="true"]')) dialog.close();}));
        dialog.addEventListener('cancel',e=>{if(dialog.querySelector('form[data-busy="true"]')) e.preventDefault();});
    });
    $('sitter-detail-dialog').addEventListener('close',()=>{++detailVersion;});
    await Promise.all([loadOwn(),loadProfiles()]);
})();
