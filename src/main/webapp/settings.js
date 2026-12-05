document.addEventListener('DOMContentLoaded', function () {
  const deleteButton = document.getElementById('delete-account-btn');
  const dialog = document.getElementById('delete-account-dialog');
  const form = document.getElementById('delete-account-form');
  const cancelButton = document.getElementById('delete-account-cancel');
  const confirmButton = document.getElementById('delete-account-confirm');
  const passwordInput = document.getElementById('delete-account-password');

  if (!deleteButton || !dialog || !form) return;

  // Hesap silme penceresini aç.
  deleteButton.addEventListener('click', function () {
    form.reset();
    dialog.showModal();
  });

  // Vazgeç butonu.
  cancelButton.addEventListener('click', function () {
    dialog.close();
  });

  // Hesap silme isteği.
  form.addEventListener('submit', async function (event) {
    event.preventDefault();

    const password = passwordInput.value;

    if (!password.trim()) {
      alert('Lütfen mevcut şifrenizi girin.');
      return;
    }

    confirmButton.disabled = true;

    try {
      // Oturumun CSRF token'ını al.
      const authResponse = await fetch('api/auth/me', {
        method: 'GET',
        credentials: 'same-origin',
        cache: 'no-store',
      });

      if (authResponse.status === 401) {
        window.location.replace('login.html');
        return;
      }

      if (!authResponse.ok) {
        throw new Error('Oturum doğrulanamadı.');
      }

      const authData = await authResponse.json();

      if (!authData.csrfToken) {
        throw new Error('Güvenlik doğrulaması yapılamadı.');
      }

      // Şifre ve CSRF token ile hesap silme isteği gönder.
      const response = await fetch('api/auth/delete-account', {
        method: 'POST',
        credentials: 'same-origin',
        headers: {
          'Content-Type': 'application/json',
          'X-CSRF-Token': authData.csrfToken,
        },
        body: JSON.stringify({ password }),
      });

      if (!response.ok) {
        const result = await response.json().catch(() => ({}));
        throw new Error(result.message || 'Hesap silinemedi.');
      }

      // Hesap silindikten sonra giriş sayfasına yönlendir.
      window.location.replace('login.html');
    } catch (error) {
      console.error('Hesap silme hatası:', error);
      showToast(error.message || 'Bir hata oluştu.', 'error');
    } finally {
      confirmButton.disabled = false;
    }
  });
});

