/* ==========================================
   PETCARE - HATIRLATICILAR
========================================== */

document.addEventListener("DOMContentLoaded", async () => {

    /* OTURUM KONTROLÜ */

    if (!window.petCareAuthReady) {
        console.error("Ortak oturum kontrolü bulunamadı.");
        return;
    }

    try {
        const user = await window.petCareAuthReady;

        if (!user) {
            return;
        }
    } catch (error) {
        console.error("Hatırlatıcılar oturum hatası:", error);
        return;
    }

    /* HTML ELEMANLARI */

    const upcomingList =
        document.getElementById("upcomingReminders");

    const completedList =
        document.getElementById("completedReminders");

    const petSelect =
        document.getElementById("reminderPet");

    const addButton =
        document.getElementById("openReminderModal");

    let availablePets = [];
    let reminders = [];
    let appointmentReminders = [];
    let appointmentLoadFailed = false;
    let vaccinationReviews = [];
    let vaccinationReviewLoadFailed = false;
    let reminderPreferences = {
        vaccinationEnabled: true,
        careEnabled: true,
        appointmentEnabled: true,
        medicationEnabled: true
    };

    let preferencesLoadFailed = false;
    let activeFilter = "all";
    let calendarDate = new Date();
    let selectedDate = getLocalDate();

    /* KATEGORİ BİLGİLERİ */

    const categories = {
        vaccination: {
            label: "Aşı",
            icon: "💉"
        },
        care: {
            label: "Bakım",
            icon: "🛁"
        },
        appointment: {
            label: "Randevu",
            icon: "📅"
        },
        medication: {
            label: "İlaç",
            icon: "💊"
        }
    };

    /* ==========================================
       HTML GÜVENLİĞİ
    ========================================== */

    function escapeHtml(value) {
        return String(value ?? "").replace(/[&<>"']/g, char => {
            const entities = {
                "&": "&amp;",
                "<": "&lt;",
                ">": "&gt;",
                '"': "&quot;",
                "'": "&#39;"
            };

            return entities[char];
        });
    }

    /* ==========================================
       HAYVAN İKONLARI
    ========================================== */

    function getPetIcon(type) {
        const normalized = String(type ?? "")
            .toLocaleLowerCase("tr-TR");

        if (
            normalized.includes("cat") ||
            normalized.includes("kedi")
        ) {
            return "🐱";
        }

        if (
            normalized.includes("dog") ||
            normalized.includes("köpek")
        ) {
            return "🐶";
        }

        if (
            normalized.includes("bird") ||
            normalized.includes("kuş")
        ) {
            return "🐦";
        }

        return "🐾";
    }

    /* ==========================================
       TARİH İŞLEMLERİ
    ========================================== */

    function getLocalDate(date = new Date()) {

        const year = date.getFullYear();

        const month = String(
            date.getMonth() + 1
        ).padStart(2, "0");

        const day = String(
            date.getDate()
        ).padStart(2, "0");

        return `${year}-${month}-${day}`;
    }

    function formatDate(date) {

        if (!date) {
            return "";
        }

        return new Date(
            `${date}T12:00:00`
        ).toLocaleDateString("tr-TR", {
            day: "numeric",
            month: "long",
            year: "numeric"
        });
    }

    function getDaysLeft(date) {

        const today = Date.parse(getLocalDate());
        const target = Date.parse(date);

        return Math.round(
            (target - today) / 86400000
        );
    }

    function getDateStatus(date) {

        const days = getDaysLeft(date);

        if (days < 0) {
            return {
                text: `${Math.abs(days)} gün gecikti`,
                className: "overdue"
            };
        }

        if (days === 0) {
            return {
                text: "Bugün",
                className: "today"
            };
        }

        if (days === 1) {
            return {
                text: "Yarın",
                className: ""
            };
        }

        return {
            text: `${days} gün kaldı`,
            className: ""
        };
    }

    /* ==========================================
       HAYVANLARI GETİR
    ========================================== */

    async function loadPets() {

        const response = await fetch("api/pets", {
            credentials: "same-origin"
        });

        if (!response.ok) {
            throw new Error("Hayvan bilgileri yüklenemedi.");
        }

        const data = await response.json();

        if (!Array.isArray(data)) {
            throw new Error("Beklenmeyen hayvan API yanıtı.");
        }

        availablePets = data;

        renderPetOptions();
    }

    function renderPetOptions() {

        petSelect.replaceChildren();

        const placeholder =
            document.createElement("option");

        placeholder.value = "";
        placeholder.textContent = "Hayvan seçiniz";

        petSelect.appendChild(placeholder);

        availablePets.forEach(pet => {

            const option =
                document.createElement("option");

            option.value = String(pet.id);

            option.textContent =
                `${getPetIcon(pet.type)} ${pet.name}`;

            petSelect.appendChild(option);
        });
    }

    /* ==========================================
   HATIRLATICI TERCİHLERİ
========================================== */

    async function loadReminderPreferences() {

        preferencesLoadFailed = false;

        try {

            const response = await fetch(
                "api/settings/preferences",
                {
                    credentials: "same-origin",
                    cache: "no-store"
                }
            );

            if (!response.ok) {
                throw new Error(
                    "Hatırlatıcı tercihleri yüklenemedi."
                );
            }

            const data = await response.json();

            const keys = [
                "vaccinationEnabled",
                "careEnabled",
                "appointmentEnabled",
                "medicationEnabled"
            ];

            if (!data || !keys.every(
                key => typeof data[key] === "boolean"
            )) {
                throw new Error(
                    "Geçersiz tercih API yanıtı."
                );
            }

            reminderPreferences = {
                vaccinationEnabled: data.vaccinationEnabled,
                careEnabled: data.careEnabled,
                appointmentEnabled: data.appointmentEnabled,
                medicationEnabled: data.medicationEnabled
            };

        } catch (error) {

            preferencesLoadFailed = true;

            console.error(
                "Hatırlatıcı tercihleri yüklenemedi:",
                error
            );
        }
    }

    function isReminderEnabled(type) {

        const preferenceKeys = {
            vaccination: "vaccinationEnabled",
            care: "careEnabled",
            appointment: "appointmentEnabled",
            medication: "medicationEnabled"
        };

        return reminderPreferences[
            preferenceKeys[type]
            ] !== false;
    }

    function renderPreferenceNotice() {

        document.getElementById("reminderPreferenceNotice")
            ?.remove();

        const disabledCategories = Object.keys(categories)
            .filter(type => !isReminderEnabled(type))
            .map(type => categories[type].label);

        if (!preferencesLoadFailed
            && disabledCategories.length === 0) {
            return;
        }

        const notice = document.createElement("div");

        notice.id = "reminderPreferenceNotice";
        notice.className = "reminder-preference-notice";
        notice.setAttribute("role", "status");

        const message = document.createElement("span");

        if (preferencesLoadFailed) {

            message.textContent =
                "⚠ Hatırlatıcı tercihleri yüklenemedi. "
                + "Tüm hatırlatmalar açık olarak gösteriliyor.";

        } else {

            message.textContent =
                "🔕 Kapalı hatırlatma kategorileri: "
                + disabledCategories.join(", ")
                + ". Mevcut manuel kayıtların korunuyor.";
        }

        const link = document.createElement("a");

        link.href = "settings.html";
        link.textContent = "Ayarları Yönet →";

        notice.append(message, link);

        upcomingList.before(notice);
    }

    /* ==========================================
       HATIRLATICILARI GETİR
    ========================================== */

    async function loadReminders() {

        const response = await fetch("api/reminders", {
            credentials: "same-origin"
        });

        if (!response.ok) {
            throw new Error("Hatırlatıcılar yüklenemedi.");
        }

        const data = await response.json();

        if (!Array.isArray(data)) {
            throw new Error("Beklenmeyen hatırlatıcı API yanıtı.");
        }
        reminders = data;

        renderReminders();
        renderSummary();
        renderCalendar();
    }

    /* ==========================================
       ÖZET KARTLARI
    ========================================== */

    function renderSummary() {

        const allReminders = getAllReminders();
        const pending = allReminders.filter(
            reminder => reminder.status === "pending"
        );

        Object.keys(categories).forEach(type => {

            const count = pending.filter(
                reminder => reminder.type === type
            ).length;

            document.getElementById(
                `${type}Count`
            ).textContent = count;
        });

        document.getElementById(
            "pendingCount"
        ).textContent = pending.length;

        document.getElementById(
            "completedCount"
        ).textContent = allReminders.filter(
            reminder => reminder.status === "completed"
        ).length;
    }

    /* ==========================================
       HAYVAN FOTOĞRAFI
    ========================================== */

    function createPetAvatar(pet) {

        const placeholder =
            document.createElement("div");

        placeholder.className =
            "reminder-pet-placeholder";

        placeholder.textContent =
            getPetIcon(pet?.type);

        if (pet?.photoPath) {

            const image =
                document.createElement("img");

            image.className = "reminder-pet-photo";

            image.src =
                `api/pet-photos/${encodeURIComponent(pet.id)}`;

            image.alt = `${pet.name} profil fotoğrafı`;

            image.onload = () => {
                placeholder.replaceWith(image);
            };

            image.onerror = () => {
                if (image.isConnected) {
                    image.replaceWith(placeholder);
                }
            };
        }

        return placeholder;
    }

    /* ==========================================
       HATIRLATICI KARTI
    ========================================== */

    function createReminderItem(reminder) {

        const pet = availablePets.find(
            item => String(item.id) === String(reminder.petId)
        );

        const type = Object.hasOwn(
            categories,
            reminder.type
        ) ? reminder.type : "care";

        const category = categories[type];

        const isCompleted =
            reminder.status === "completed";

        const dateStatus = isReminderEnabled(reminder.type)
            ? getDateStatus(reminder.reminderDate)
            : {
                text: "Hatırlatma kapalı",
                className: ""
            };

        const time = reminder.reminderTime
            ? reminder.reminderTime.slice(0, 5)
            : "";

        const item =
            document.createElement("article");

        item.className = "reminder-item";

        if (isCompleted) {
            item.classList.add("completed");
        }

        item.innerHTML = `
            <div class="reminder-category-icon ${type}">
                ${category.icon}
            </div>

            <div class="reminder-item-info">

                <h3>
                    ${escapeHtml(reminder.title)}
                </h3>

                <p>
                    ${escapeHtml(pet?.name || "Evcil hayvan")}
                    • ${category.label}
                </p>

                ${reminder.description
            ? `<p>${escapeHtml(reminder.description)}</p>`
            : ""}

            </div>

            <div class="reminder-item-date">

                <strong>
                    ${escapeHtml(formatDate(reminder.reminderDate))}
                </strong>

                ${time
            ? `<span>${escapeHtml(time)}</span>`
            : ""}

                ${isCompleted
            ? `<span class="reminder-completed-label">
                           ✓ Tamamlandı
                       </span>`
            : `<span class="reminder-days-left ${dateStatus.className}">
                           ${dateStatus.text}
                       </span>`
        }

            </div>
        `;
        item.prepend(createPetAvatar(pet));

        if (reminder.source === "appointment") {

            const appointmentActions = document.createElement("div");

            appointmentActions.className =
                "automatic-reminder-actions";

            appointmentActions.innerHTML = `
        <span class="automatic-reminder-label">
            Otomatik
        </span>

        <a href="appointments.html"
           class="automatic-reminder-link">
            Randevulara Git →
        </a>
    `;

            item.appendChild(appointmentActions);

        } else {

            item.appendChild(createReminderMenu(reminder));
        }

        return item;
    }

    /* ==========================================
       HATIRLATICILARI LİSTELE
    ========================================== */

    function renderReminders() {
        const appointmentWarning = document.getElementById(
            "appointmentLoadWarning"
        );

        appointmentWarning.hidden =
            !appointmentLoadFailed
            || (
                activeFilter !== "all"
                && activeFilter !== "appointment"
            );

        upcomingList.replaceChildren();
        completedList.replaceChildren();
        const filteredReminders = getAllReminders().filter(reminder =>
            activeFilter === "all" ||
            reminder.type === activeFilter
        );

        const pending = filteredReminders
            .filter(item => item.status === "pending")
            .sort((a, b) =>
                a.reminderDate.localeCompare(b.reminderDate) ||
                (a.reminderTime || "").localeCompare(
                    b.reminderTime || ""
                )
            );

        const completed = filteredReminders
            .filter(reminder => reminder.status === "completed")
            .sort((a, b) => {

                const dateA = new Date(
                    a.completedAt
                    || `${a.reminderDate}T${a.reminderTime || "00:00"}`
                );

                const dateB = new Date(
                    b.completedAt
                    || `${b.reminderDate}T${b.reminderTime || "00:00"}`
                );

                return dateB.getTime() - dateA.getTime();
            });

        if (!pending.length) {

            upcomingList.innerHTML = `
                <div class="reminder-empty">
                    <span>📋</span>
                    <h3>Henüz bekleyen hatırlatıcı yok</h3>
                    <p>Yeni bir hatırlatıcı ekleyebilirsin.</p>
                </div>
            `;
        }

        if (!completed.length) {

            completedList.innerHTML = `
                <div class="reminder-empty">
                    <span>🌿</span>
                    <p>Henüz tamamlanan hatırlatıcı yok.</p>
                </div>
            `;
        }

        pending.forEach(reminder => {

            upcomingList.appendChild(
                createReminderItem(reminder)
            );
        });

        completed.forEach(reminder => {

            completedList.appendChild(
                createReminderItem(reminder)
            );
        });
    }

    /* ==========================================
       SAYFAYI BAŞLAT
    ========================================== */

    async function initialize() {

        addButton.disabled = true;

        upcomingList.textContent =
            "Hatırlatıcılar yükleniyor...";

        completedList.textContent =
            "Hatırlatıcılar yükleniyor...";

        try {

            await loadReminderPreferences();
            renderPreferenceNotice();
            await loadPets();
            await loadAppointmentReminders();
            await loadReminders();
            await loadVaccinationReviews();

            addButton.disabled = availablePets.length === 0;

        } catch (error) {

            console.error(
                "Hatırlatıcılar yüklenirken hata:",
                error
            );

            upcomingList.textContent =
                "Hatırlatıcılar yüklenemedi. Lütfen tekrar dene.";

            completedList.textContent =
                "Tamamlanan hatırlatıcılar yüklenemedi.";

        }
    }
    /* ==========================================
   HATIRLATICI FORMU VE MODAL
========================================== */

    const modal = document.getElementById("reminderModal");
    const form = document.getElementById("reminderForm");
    const formError = document.getElementById("reminderFormError");
    const saveButton = document.getElementById("saveReminderButton");

    function openReminderModal(reminder = null) {

        form.reset();

        formError.hidden = true;
        formError.textContent = "";

        document.getElementById("reminderModalTitle").textContent =
            reminder ? "Hatırlatıcıyı Düzenle" : "Yeni Hatırlatıcı";

        document.getElementById("reminderId").value =
            reminder?.id || "";

        document.getElementById("reminderPet").value =
            reminder?.petId || "";

        document.getElementById("reminderTitle").value =
            reminder?.title || "";

        document.getElementById("reminderType").value =
            reminder?.type || "";

        document.getElementById("reminderDate").value =
            reminder?.reminderDate || getLocalDate();

        document.getElementById("reminderTime").value =
            reminder?.reminderTime?.slice(0, 5) || "";

        document.getElementById("reminderDescription").value =
            reminder?.description || "";

        modal.showModal();
    }

    function closeReminderModal() {
        modal.close();
        form.reset();
        formError.hidden = true;
    }

    /* MODAL BUTONLARI */

    addButton.addEventListener("click", () => {
        openReminderModal();
    });

    document.getElementById("closeReminderModal")
        .addEventListener("click", closeReminderModal);

    document.getElementById("cancelReminderModal")
        .addEventListener("click", closeReminderModal);

    /* HATIRLATICI KAYDETME */

    form.addEventListener("submit", async event => {

        event.preventDefault();

        formError.hidden = true;
        saveButton.disabled = true;

        const reminderId =
            document.getElementById("reminderId").value;

        const payload = {

            petId: Number(
                document.getElementById("reminderPet").value
            ),

            title: document.getElementById("reminderTitle")
                .value.trim(),

            type: document.getElementById("reminderType").value,

            reminderDate:
            document.getElementById("reminderDate").value,

            reminderTime:
                document.getElementById("reminderTime").value || null,

            description:
                document.getElementById("reminderDescription")
                    .value.trim() || null
        };

        try {

            const response = await fetch(
                reminderId
                    ? `api/reminders/${encodeURIComponent(reminderId)}`
                    : "api/reminders",
                {
                    method: reminderId ? "PUT" : "POST",
                    credentials: "same-origin",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify(payload)
                }
            );

            const data = await response.json();

            if (!response.ok) {
                throw new Error(
                    data.message || "Hatırlatıcı kaydedilemedi."
                );
            }

            closeReminderModal();

            try {
                await loadReminders();
            } catch (error) {
                console.error(error);
                alert(
                    "Hatırlatıcı kaydedildi ancak liste yenilenemedi."
                );
            }

        } catch (error) {

            formError.textContent = error.message;
            formError.hidden = false;

        } finally {

            saveButton.disabled = false;
        }
    });
    /* ==========================================
   HATIRLATICI İŞLEM MENÜSÜ
========================================== */

    function closeAllReminderMenus() {

        document.querySelectorAll(".reminder-dropdown")
            .forEach(menu => {
                menu.hidden = true;
            });

        document.querySelectorAll(".reminder-menu-button")
            .forEach(button => {
                button.setAttribute("aria-expanded", "false");
            });
    }

    function createReminderMenu(reminder) {

        const wrapper = document.createElement("div");
        wrapper.className = "reminder-menu-wrapper";

        const button = document.createElement("button");

        button.type = "button";
        button.className = "reminder-menu-button";
        button.textContent = "⋮";

        button.setAttribute("aria-label", "Hatırlatıcı işlemleri");
        button.setAttribute("aria-expanded", "false");

        const dropdown = document.createElement("div");

        dropdown.className = "reminder-dropdown";
        dropdown.hidden = true;

        const isCompleted = reminder.status === "completed";

        dropdown.innerHTML = `
        <button type="button" data-action="edit">
            ✏️ Düzenle
        </button>

        <button type="button"
                data-action="${isCompleted ? "reopen" : "complete"}">

            ${isCompleted
            ? "↩️ Geri Al"
            : "✅ Tamamlandı İşaretle"}

        </button>

        <button type="button"
                data-action="delete"
                class="danger">
            🗑️ Sil
        </button>
    `;

        button.addEventListener("click", event => {

            event.stopPropagation();

            const wasHidden = dropdown.hidden;

            closeAllReminderMenus();

            dropdown.hidden = !wasHidden;

            button.setAttribute(
                "aria-expanded",
                String(wasHidden)
            );
        });

        dropdown.addEventListener("click", async event => {

            const actionButton =
                event.target.closest("button[data-action]");

            if (!actionButton) {
                return;
            }

            event.stopPropagation();

            closeAllReminderMenus();

            const action = actionButton.dataset.action;

            if (action === "edit") {

                openReminderModal(reminder);
                return;
            }

            await handleReminderAction(reminder, action);
        });

        wrapper.append(button, dropdown);

        return wrapper;
    }

    document.addEventListener("click", closeAllReminderMenus);

    /* ==========================================
       TAMAMLAMA, GERİ ALMA VE SİLME
    ========================================== */

    async function handleReminderAction(reminder, action) {

        const id = encodeURIComponent(reminder.id);

        let url = `api/reminders/${id}`;
        let method = "PUT";

        if (action === "delete") {

            const confirmed = confirm(
                `"${reminder.title}" hatırlatıcısını silmek istediğine emin misin?`
            );

            if (!confirmed) {
                return;
            }

            method = "DELETE";

        } else if (action === "complete") {

            url += "/complete";

        } else if (action === "reopen") {

            url += "/reopen";

        } else {
            return;
        }

        try {

            const response = await fetch(url, {
                method,
                credentials: "same-origin"
            });

            if (!response.ok) {

                const data = await response.json().catch(() => ({}));

                throw new Error(
                    data.message || "İşlem gerçekleştirilemedi."
                );
            }

        } catch (error) {

            console.error("Hatırlatıcı işlem hatası:", error);
            alert(error.message);
            return;
        }

        try {

            await loadReminders();

        } catch (error) {

            console.error(error);
            alert("İşlem başarılı ancak liste yenilenemedi.");
        }
    }
    /* ==========================================
   KATEGORİ FİLTRELERİ
========================================== */

    const filterButtons =
        document.querySelectorAll(".reminder-filter");

    filterButtons.forEach(button => {

        button.addEventListener("click", () => {

            activeFilter = button.dataset.type;

            filterButtons.forEach(item => {

                const isActive = item === button;

                item.classList.toggle("active", isActive);

                item.setAttribute(
                    "aria-pressed",
                    String(isActive)
                );
            });

            renderReminders();
            renderCalendar();
            renderVaccinationReviews();
        });
    });
    /* ==========================================
   İNTERAKTİF TAKVİM
========================================== */

    const calendarDays =
        document.getElementById("calendarDays");

    const calendarMonthYear =
        document.getElementById("calendarMonthYear");

    const selectedDayReminders =
        document.getElementById("selectedDayReminders");

    function getCalendarReminders() {

        return getAllReminders().filter(
            reminder =>
                activeFilter === "all"
                || reminder.type === activeFilter
        );
    }

    function renderCalendar() {

        calendarDays.replaceChildren();

        const year = calendarDate.getFullYear();
        const month = calendarDate.getMonth();

        calendarMonthYear.textContent =
            calendarDate.toLocaleDateString("tr-TR", {
                month: "long",
                year: "numeric"
            });

        const firstDay =
            new Date(year, month, 1);

        const startOffset =
            (firstDay.getDay() + 6) % 7;

        const daysInMonth =
            new Date(year, month + 1, 0).getDate();

        const totalCells =
            Math.ceil((startOffset + daysInMonth) / 7) * 7;

        const today = getLocalDate();

        const calendarReminders =
            getCalendarReminders();

        for (let i = 0; i < totalCells; i++) {

            const date = new Date(
                year,
                month,
                i - startOffset + 1
            );

            const dateString = getLocalDate(date);

            const button =
                document.createElement("button");

            button.type = "button";
            button.className = "calendar-day";

            button.setAttribute(
                "aria-label",
                formatDate(dateString)
            );

            button.setAttribute(
                "aria-pressed",
                String(dateString === selectedDate)
            );

            if (date.getMonth() !== month) {
                button.classList.add("other-month");
            }

            if (dateString === today) {
                button.classList.add("today");
            }

            if (dateString === selectedDate) {
                button.classList.add("selected");
            }

            const dayNumber =
                document.createElement("span");

            dayNumber.textContent = date.getDate();

            button.appendChild(dayNumber);

            const dayReminders = calendarReminders.filter(
                reminder => reminder.reminderDate === dateString
            );

            const types = [...new Set(
                dayReminders.map(reminder => reminder.type)
            )];

            if (types.length) {

                const dots =
                    document.createElement("div");

                dots.className = "calendar-day-dots";

                types.forEach(type => {

                    if (!Object.hasOwn(categories, type)) {
                        return;
                    }

                    const dot =
                        document.createElement("span");

                    dot.className = `calendar-dot ${type}`;

                    dot.title = categories[type].label;

                    dots.appendChild(dot);
                });

                button.appendChild(dots);
            }

            button.addEventListener("click", () => {

                selectedDate = dateString;

                calendarDate = new Date(
                    date.getFullYear(),
                    date.getMonth(),
                    1
                );

                renderCalendar();
            });

            calendarDays.appendChild(button);
        }

        renderSelectedDay();
    }

    /* ==========================================
       SEÇİLEN GÜNÜN HATIRLATICILARI
    ========================================== */

    function renderSelectedDay() {

        selectedDayReminders.replaceChildren();

        const dateLabel =
            document.createElement("p");

        dateLabel.textContent =
            formatDate(selectedDate);

        selectedDayReminders.appendChild(dateLabel);

        const dayReminders = getCalendarReminders()
            .filter(reminder =>
                reminder.reminderDate === selectedDate
            )
            .sort((a, b) =>
                (a.reminderTime || "").localeCompare(
                    b.reminderTime || ""
                )
            );

        if (!dayReminders.length) {

            const empty =
                document.createElement("p");

            empty.textContent =
                "Bu güne ait hatırlatıcı bulunmuyor.";

            selectedDayReminders.appendChild(empty);

            return;
        }

        dayReminders.forEach(reminder => {

            const pet = availablePets.find(
                item =>
                    String(item.id) === String(reminder.petId)
            );

            const type = Object.hasOwn(
                categories,
                reminder.type
            ) ? reminder.type : "care";

            const category = categories[type];

            const time = reminder.reminderTime
                ? reminder.reminderTime.slice(0, 5)
                : "Saat belirtilmedi";

            const status = reminder.status === "completed"
                ? "Tamamlandı"
                : "Bekliyor";

            const item =
                document.createElement("div");

            item.className = "selected-day-item";

            item.innerHTML = `
            <div class="reminder-category-icon ${type}">
                ${category.icon}
            </div>

            <div>
                <strong>
                    ${escapeHtml(reminder.title)}
                </strong>

                <p>
                    ${escapeHtml(pet?.name || "Evcil hayvan")}
                    • ${category.label}
                </p>

                <p>
                    ${escapeHtml(time)}
                    • ${status}
                </p>
            </div>
        `;

            selectedDayReminders.appendChild(item);
        });
    }

    /* ==========================================
       AY DEĞİŞTİRME
    ========================================== */

    function changeCalendarMonth(amount) {

        calendarDate = new Date(
            calendarDate.getFullYear(),
            calendarDate.getMonth() + amount,
            1
        );

        selectedDate = getLocalDate(calendarDate);

        renderCalendar();
    }

    const calendarNavigationButtons =
        document.querySelectorAll(
            ".calendar-navigation button"
        );

    calendarNavigationButtons[0]
        .addEventListener("click", () => {
            changeCalendarMonth(-1);
        });

    calendarNavigationButtons[1]
        .addEventListener("click", () => {
            changeCalendarMonth(1);
        });
    async function loadVaccinationReviews() {
        vaccinationReviews = [];
        vaccinationReviewLoadFailed = false;

        if (!isReminderEnabled("vaccination")) {
            renderVaccinationReviews();
            return;
        }

        const results = await Promise.allSettled(
            availablePets.map(async pet => {

                const response = await fetch(
                    `api/vaccinations/schedule?petId=${encodeURIComponent(pet.id)}`,
                    {
                        credentials: "same-origin"
                    }
                );

                if (!response.ok) {
                    throw new Error(
                        `${pet.name} için aşı bilgileri alınamadı.`
                    );
                }

                const data = await response.json();

                if (!Array.isArray(data)) {
                    throw new Error("Geçersiz aşı verisi.");
                }

                return data.filter(
                    item => item.veterinarianReviewRequired === true
                );
            })
        );

        vaccinationReviews = results
            .filter(result => result.status === "fulfilled")
            .flatMap(result => result.value);

        results
            .filter(result => result.status === "rejected")
            .forEach(result => console.error(result.reason));

        vaccinationReviewLoadFailed = results.some(
            result => result.status === "rejected"
        );

        renderVaccinationReviews();
    }
    function renderVaccinationReviews() {

        const panel = document.getElementById(
            "vaccinationReviewPanel"
        );

        const list = document.getElementById(
            "vaccinationReviewList"
        );

        const count = document.getElementById(
            "vaccinationReviewCount"
        );

        list.replaceChildren();

        count.textContent = vaccinationReviews.length;

        const filterMatches =
            activeFilter === "all"
            || activeFilter === "vaccination";

        panel.hidden =
            !filterMatches ||
            (
                vaccinationReviews.length === 0
                && !vaccinationReviewLoadFailed
            );

        if (vaccinationReviewLoadFailed) {

            const warning = document.createElement("p");

            warning.className = "vaccination-review-warning";

            warning.textContent =
                "Bazı aşı değerlendirmeleri yüklenemedi.";

            list.appendChild(warning);
        }

        vaccinationReviews.forEach(review => {

            const pet = availablePets.find(
                item => String(item.id) === String(review.petId)
            );

            const card = document.createElement("article");

            card.className = "vaccination-review-item";

            card.innerHTML = `
            <div class="vaccination-review-header">

                <div class="vaccination-review-info">
                    <h3>
                        ${escapeHtml(review.vaccineName || "Aşı")}
                    </h3>

                    <p>
                        ${escapeHtml(review.petName || "Evcil hayvan")}
                        • Otomatik uyarı
                    </p>
                </div>

            </div>

            <p class="vaccination-review-warning">
                ⚠ Veteriner değerlendirmesi gerekli
            </p>

            <p class="vaccination-review-description">
                ${escapeHtml(
                review.explanation
                || "Sonraki aşı tarihi henüz belirlenmedi."
            )}
            </p>

            <a href="vaccinations.html"
               class="vaccination-review-link">
                Aşı Takibine Git →
            </a>
        `;

            const header = card.querySelector(
                ".vaccination-review-header"
            );

            header.prepend(createPetAvatar(pet));

            list.appendChild(card);
        });
    }
    async function loadAppointmentReminders() {

        appointmentReminders = [];
        appointmentLoadFailed = false;
        if (!isReminderEnabled("appointment")) {
            return;
        }

        try {

            const response = await fetch("api/appointments", {
                credentials: "same-origin"
            });

            if (!response.ok) {
                throw new Error("Randevular yüklenemedi.");
            }

            const data = await response.json();

            if (!Array.isArray(data)) {
                throw new Error("Geçersiz randevu verisi.");
            }

            appointmentReminders = data
                .filter(appointment =>
                    appointment.status === "scheduled"
                    || appointment.status === "completed"
                )
                .map(appointment => {

                    const date = new Date(appointment.startTime);

                    if (
                        !appointment.startTime
                        || Number.isNaN(date.getTime())
                    ) {
                        appointmentLoadFailed = true;
                        return null;
                    }

                    const reminderTime =
                        String(date.getHours()).padStart(2, "0")
                        + ":"
                        + String(date.getMinutes()).padStart(2, "0");

                    const description = [
                        appointment.vetName,
                        appointment.clinicName
                    ]
                        .filter(Boolean)
                        .join(" • ");

                    return {
                        id: `appointment-${appointment.id}`,
                        appointmentId: appointment.id,
                        petId: appointment.petId,
                        title: appointment.reason || "Veteriner Randevusu",
                        type: "appointment",
                        reminderDate: getLocalDate(date),
                        reminderTime: reminderTime,
                        description: description,
                        status: appointment.status === "completed"
                            ? "completed"
                            : "pending",
                        source: "appointment"
                    };
                })
                .filter(Boolean);

        } catch (error) {

            appointmentLoadFailed = true;

            console.error(
                "Otomatik randevu hatırlatıcıları yüklenemedi:",
                error
            );
        }
    }
    function getAllReminders() {
        return [
            ...reminders,
            ...appointmentReminders
        ];
    }

    await initialize();

});