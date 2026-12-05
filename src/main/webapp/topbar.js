// ========================================
// PETCARE - ORTAK ÜST ÇUBUK
// ========================================

// ========================================
// ORTAK OTURUM DOĞRULAMASI
// ========================================

window.petCareAuthReady = (async function () {
  try {
    const response = await fetch('api/auth/me', {
      method: 'GET',
      credentials: 'same-origin',
      cache: 'no-store',
    });

    if (response.status === 401) {
      window.location.replace('login.html');
      return false;
    }

    if (!response.ok) {
      throw new Error('Oturum kontrolü başarısız.');
    }

    return await response.json();
  } catch (error) {
    console.error('Oturum kontrol hatası:', error);
    throw error;
  }
})();

document.addEventListener('DOMContentLoaded', async function () {
  const topbar = document.querySelector('.topbar');

  if (!topbar) return;

  topbar.innerHTML = `
        <div class="search-wrapper">

            <div class="search-box">
                <span>🔍</span>
                <input
                    type="search"
                    placeholder="Sayfa ara..."
                    aria-label="Sayfa ara"
                    aria-describedby="search-message"
                >
            </div>

            <p id="search-message"
               class="search-message"
               role="status"
               aria-live="polite"
               hidden></p>

        </div>

        <div class="topbar-actions">

            <!-- BİLDİRİMLER -->
            <div class="notification-wrapper">

                <button
                    id="notification-btn"
                    class="notification-btn"
                    type="button"
                    aria-label="Bildirimleri göster"
                    aria-expanded="false"
                    aria-controls="notification-panel">
                    🔔
                </button>

                <div id="notification-panel"
                     class="notification-panel"
                     hidden>

                   <div id="notification-list" aria-live="polite">
    <p>Bildirimler yükleniyor...</p>
</div>
                    <a href="reminders.html" class="notification-all">
                        Tüm Hatırlatıcıları Gör →
                    </a>

                </div>
            </div>

            <!-- PROFİL -->
            <div class="profile-wrapper">

                <button
                    type="button"
                    class="user-profile"
                    id="profile-btn"
                    aria-expanded="false"
                    aria-controls="profile-panel">

                   <div class="avatar">
    <span id="topbar-avatar-placeholder">👩</span>

    <img id="topbar-profile-photo"
         alt="Profil fotoğrafı"
         hidden>
</div>

                    <div class="user-info">
                        <strong id="profile-name">Kullanıcı</strong>
                        <small>Evcil Hayvan Sahibi</small>
                    </div>

                </button>

                <div class="profile-panel"
                     id="profile-panel"
                     hidden>

                    <h3>👤 Hesap Bilgilerim</h3>

                    <div class="profile-detail">
                        <small>Ad Soyad</small>
                        <strong id="profile-fullname">-</strong>
                    </div>

                    <div class="profile-detail">
                        <small>E-posta Adresi</small>
                        <strong id="profile-email">-</strong>
                    </div>

                </div>
            </div>

            <!-- ÇIKIŞ YAP -->
            <button
                id="logout-btn"
                class="logout-btn"
                type="button">
                🚪 Çıkış Yap
            </button>

        </div>
     `;

  // ========================================
  // BİLDİRİM VE PROFİL PANELLERİ
  // ========================================

  const panels = [
    {
      button: document.getElementById('notification-btn'),
      panel: document.getElementById('notification-panel'),
    },
    {
      button: document.getElementById('profile-btn'),
      panel: document.getElementById('profile-panel'),
    },
  ].filter(item => item.button && item.panel);

  async function loadAppointmentNotifications() {

    const response = await fetch('api/appointments', {
      credentials: 'same-origin',
      cache: 'no-store'
    });

    if (!response.ok) {
      throw new Error('Randevu bildirimleri yüklenemedi.');
    }

    const appointments = await response.json();

    if (!Array.isArray(appointments)) {
      throw new Error('Geçersiz randevu verisi.');
    }

    return appointments
        .filter(appointment =>
            appointment.status === 'scheduled'
        )
        .map(appointment => {

          const date = new Date(appointment.startTime);

          if (!appointment.startTime ||
              Number.isNaN(date.getTime())) {
            return null;
          }

          const year = date.getFullYear();

          const month = String(
              date.getMonth() + 1
          ).padStart(2, '0');

          const day = String(
              date.getDate()
          ).padStart(2, '0');

          return {
            id: `appointment-${appointment.id}`,
            petId: appointment.petId,
            title: appointment.reason || 'Veteriner Randevusu',
            type: 'appointment',
            reminderDate: `${year}-${month}-${day}`,
            status: 'pending',
            source: 'appointment'
          };
        })
        .filter(Boolean);
  }
  async function loadVaccinationNotifications() {

    const response = await fetch('api/pets', {
      credentials: 'same-origin',
      cache: 'no-store'
    });

    if (!response.ok) {
      throw new Error('Hayvan bilgileri yüklenemedi.');
    }

    const pets = await response.json();

    if (!Array.isArray(pets)) {
      throw new Error('Geçersiz hayvan verisi.');
    }

    const results = await Promise.allSettled(
        pets.map(async pet => {

          const response = await fetch(
              `api/vaccinations/schedule?petId=${encodeURIComponent(pet.id)}`,
              {
                credentials: 'same-origin',
                cache: 'no-store'
              }
          );

          if (!response.ok) {
            throw new Error('Aşı bilgileri yüklenemedi.');
          }

          const data = await response.json();

          if (!Array.isArray(data)) {
            throw new Error('Geçersiz aşı verisi.');
          }

          return data
              .filter(item =>
                  item.veterinarianReviewRequired === true
              )
              .map(item => ({
                title: `${pet.name} — ${item.vaccineName || 'Aşı'}`,
                description: 'Veteriner değerlendirmesi gerekli'
              }));
        })
    );

    return {
      notifications: results
          .filter(result => result.status === 'fulfilled')
          .flatMap(result => result.value),

      failed: results.some(
          result => result.status === 'rejected'
      )
    };
  }

  async function loadNotifications() {

    const list = document.getElementById('notification-list');

    if (!list) return;

    list.textContent = 'Bildirimler yükleniyor...';

    try {

      const [preferencesResponse, remindersResponse] =
          await Promise.all([
            fetch('api/settings/preferences', {
              credentials: 'same-origin',
              cache: 'no-store'
            }),
            fetch('api/reminders', {
              credentials: 'same-origin',
              cache: 'no-store'
            })
          ]);

      if (!preferencesResponse.ok || !remindersResponse.ok) {
        throw new Error('Bildirimler yüklenemedi.');
      }

      const preferences = await preferencesResponse.json();
      const reminders = await remindersResponse.json();

      const categories = {
        vaccination: {
          icon: '💉',
          preference: 'vaccinationEnabled'
        },
        care: {
          icon: '🛁',
          preference: 'careEnabled'
        },
        appointment: {
          icon: '📅',
          preference: 'appointmentEnabled'
        },
        medication: {
          icon: '💊',
          preference: 'medicationEnabled'
        }
      };

      let appointmentNotifications = [];
      let appointmentNotificationsFailed = false;

      if (preferences.appointmentEnabled === true) {

        try {

          appointmentNotifications =
              await loadAppointmentNotifications();

        } catch (error) {

          appointmentNotificationsFailed = true;

          console.error(
              'Randevu bildirimleri yüklenemedi:',
              error
          );
        }
      }

      let vaccinationNotifications = [];
      let vaccinationNotificationsFailed = false;

      if (preferences.vaccinationEnabled === true) {

        try {

          const result =
              await loadVaccinationNotifications();

          vaccinationNotifications = result.notifications;
          vaccinationNotificationsFailed = result.failed;

        } catch (error) {

          vaccinationNotificationsFailed = true;

          console.error(
              'Aşı bildirimleri yüklenemedi:',
              error
          );
        }
      }

      const notifications = [
        ...reminders,
        ...appointmentNotifications
      ]
          .filter(reminder => {

            const category = categories[reminder.type];

            return reminder.status === 'pending'
                && category
                && preferences[category.preference] === true;

          })
          .sort((a, b) =>
              a.reminderDate.localeCompare(b.reminderDate)
          )
          .slice(0, 5);

      list.replaceChildren();

      list.replaceChildren();

      if (appointmentNotificationsFailed) {

        const warning = document.createElement('p');

        warning.textContent =
            '⚠ Randevu bildirimleri yüklenemedi.';

        list.appendChild(warning);
      }

      if (vaccinationNotificationsFailed) {

        const warning = document.createElement('p');

        warning.textContent =
            '⚠ Bazı aşı bildirimleri yüklenemedi.';

        list.appendChild(warning);
      }

      vaccinationNotifications.slice(0, 3).forEach(notification => {

        const item = document.createElement('div');
        item.className = 'notification-item';

        const icon = document.createElement('span');
        icon.textContent = '💉';

        const details = document.createElement('div');

        const title = document.createElement('strong');
        title.textContent = notification.title;

        const description = document.createElement('small');
        description.textContent = notification.description;

        details.append(title, description);
        item.append(icon, details);
        list.appendChild(item);
      });

      if (notifications.length === 0 &&
          vaccinationNotifications.length === 0) {

        const empty = document.createElement('p');

        empty.textContent =
            appointmentNotificationsFailed ||
            vaccinationNotificationsFailed
                ? 'Yüklenebilen bildirim bulunmuyor.'
                : 'Gösterilecek bildirimin bulunmuyor. 🐾';

        list.appendChild(empty);

        return;
      }

      notifications.forEach(reminder => {

        const item = document.createElement('div');
        item.className = 'notification-item';

        const icon = document.createElement('span');
        icon.textContent = categories[reminder.type].icon;

        const details = document.createElement('div');

        const title = document.createElement('strong');
        title.textContent = reminder.title;

        const date = document.createElement('small');

        date.textContent = new Date(
            `${reminder.reminderDate}T12:00:00`
        ).toLocaleDateString('tr-TR', {
          day: 'numeric',
          month: 'long',
          year: 'numeric'
        });

        details.append(title, date);
        item.append(icon, details);
        list.appendChild(item);
      });

    } catch (error) {

      console.error('Bildirim yükleme hatası:', error);

      list.textContent =
          'Bildirimler yüklenemedi. Lütfen tekrar dene.';
    }
  }

  function closeAllPanels() {
    panels.forEach(item => {
      item.panel.hidden = true;
      item.button.setAttribute('aria-expanded', 'false');
    });
  }

  panels.forEach(item => {
    item.button.addEventListener('click', event => {

      event.stopPropagation();

      const willOpen = item.panel.hidden;

      closeAllPanels();

      if (willOpen) {
        item.panel.hidden = false;
        item.button.setAttribute('aria-expanded', 'true');

        if (item.button.id === 'notification-btn') {
          loadNotifications();
        }
      }
    });
  });

  document.addEventListener('click', event => {

    const clickedInside = panels.some(item =>
        item.panel.contains(event.target) ||
        item.button.contains(event.target)
    );

    if (!clickedInside) {
      closeAllPanels();
    }
  });

  document.addEventListener('keydown', event => {

    if (event.key === 'Escape') {

      const openPanel = panels.find(
          item => !item.panel.hidden
      );

      if (openPanel) {
        closeAllPanels();
        openPanel.button.focus();
      }
    }
  });

  // ========================================
// KULLANICI PROFİL BİLGİLERİ
// ========================================

  try {
    const user = await window.petCareAuthReady;

    if (!user) return;

    const fullName = [user.firstName, user.lastName]
        .filter(Boolean)
        .join(' ');

    document.getElementById('profile-name').textContent =
        fullName || 'Kullanıcı';

    document.getElementById('profile-fullname').textContent =
        fullName || '-';

    document.getElementById('profile-email').textContent =
        user.email || '-';
    const topbarPhoto =
        document.getElementById('topbar-profile-photo');

    const topbarPlaceholder =
        document.getElementById('topbar-avatar-placeholder');

    window.refreshTopbarProfilePhoto = function (hasPhoto) {

      topbarPhoto.hidden = !hasPhoto;
      topbarPlaceholder.hidden = hasPhoto;

      if (hasPhoto) {
        topbarPhoto.src =
            `api/settings/profile-photo?t=${Date.now()}`;
      } else {
        topbarPhoto.removeAttribute('src');
      }
    };

    topbarPhoto.addEventListener('error', function () {

      topbarPhoto.hidden = true;
      topbarPlaceholder.hidden = false;

    });

    fetch('api/settings/profile', {
      credentials: 'same-origin',
      cache: 'no-store'
    })
        .then(response => {
          if (!response.ok) {
            throw new Error('Profil fotoğrafı yüklenemedi.');
          }

          return response.json();
        })
        .then(profile => {
          window.refreshTopbarProfilePhoto(
              profile.hasProfilePhoto === true
          );
        })
        .catch(error => {
          console.error('Profil fotoğrafı hatası:', error);
        });

  } catch (error) {
    console.error('Profil bilgileri yüklenemedi:', error);
  }

  // ========================================
  // 4. ÇIKIŞ YAPMA
  // ========================================

  const logoutButton = document.getElementById('logout-btn');

  if (logoutButton) {
    logoutButton.addEventListener('click', async function () {
      logoutButton.disabled = true;
      logoutButton.textContent = 'Çıkış yapılıyor...';

      try {
        const response = await fetch('api/auth/logout', {
          method: 'POST',
          credentials: 'same-origin',
        });

        if (!response.ok) {
          throw new Error('Çıkış işlemi başarısız.');
        }

        // Oturum kapatıldı, giriş sayfasına dön.
        window.location.replace('login.html');
      } catch (error) {
        console.error('Çıkış hatası:', error);

        alert('Çıkış yapılamadı. Lütfen tekrar deneyin.');

        logoutButton.disabled = false;
        logoutButton.textContent = '🚪 Çıkış Yap';
      }
    });
  }
  // ========================================
  // 5. ARAMA KUTUSU
  // ========================================

  const searchInput = document.querySelector('.search-box input');
  const searchMessage = document.getElementById('search-message');

  function hideSearchMessage() {
    if (!searchMessage) return;
    searchMessage.hidden = true;
    searchMessage.textContent = '';
  }
  if (searchInput) {
    searchInput.addEventListener('input', hideSearchMessage);
    searchInput.addEventListener('keydown', function (event) {
      if (event.key !== 'Enter') return;

      event.preventDefault();
      hideSearchMessage();

      const searchText = searchInput.value.trim().toLocaleLowerCase('tr-TR');

      if (!searchText) return;

      if (searchText.includes('hayvan') || searchText.includes('petlerim')) {
        window.location.href = 'pets.html';
      } else if (searchText.includes('randevu')) {
        window.location.href = 'appointments.html';
      } else if (searchText.includes('sağlık') || searchText.includes('sağlik')) {
        window.location.href = 'health-records.html';
      } else if (searchText.includes('aşı')) {
        window.location.href = 'vaccinations.html';
      } else if (searchText.includes('veteriner') || searchText.includes('klinik')) {
        window.location.href = 'veterinarians.html';
      } else if (searchText.includes('bakıcı') || searchText.includes('pet sitter')) {
        window.location.href = 'pet-sitters.html';
      } else if (searchText.includes('rezervasyon')) {
        window.location.href = 'reservations.html';
      } else if (searchText.includes('hatırlat')) {
        window.location.href = 'reminders.html';
      } else if (searchText.includes('ayar')) {
        window.location.href = 'settings.html';
      } else {
        if (searchMessage) {
          searchMessage.textContent =
              'Bu isimde bir sayfa bulunamadı. Lütfen menüdeki sayfa adlarından birini arayın. 💜';
          searchMessage.hidden = false;
        }
      }
    });
  }


});