document.addEventListener('DOMContentLoaded', async function () {
  let currentProfile = null;

  try {

    const user = await window.petCareAuthReady;

    if (!user) return;

    const response = await fetch('api/settings/profile', {
      credentials: 'same-origin',
      cache: 'no-store'
    });

    if (response.status === 401) {
      window.location.replace('login.html');
      return;
    }

    if (!response.ok) {
      throw new Error('Profil bilgileri yüklenemedi.');
    }

    const profile = await response.json();
    currentProfile = profile;

    document.getElementById('settings-profile-name').textContent =
        `${profile.firstName} ${profile.lastName}`;

    document.getElementById('settings-profile-email').textContent =
        profile.email;

    document.getElementById('settings-profile-phone').textContent =
        profile.phone || 'Belirtilmedi';

    document.getElementById('settings-profile-location').textContent =
        profile.location || 'Belirtilmedi';

    const createdAt = new Date(profile.createdAt);

    document.getElementById('settings-profile-created').textContent =
        profile.createdAt && !Number.isNaN(createdAt.getTime())
            ? createdAt.toLocaleDateString('tr-TR')
            : 'Belirtilmedi';
    const editButton = document.getElementById('edit-profile-btn');
    const editDialog = document.getElementById('edit-profile-dialog');
    const editForm = document.getElementById('edit-profile-form');
    const editCancel = document.getElementById('edit-profile-cancel');

    editButton.disabled = false;

    editButton.addEventListener('click', function () {

      document.getElementById('edit-first-name').value =
          currentProfile.firstName;

      document.getElementById('edit-last-name').value =
          currentProfile.lastName;

      document.getElementById('edit-phone').value =
          currentProfile.phone || '';

      document.getElementById('edit-location').value =
          currentProfile.location || '';

      editDialog.showModal();
    });

    editCancel.addEventListener('click', function () {
      editDialog.close();
    });

    editForm.addEventListener('submit', async function (event) {

      event.preventDefault();

      const submitButton = editForm.querySelector(
          'button[type="submit"]'
      );

      const profileData = {
        firstName: document.getElementById('edit-first-name').value.trim(),
        lastName: document.getElementById('edit-last-name').value.trim(),
        phone: document.getElementById('edit-phone').value.trim(),
        location: document.getElementById('edit-location').value.trim()
      };

      if (!profileData.firstName || !profileData.lastName) {
        alert('Ad ve soyad boş bırakılamaz.');
        return;
      }

      submitButton.disabled = true;

      try {

        const response = await fetch('api/settings/profile', {
          method: 'PUT',
          credentials: 'same-origin',
          headers: {
            'Content-Type': 'application/json',
            'X-CSRF-Token': user.csrfToken
          },
          body: JSON.stringify(profileData)
        });

        if (response.status === 401) {
          window.location.replace('login.html');
          return;
        }

        if (!response.ok) {

          const result = await response.json().catch(() => ({}));

          throw new Error(
              result.message || 'Profil güncellenemedi.'
          );
        }

        currentProfile = await response.json();

        document.getElementById('settings-profile-name').textContent =
            `${currentProfile.firstName} ${currentProfile.lastName}`;

        document.getElementById('settings-profile-phone').textContent =
            currentProfile.phone || 'Belirtilmedi';

        document.getElementById('settings-profile-location').textContent =
            currentProfile.location || 'Belirtilmedi';

        const fullName =
            `${currentProfile.firstName} ${currentProfile.lastName}`;

        document.getElementById('profile-name').textContent =
            fullName;

        document.getElementById('profile-fullname').textContent =
            fullName;

        editDialog.close();

        showToast('Profil bilgilerin başarıyla güncellendi.', 'success');

      } catch (error) {

        console.error('Profil güncelleme hatası:', error);
        alert(error.message || 'Bir hata oluştu.');

      } finally {

        submitButton.disabled = false;
      }
    });
    const profilePhoto = document.getElementById('settings-profile-photo');
    const photoPlaceholder = document.getElementById('profile-photo-placeholder');
    const changePhotoButton = document.getElementById('change-profile-photo-btn');
    const removePhotoButton = document.getElementById('remove-profile-photo-btn');
    const photoInput = document.getElementById('profile-photo-input');

    function renderProfilePhoto() {

      const hasPhoto = currentProfile.hasProfilePhoto === true;

      profilePhoto.hidden = !hasPhoto;
      photoPlaceholder.hidden = hasPhoto;
      removePhotoButton.hidden = !hasPhoto;

      if (hasPhoto) {
        profilePhoto.src =
            `api/settings/profile-photo?t=${Date.now()}`;
      } else {
        profilePhoto.removeAttribute('src');
      }
    }

    profilePhoto.addEventListener('error', function () {
      profilePhoto.hidden = true;
      photoPlaceholder.hidden = false;
    });

    renderProfilePhoto();

    changePhotoButton.disabled = false;

    changePhotoButton.addEventListener('click', function () {
      photoInput.click();
    });
    photoInput.addEventListener('change', async function () {

      const file = photoInput.files[0];

      if (!file) return;

      if (!['image/jpeg', 'image/png'].includes(file.type)) {
        alert('Yalnızca JPEG ve PNG dosyaları yükleyebilirsin.');
        photoInput.value = '';
        return;
      }

      if (file.size > 5 * 1024 * 1024) {
        alert('Fotoğraf boyutu en fazla 5 MB olabilir.');
        photoInput.value = '';
        return;
      }

      const formData = new FormData();
      formData.append('photo', file);

      changePhotoButton.disabled = true;
      removePhotoButton.disabled = true;

      try {

        const response = await fetch('api/settings/profile-photo', {
          method: 'POST',
          credentials: 'same-origin',
          headers: {
            'X-CSRF-Token': user.csrfToken
          },
          body: formData
        });

        if (response.status === 401) {
          window.location.replace('login.html');
          return;
        }

        if (!response.ok) {
          const result = await response.json().catch(() => ({}));

          throw new Error(
              result.message || 'Profil fotoğrafı yüklenemedi.'
          );
        }

        currentProfile.hasProfilePhoto = true;

        renderProfilePhoto();
        if (typeof window.refreshTopbarProfilePhoto === 'function') {
          window.refreshTopbarProfilePhoto(true);
        }

        showToast('Profil bilgilerin başarıyla güncellendi.', 'success');

      } catch (error) {

        console.error('Fotoğraf yükleme hatası:', error);
        showToast(error.message || 'Bir hata oluştu.', 'error');

      } finally {

        photoInput.value = '';
        changePhotoButton.disabled = false;
        removePhotoButton.disabled = false;
      }
    });
    const removePhotoDialog =
        document.getElementById('remove-photo-dialog');

    const removePhotoCancel =
        document.getElementById('remove-photo-cancel');

    const removePhotoConfirm =
        document.getElementById('remove-photo-confirm');

// Onay penceresini aç.
    removePhotoButton.addEventListener('click', function () {

      removePhotoDialog.showModal();

    });

// Vazgeç butonu.
    removePhotoCancel.addEventListener('click', function () {

      removePhotoDialog.close();

    });

// Fotoğraf kaldırma işlemini onayla.
    removePhotoConfirm.addEventListener('click', async function () {

      removePhotoDialog.close();

      changePhotoButton.disabled = true;
      removePhotoButton.disabled = true;

      try {

        const response = await fetch('api/settings/profile-photo', {
          method: 'DELETE',
          credentials: 'same-origin',
          headers: {
            'X-CSRF-Token': user.csrfToken
          }
        });

        if (response.status === 401) {
          window.location.replace('login.html');
          return;
        }

        if (!response.ok) {
          const result = await response.json().catch(() => ({}));

          throw new Error(
              result.message || 'Profil fotoğrafı kaldırılamadı.'
          );
        }

        currentProfile.hasProfilePhoto = false;

        renderProfilePhoto();
        if (typeof window.refreshTopbarProfilePhoto === 'function') {
          window.refreshTopbarProfilePhoto(false);
        }

        showToast('Profil bilgilerin başarıyla güncellendi.', 'success');
      } catch (error) {

        console.error('Fotoğraf kaldırma hatası:', error);
        showToast(error.message || 'Bir hata oluştu.', 'error');

      } finally {

        changePhotoButton.disabled = false;
        removePhotoButton.disabled = false;
      }
    });
    async function loadSettingsPets() {

      const petsList = document.getElementById('settings-pets-list');

      try {

        const response = await fetch('api/pets', {
          credentials: 'same-origin',
          cache: 'no-store'
        });

        if (response.status === 401) {
          window.location.replace('login.html');
          return;
        }

        if (!response.ok) {
          throw new Error('Evcil hayvanlar yüklenemedi.');
        }

        const pets = await response.json();

        petsList.replaceChildren();

        if (pets.length === 0) {

          const emptyMessage = document.createElement('p');

          emptyMessage.className = 'settings-muted';
          emptyMessage.textContent =
              'Henüz kayıtlı evcil hayvanın bulunmuyor. 🐾';

          petsList.appendChild(emptyMessage);

          return;
        }

        pets.forEach(pet => {

          const card = document.createElement('div');
          card.className = 'settings-pet-card';

          const avatar = document.createElement('div');
          avatar.className = 'settings-pet-avatar';

          const type = String(pet.type || '').toLocaleLowerCase('tr-TR');

          const icons = {
            cat: '🐱',
            kedi: '🐱',
            dog: '🐶',
            köpek: '🐶',
            bird: '🐦',
            kuş: '🐦'
          };

          const petIcon = icons[type] || '🐾';

          if (pet.photoPath) {

            const image = document.createElement('img');

            image.src = `api/pet-photos/${encodeURIComponent(pet.id)}`;
            image.alt = pet.name;

            image.addEventListener('error', function () {
              avatar.textContent = petIcon;
            });

            avatar.appendChild(image);

          } else {

            avatar.textContent = petIcon;
          }

          const name = document.createElement('h3');
          name.textContent = pet.name;

          const breed = document.createElement('p');
          breed.textContent = pet.breed || 'Cins belirtilmedi';

          const age = document.createElement('p');
          age.textContent = calculatePetAge(pet.birthDate);

          card.append(avatar, name, breed, age);

          petsList.appendChild(card);
        });

      } catch (error) {

        console.error('Evcil hayvan yükleme hatası:', error);

        petsList.textContent =
            'Evcil hayvanlar yüklenemedi.';
      }
    }

    function calculatePetAge(birthDate) {

      if (!birthDate) return 'Yaş belirtilmedi';

      const birth = new Date(`${birthDate}T00:00:00`);
      const today = new Date();

      if (Number.isNaN(birth.getTime()) || birth > today) {
        return 'Yaş belirtilmedi';
      }

      let months =
          (today.getFullYear() - birth.getFullYear()) * 12 +
          today.getMonth() - birth.getMonth();

      if (today.getDate() < birth.getDate()) {
        months--;
      }

      if (months < 1) return '1 aydan küçük';

      if (months < 12) return `${months} aylık`;

      const years = Math.floor(months / 12);
      const remainingMonths = months % 12;

      return remainingMonths > 0
          ? `${years} yaş ${remainingMonths} aylık`
          : `${years} yaşında`;
    }

    await loadSettingsPets();
    const preferencesForm = document.getElementById('settings-preferences-form');
    const savePreferencesButton = document.getElementById('save-preferences-btn');

    const preferenceInputs = {
      vaccinationEnabled: document.getElementById('vaccination-enabled'),
      careEnabled: document.getElementById('care-enabled'),
      appointmentEnabled: document.getElementById('appointment-enabled'),
      medicationEnabled: document.getElementById('medication-enabled')
    };

    async function loadPreferences() {

      try {

        const response = await fetch('api/settings/preferences', {
          credentials: 'same-origin',
          cache: 'no-store'
        });

        if (response.status === 401) {
          window.location.replace('login.html');
          return;
        }

        if (!response.ok) {
          throw new Error('Bildirim tercihleri yüklenemedi.');
        }

        const preferences = await response.json();

        Object.keys(preferenceInputs).forEach(key => {
          if (typeof preferences[key] !== 'boolean') {
            throw new Error('Bildirim tercihleri geçersiz.');
          }
        });

        Object.entries(preferenceInputs).forEach(([key, input]) => {

          input.checked = preferences[key];
          input.disabled = false;

        });

        savePreferencesButton.disabled = false;

      } catch (error) {

        console.error('Tercih yükleme hatası:', error);

        showToast('Profil bilgilerin başarıyla güncellendi.', 'success');
      }
    }
    preferencesForm.addEventListener('submit', async function (event) {

      event.preventDefault();

      const preferencesData = {
        vaccinationEnabled: preferenceInputs.vaccinationEnabled.checked,
        careEnabled: preferenceInputs.careEnabled.checked,
        appointmentEnabled: preferenceInputs.appointmentEnabled.checked,
        medicationEnabled: preferenceInputs.medicationEnabled.checked
      };

      savePreferencesButton.disabled = true;

      Object.values(preferenceInputs).forEach(input => {
        input.disabled = true;
      });

      try {

        const response = await fetch('api/settings/preferences', {
          method: 'PUT',
          credentials: 'same-origin',
          headers: {
            'Content-Type': 'application/json',
            'X-CSRF-Token': user.csrfToken
          },
          body: JSON.stringify(preferencesData)
        });

        if (response.status === 401) {
          window.location.replace('login.html');
          return;
        }

        if (!response.ok) {

          const result = await response.json().catch(() => ({}));

          throw new Error(
              result.message || 'Bildirim tercihleri kaydedilemedi.'
          );
        }

        const savedPreferences = await response.json();

        Object.entries(preferenceInputs).forEach(([key, input]) => {
          input.checked = savedPreferences[key] === true;
        });
        showToast('Profil bilgilerin başarıyla güncellendi.', 'success');

      } catch (error) {

        console.error('Tercih kaydetme hatası:', error);
        showToast(error.message || 'Bir hata oluştu.', 'error');

      } finally {

        savePreferencesButton.disabled = false;

        Object.values(preferenceInputs).forEach(input => {
          input.disabled = false;
        });
      }
    });

    await loadPreferences();
    const changePasswordButton = document.getElementById('change-password-btn');
    const passwordDialog = document.getElementById('change-password-dialog');
    const passwordForm = document.getElementById('change-password-form');
    const passwordCancel = document.getElementById('change-password-cancel');

    changePasswordButton.disabled = false;

// Şifre değiştirme penceresini aç.
    changePasswordButton.addEventListener('click', function () {

      passwordForm.reset();
      passwordDialog.showModal();

    });

// Vazgeç butonu.
    passwordCancel.addEventListener('click', function () {

      passwordDialog.close();
      passwordForm.reset();

    });

// Şifre değiştirme işlemi.
    passwordForm.addEventListener('submit', async function (event) {

      event.preventDefault();

      const currentPassword =
          document.getElementById('current-password').value;

      const newPassword =
          document.getElementById('new-password').value;

      const confirmPassword =
          document.getElementById('confirm-new-password').value;

      if (newPassword.length < 8 || newPassword.length > 128) {
        alert('Yeni şifren 8-128 karakter arasında olmalıdır.');
        return;
      }

      if (newPassword !== confirmPassword) {
        alert('Yeni şifreler birbiriyle eşleşmiyor.');
        return;
      }

      if (currentPassword === newPassword) {
        alert('Yeni şifren mevcut şifrenden farklı olmalıdır.');
        return;
      }

      const submitButton = passwordForm.querySelector(
          'button[type="submit"]'
      );

      submitButton.disabled = true;
      passwordCancel.disabled = true;

      try {

        const response = await fetch('api/auth/change-password', {
          method: 'PUT',
          credentials: 'same-origin',
          headers: {
            'Content-Type': 'application/json',
            'X-CSRF-Token': user.csrfToken
          },
          body: JSON.stringify({
            currentPassword,
            newPassword
          })
        });

        if (response.status === 401) {
          window.location.replace('login.html');
          return;
        }

        if (!response.ok) {

          const result = await response.json().catch(() => ({}));

          throw new Error(
              result.message || 'Şifre değiştirilemedi.'
          );
        }

        passwordForm.reset();
        passwordDialog.close();

        sessionStorage.setItem(
            'petcare-success-message',
            'Şifren başarıyla değiştirildi. Lütfen yeni şifrenle tekrar giriş yap.'
        );

        window.location.replace('login.html');
      } catch (error) {

        console.error('Şifre değiştirme hatası:', error);
        showToast(error.message || 'Bir hata oluştu.', 'error');
      } finally {

        submitButton.disabled = false;
        passwordCancel.disabled = false;
      }
    });
    const changeEmailButton = document.getElementById('change-email-btn');
    const emailDialog = document.getElementById('change-email-dialog');
    const emailForm = document.getElementById('change-email-form');
    const emailCancel = document.getElementById('change-email-cancel');

    changeEmailButton.disabled = false;

// E-posta değiştirme penceresini aç.
    changeEmailButton.addEventListener('click', function () {

      emailForm.reset();
      emailDialog.showModal();

    });

// Vazgeç butonu.
    emailCancel.addEventListener('click', function () {

      emailDialog.close();
      emailForm.reset();

    });

// E-posta değiştirme işlemi.
    emailForm.addEventListener('submit', async function (event) {

      event.preventDefault();

      const newEmail =
          document.getElementById('new-email').value.trim();

      const currentPassword =
          document.getElementById('email-current-password').value;

      if (!newEmail || !currentPassword.trim()) {
        alert('Lütfen tüm alanları doldur.');
        return;
      }

      if (newEmail.toLowerCase() === currentProfile.email.toLowerCase()) {
        alert('Yeni e-posta adresin mevcut adresinden farklı olmalıdır.');
        return;
      }

      const submitButton = emailForm.querySelector(
          'button[type="submit"]'
      );

      submitButton.disabled = true;
      emailCancel.disabled = true;

      try {

        const response = await fetch('api/auth/change-email', {
          method: 'PUT',
          credentials: 'same-origin',
          headers: {
            'Content-Type': 'application/json',
            'X-CSRF-Token': user.csrfToken
          },
          body: JSON.stringify({
            currentPassword,
            newEmail
          })
        });

        if (response.status === 401) {
          window.location.replace('login.html');
          return;
        }

        if (!response.ok) {

          const result = await response.json().catch(() => ({}));

          throw new Error(
              result.message || 'E-posta adresi değiştirilemedi.'
          );
        }

        emailForm.reset();
        emailDialog.close();

        sessionStorage.setItem(
            'petcare-success-message',
            'E-posta adresin başarıyla değiştirildi. Lütfen yeni e-posta adresinle giriş yap.'
        );

        window.location.replace('login.html');

      } catch (error) {

        console.error('E-posta değiştirme hatası:', error);
        showToast(error.message || 'Bir hata oluştu.', 'error');

      } finally {

        submitButton.disabled = false;
        emailCancel.disabled = false;
      }
    });
    const settingsLogoutButton =
        document.getElementById('settings-logout-btn');

    const topbarLogoutButton =
        document.querySelector('.topbar .logout-btn');

    if (topbarLogoutButton) {

      settingsLogoutButton.disabled = false;

      settingsLogoutButton.addEventListener('click', function () {

        topbarLogoutButton.click();

      });
    }

  }

  catch (error) {

    console.error('Profil yükleme hatası:', error);

    document.getElementById('settings-profile-name').textContent =
        'Profil yüklenemedi';

    showToast('Profil bilgilerin başarıyla güncellendi.', 'success');
  }
});